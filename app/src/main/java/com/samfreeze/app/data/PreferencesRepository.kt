package com.samfreeze.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.samfreeze.app.model.HistoryAction
import com.samfreeze.app.model.HistoryEntry
import com.samfreeze.app.model.Mode
import com.samfreeze.app.model.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.dataStore by preferencesDataStore(name = "samfreeze_prefs")

/** All simple switches and choices, read together so screens never see half of them. */
data class AppSettings(
    val theme: String = "system", // "system" | "light" | "dark"
    val usePalette: Boolean = false,
    val showPackageNames: Boolean = true,
    val showRiskDots: Boolean = true,
    val confirmBeforeFreeze: Boolean = false,
    val refreshOnResume: Boolean = true,
    val uninstallEnabled: Boolean = false,
    val sortOrder: SortOrder = SortOrder.NAME,
    /** 0 means off. */
    val autoClearCacheMinutes: Int = 0,
    val autoQuickStopMinutes: Int = 0
)

/** Local settings, lists, modes and history. Nothing here ever leaves the phone. */
class PreferencesRepository(private val context: Context) {

    private object Keys {
        val FAVORITES = stringSetPreferencesKey("favorites")
        val THEME = stringPreferencesKey("theme")
        val USE_PALETTE = booleanPreferencesKey("use_palette")
        val SHOW_PACKAGE_NAMES = booleanPreferencesKey("show_package_names")
        val SHOW_RISK_DOTS = booleanPreferencesKey("show_risk_dots")
        val UAD_AUTO_DOWNLOAD_DONE = booleanPreferencesKey("uad_auto_download_done")
        val CONFIRM_BEFORE_FREEZE = booleanPreferencesKey("confirm_before_freeze")
        val REFRESH_ON_RESUME = booleanPreferencesKey("refresh_on_resume")
        val UNINSTALL_ENABLED = booleanPreferencesKey("advanced_uninstall_enabled")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val AUTO_CLEAR_CACHE = intPreferencesKey("auto_clear_cache_minutes")
        val AUTO_QUICK_STOP = intPreferencesKey("auto_quick_stop_minutes")
        val QUICK_STOP_LIST = stringSetPreferencesKey("quick_stop_list")
        val MODES = stringPreferencesKey("modes")
        val HISTORY = stringPreferencesKey("history")
    }

    private fun <T> read(block: (Preferences) -> T): Flow<T> =
        context.dataStore.data.map(block).distinctUntilChanged()

    private suspend fun <T> write(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }

    val settings: Flow<AppSettings> = read { p ->
        AppSettings(
            theme = p[Keys.THEME] ?: "system",
            usePalette = p[Keys.USE_PALETTE] ?: false,
            showPackageNames = p[Keys.SHOW_PACKAGE_NAMES] ?: true,
            showRiskDots = p[Keys.SHOW_RISK_DOTS] ?: true,
            confirmBeforeFreeze = p[Keys.CONFIRM_BEFORE_FREEZE] ?: false,
            refreshOnResume = p[Keys.REFRESH_ON_RESUME] ?: true,
            uninstallEnabled = p[Keys.UNINSTALL_ENABLED] ?: false,
            sortOrder = SortOrder.values().firstOrNull { it.name == p[Keys.SORT_ORDER] } ?: SortOrder.NAME,
            autoClearCacheMinutes = p[Keys.AUTO_CLEAR_CACHE] ?: 0,
            autoQuickStopMinutes = p[Keys.AUTO_QUICK_STOP] ?: 0
        )
    }

