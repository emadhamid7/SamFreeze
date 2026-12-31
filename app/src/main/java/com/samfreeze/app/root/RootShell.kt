package com.samfreeze.app.root

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.OutputStream
import java.util.UUID

private const val TAG = "SamFreeze"

/** Result of one root command. [output] holds stdout and stderr together. */
data class RootResult(val success: Boolean, val exitCode: Int, val output: String)

/**
 * Runs commands through one persistent `su` shell.
 *
 * - Only commands built in [Commands] are ever passed in.
 * - Blocking reads happen on their own thread, so a timeout really is a
 *   timeout even when `su` hangs waiting for a grant dialog.
 * - Commands read from /dev/null, so none of them can swallow the lines that
 *   follow it on the shell's own stdin.
 */
class RootShell {

    private class Session(val process: Process) {
        val stdin: OutputStream = process.outputStream
        val stdout: BufferedReader = process.inputStream.bufferedReader()

        fun close() {
            runCatching { stdin.close() }
            runCatching { process.destroy() }
        }
    }

    private sealed class Attempt {
        class Done(val result: RootResult) : Attempt()
        object TimedOut : Attempt()
        object Died : Attempt()
    }

    private val lock = Mutex()
    private val readers = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var session: Session? = null

    /** True when `su` hands out a uid 0 shell. Never throws. */
    suspend fun checkRoot(timeoutMs: Long = 30_000): Boolean {
        val result = execute(Commands.checkRootId(), timeoutMs)
        return result.success && result.output.contains("uid=0")
    }

    suspend fun execute(command: String, timeoutMs: Long = 15_000): RootResult = withContext(Dispatchers.IO) {
        lock.withLock {
            val reused = session != null
            var attempt = attempt(command, timeoutMs)
            // A shell left over from earlier may have been killed in the
            // meantime. Retry once on a new one, but never after a timeout:
            // the command may already have run.
            if (attempt is Attempt.Died && reused) attempt = attempt(command, timeoutMs)
            when (attempt) {
                is Attempt.Done -> attempt.result
                is Attempt.TimedOut -> RootResult(false, -1, "The command timed out")
                is Attempt.Died -> RootResult(false, -1, "Root shell unavailable")
            }
        }
    }

    private suspend fun attempt(command: String, timeoutMs: Long): Attempt {
        val shell = session ?: openSession() ?: return Attempt.Died
        val marker = "SF_" + UUID.randomUUID().toString().replace("-", "")

        val reading = readers.async {
            runCatching {
                shell.stdin.write("{\n$command\n} </dev/null\necho \"$marker \$?\"\n".toByteArray())
                shell.stdin.flush()

                val output = StringBuilder()
                var exitCode: Int? = null
                while (exitCode == null) {
                    val line = shell.stdout.readLine() ?: return@runCatching null
                    val at = line.indexOf(marker)
                    val text = if (at >= 0) line.substring(0, at) else line
                    if (at < 0 || text.isNotEmpty()) output.append(text).append('\n')
                    if (at >= 0) exitCode = line.substring(at + marker.length).trim().toIntOrNull() ?: -1
                }
                RootResult(exitCode == 0, exitCode, output.toString().trim())
            }.getOrNull()
        }

        // Boxed so that "timed out" and "shell died" stay distinguishable.
        val outcome = withTimeoutOrNull(timeoutMs) { listOf(reading.await()) }
        if (outcome == null) {
            closeSession()
            return Attempt.TimedOut
        }
        val result = outcome.first()
        if (result == null) {
            closeSession()
            return Attempt.Died
        }
        return Attempt.Done(result)
    }

    private fun openSession(): Session? = try {
        Session(ProcessBuilder("su").redirectErrorStream(true).start()).also { session = it }
    } catch (t: Throwable) {
        Log.w(TAG, "Could not start su: ${t.javaClass.simpleName}")
        null
    }

    private fun closeSession() {
        session?.close()
        session = null
    }
}
