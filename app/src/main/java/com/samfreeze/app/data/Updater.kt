package com.samfreeze.app.data

import android.content.Context
import com.samfreeze.app.root.Commands
import com.samfreeze.app.root.RootShell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A published version of SamFreeze. */
data class Release(val version: String, val notes: String, val apkUrl: String)

/** Finds, downloads and installs new versions from the project's GitHub releases. */
class Updater(private val context: Context, private val shell: RootShell) {

    val currentVersion: String
        get() = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull().orEmpty()

    /** The latest release if it is newer than this app, or null when this is the latest. Fails without a connection. */
    suspend fun findUpdate(): Result<Release?> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = open(LATEST_URL)
            try {
                when (val code = connection.responseCode) {
                    // Nothing has been released yet.
                    HttpURLConnection.HTTP_NOT_FOUND -> null
                    HttpURLConnection.HTTP_OK -> {
                        val text = connection.inputStream.bufferedReader().use { it.readText() }
                        parse(text)?.takeIf { isNewer(it.version, currentVersion) }
                    }
                    else -> error("GitHub answered $code")
                }
            } finally {
                connection.disconnect()
            }
        }
    }

    /** Downloads [release], reporting 0 to 100, and returns the file. */
    suspend fun download(release: Release, onProgress: (Int) -> Unit): Result<File> = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "update.apk")
        runCatching {
            file.delete()
            val connection = open(release.apkUrl)
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) error("GitHub answered ${connection.responseCode}")
                val total = connection.contentLength.toLong()
                var done = 0L
                connection.inputStream.use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            ensureActive()
                            output.write(buffer, 0, read)
                            done += read
                            if (total > 0) onProgress((done * 100 / total).toInt())
                        }
                    }
                }
                if (total > 0 && done != total) error("The download was cut off")
            } finally {
                connection.disconnect()
            }
            val info = context.packageManager.getPackageArchiveInfo(file.path, 0)
            if (info?.packageName != context.packageName) error("The file isn't SamFreeze")
            file
        }.onFailure { file.delete() }
    }

    /**
     * Installs [apk] over this app. Android closes the app as it does so, which
     * means this only returns when something went wrong, with the reason.
     * Android itself refuses a file that was signed by anyone else.
     */
    suspend fun install(apk: File, reopen: Boolean): String {
        val result = shell.execute(Commands.installUpdate(apk.path, context.packageName, reopen), 180_000)
        return if (result.success) "" else result.output.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", "SamFreeze")
    }

    companion object {
        // "latest" never returns a prerelease, so test builds are not offered.
        private const val LATEST_URL = "https://api.github.com/repos/emadhamid7/SamFreeze/releases/latest"

        fun parse(text: String): Release? {
            val root = JSONObject(text)
            val assets = root.optJSONArray("assets") ?: return null
            val apk = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk") } ?: return null
            return Release(
                version = root.optString("tag_name").removePrefix("v"),
                notes = plain(root.optString("body")),
                apkUrl = apk.optString("browser_download_url")
            )
        }

        /** Release notes are written in Markdown. The update dialog shows plain text. */
        private fun plain(markdown: String): String = markdown.lines()
            .filterNot { it.startsWith("## ") } // The dialog has a title of its own.
            .joinToString("\n") { it.trim().replace("**", "").replace(Regex("^[-*] "), "• ") }
            .trim()

        /** Compares 3.10.0 with 3.9.1 number by number. */
        fun isNewer(candidate: String, current: String): Boolean {
            fun parts(version: String) = version.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
            val a = parts(candidate)
            val b = parts(current)
            for (i in 0 until maxOf(a.size, b.size)) {
                val difference = (a.getOrNull(i) ?: 0) - (b.getOrNull(i) ?: 0)
                if (difference != 0) return difference > 0
            }
            return false
        }
    }
}