    suspend fun setTheme(value: String) = write(Keys.THEME, value)
    suspend fun setUsePalette(value: Boolean) = write(Keys.USE_PALETTE, value)
    suspend fun setShowPackageNames(value: Boolean) = write(Keys.SHOW_PACKAGE_NAMES, value)
    suspend fun setShowRiskDots(value: Boolean) = write(Keys.SHOW_RISK_DOTS, value)
    suspend fun setConfirmBeforeFreeze(value: Boolean) = write(Keys.CONFIRM_BEFORE_FREEZE, value)
    suspend fun setRefreshOnResume(value: Boolean) = write(Keys.REFRESH_ON_RESUME, value)
    suspend fun setUninstallEnabled(value: Boolean) = write(Keys.UNINSTALL_ENABLED, value)
    suspend fun setSortOrder(value: SortOrder) = write(Keys.SORT_ORDER, value.name)
    suspend fun setAutoClearCacheMinutes(value: Int) = write(Keys.AUTO_CLEAR_CACHE, value)
    suspend fun setAutoQuickStopMinutes(value: Int) = write(Keys.AUTO_QUICK_STOP, value)

    /** Set once the full debloat list has been fetched, so it is only fetched automatically once. */
    val uadAutoDownloadDone: Flow<Boolean> = read { it[Keys.UAD_AUTO_DOWNLOAD_DONE] ?: false }
    suspend fun setUadAutoDownloadDone() = write(Keys.UAD_AUTO_DOWNLOAD_DONE, true)

    // ---- Lists ----

    val favorites: Flow<Set<String>> = read { it[Keys.FAVORITES] ?: emptySet() }
    val quickStopList: Flow<Set<String>> = read { it[Keys.QUICK_STOP_LIST] ?: emptySet() }

    private suspend fun change(key: Preferences.Key<Set<String>>, block: (Set<String>) -> Set<String>) {
        context.dataStore.edit { it[key] = block(it[key] ?: emptySet()) }
    }

    suspend fun toggleFavorite(pkg: String) = change(Keys.FAVORITES) { if (pkg in it) it - pkg else it + pkg }
    suspend fun addFavorites(pkgs: Set<String>) = change(Keys.FAVORITES) { it + pkgs }
    suspend fun toggleQuickStop(pkg: String) = change(Keys.QUICK_STOP_LIST) { if (pkg in it) it - pkg else it + pkg }
    suspend fun addToQuickStop(pkgs: Set<String>) = change(Keys.QUICK_STOP_LIST) { it + pkgs }
    suspend fun clearQuickStop() = change(Keys.QUICK_STOP_LIST) { emptySet() }

    // ---- Modes ----

    private fun parseModes(text: String?): List<Mode> =
        runCatching { Mode.listFromJson(JSONArray(text ?: "[]")) }.getOrDefault(emptyList())

    val modes: Flow<List<Mode>> = read { parseModes(it[Keys.MODES]) }

    private suspend fun changeModes(block: (List<Mode>) -> List<Mode>) {
        context.dataStore.edit { it[Keys.MODES] = Mode.listToJson(block(parseModes(it[Keys.MODES]))).toString() }
    }

    /** Adds [mode], or replaces the one with the same id in place. */
    suspend fun saveMode(mode: Mode) = changeModes { list ->
        if (list.any { it.id == mode.id }) list.map { if (it.id == mode.id) mode else it } else list + mode
    }

    suspend fun deleteMode(id: String) = changeModes { list -> list.filter { it.id != id } }

    // ---- History ----

    val history: Flow<List<HistoryEntry>> = read { HistoryEntry.listFromJson(it[Keys.HISTORY]) }

    suspend fun addHistory(action: HistoryAction, packages: Collection<String>, label: String) {
        if (packages.isEmpty()) return
        val entry = HistoryEntry(System.currentTimeMillis(), action, packages.toList(), label)
        context.dataStore.edit { prefs ->
            val entries = (listOf(entry) + HistoryEntry.listFromJson(prefs[Keys.HISTORY])).take(HistoryEntry.MAX_ENTRIES)
            prefs[Keys.HISTORY] = JSONArray().apply { entries.forEach { put(it.toJson()) } }.toString()
        }
    }

    suspend fun clearHistory() = write(Keys.HISTORY, "[]")

    suspend fun quickStopListNow(): Set<String> = quickStopList.first()
}
