package com.samfreeze.app.data

import android.content.Context
import com.samfreeze.app.model.UadPackageInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The Universal Android Debloater (UAD-NG) package list: what each system or
 * OEM package does, and how safe it is to remove.
 *
 * Source: https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation
 *
 * The full list ships with the app, so descriptions work offline from the start. A newer
 * one is downloaded only when the user asks.
 */
class UadListRepository(private val context: Context) {

    private val _entries = MutableStateFlow<Map<String, UadPackageInfo>>(emptyMap())

    /** Empty until [load] has run. */
    val entries: StateFlow<Map<String, UadPackageInfo>> = _entries.asStateFlow()

    /** Parses the best list on disk. Off the main thread: the full list is several megabytes. */
    suspend fun load() = withContext(Dispatchers.IO) {
        if (_entries.value.isEmpty()) _entries.value = loadBestAvailable()
    }

    private fun cacheFile() = File(context.filesDir, CACHE_FILE_NAME)

    private fun loadBestAvailable(): Map<String, UadPackageInfo> {
        val cache = cacheFile()
        // After an app update the list that came with it is the newer one.
        if (cache.exists() && cache.lastModified() > installedAt()) {
            val parsed = runCatching { parse(cache.readText()) }.getOrNull()
            if (parsed != null && parsed.isNotEmpty()) {
                return parsed
            }
        }
        return runCatching {
            val text = context.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
            parse(text)
        }.getOrDefault(emptyMap())
    }

    private fun installedAt(): Long = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
    }.getOrDefault(0L)

    private fun parse(text: String): Map<String, UadPackageInfo> {
        val root = JSONObject(text)
        val out = LinkedHashMap<String, UadPackageInfo>(root.length())
        val keys = root.keys()
        while (keys.hasNext()) {
            val pkg = keys.next()
            val obj = root.optJSONObject(pkg) ?: continue
            out[pkg] = UadPackageInfo(
                packageName = pkg,
                list = obj.optString("list", "Misc"),
                description = obj.optString("description", ""),
                removal = obj.optString("removal", "Unsafe")
            )
        }
        return out
    }

    /** Downloads the current full list and switches to it. Returns how many packages it has. */
    suspend fun downloadLatest(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val connection = URL(REMOTE_URL).openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.requestMethod = "GET"
            connection.connect()

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                connection.disconnect()
                return@withContext Result.failure(Exception("Server returned ${connection.responseCode}"))
            }

            val text = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()

            val parsed = parse(text)
            if (parsed.isEmpty()) {
                return@withContext Result.failure(Exception("Downloaded list was empty or invalid"))
            }

            // Written aside and renamed, so a kill halfway never leaves a broken list.
            val temp = File(context.filesDir, "$CACHE_FILE_NAME.tmp")
            temp.writeText(text)
            temp.renameTo(cacheFile())
            _entries.value = parsed
            Result.success(parsed.size)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    companion object {
        private const val ASSET_NAME = "uad_lists.json"
        private const val CACHE_FILE_NAME = "uad_lists_downloaded.json"
        private const val REMOTE_URL =
            "https://raw.githubusercontent.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/main/resources/assets/uad_lists.json"
    }
}
