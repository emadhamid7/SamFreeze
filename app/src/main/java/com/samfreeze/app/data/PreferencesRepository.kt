package com.samfreeze.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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
    val vibrate: Boolean = true,
    val showPackageNames: Boolean = true,
    val showRiskDots: Boolean = true,
    val confirmBeforeFreeze: Boolean = false,
    val refreshOnResume: Boolean = true,
    val uninstallEnabled: Boolean = true,
    val sortOrder: SortOrder = SortOrder.NAME,
    /** 0 means off. */
    val autoClearCacheMinutes: Int = 0,
    val autoQuickStopMinutes: Int = 0,
    val autoUpdate: Boolean = false,
    val notify: Boolean = true
)

/** Local settings, lists, modes and history. Nothing here ever leaves the phone. */
class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val USE_PALETTE = booleanPreferencesKey("use_palette")
        val VIBRATE = booleanPreferencesKey("vibrate")
        val SHOW_PACKAGE_NAMES = booleanPreferencesKey("show_package_names")
        val SHOW_RISK_DOTS = booleanPreferencesKey("show_risk_dots")
        val CONFIRM_BEFORE_FREEZE = booleanPreferencesKey("confirm_before_freeze")
        val REFRESH_ON_RESUME = booleanPreferencesKey("refresh_on_resume")
        val UNINSTALL_ENABLED = booleanPreferencesKey("advanced_uninstall_enabled")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val AUTO_CLEAR_CACHE = intPreferencesKey("auto_clear_cache_minutes")
        val AUTO_QUICK_STOP = intPreferencesKey("auto_quick_stop_minutes")
        val AUTO_UPDATE = booleanPreferencesKey("auto_update")
        val NOTIFY = booleanPreferencesKey("notify")
        val KEEP_FROZEN = stringSetPreferencesKey("keep_frozen")
        val NOTIFIED = stringSetPreferencesKey("notified")
        val UPDATING_TO = stringPreferencesKey("updating_to")
        val QUICK_STOP_LIST = stringSetPreferencesKey("quick_stop_list")
        val MODES = stringPreferencesKey("modes")
        val TILE_MODE = stringPreferencesKey("tile_mode")
        val MODES_CHECKED_AT = longPreferencesKey("modes_checked_at")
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
            vibrate = p[Keys.VIBRATE] ?: true,
            showPackageNames = p[Keys.SHOW_PACKAGE_NAMES] ?: true,
            showRiskDots = p[Keys.SHOW_RISK_DOTS] ?: true,
            confirmBeforeFreeze = p[Keys.CONFIRM_BEFORE_FREEZE] ?: false,
            refreshOnResume = p[Keys.REFRESH_ON_RESUME] ?: true,
            uninstallEnabled = p[Keys.UNINSTALL_ENABLED] ?: true,
            sortOrder = SortOrder.values().firstOrNull { it.name == p[Keys.SORT_ORDER] } ?: SortOrder.NAME,
            autoClearCacheMinutes = p[Keys.AUTO_CLEAR_CACHE] ?: 0,
            autoQuickStopMinutes = p[Keys.AUTO_QUICK_STOP] ?: 0,
            autoUpdate = p[Keys.AUTO_UPDATE] ?: false,
            notify = p[Keys.NOTIFY] ?: true
        )
    }

    suspend fun setTheme(value: String) = write(Keys.THEME, value)
    suspend fun setUsePalette(value: Boolean) = write(Keys.USE_PALETTE, value)
    suspend fun setVibrate(value: Boolean) = write(Keys.VIBRATE, value)
    suspend fun setShowPackageNames(value: Boolean) = write(Keys.SHOW_PACKAGE_NAMES, value)
    suspend fun setShowRiskDots(value: Boolean) = write(Keys.SHOW_RISK_DOTS, value)
    suspend fun setConfirmBeforeFreeze(value: Boolean) = write(Keys.CONFIRM_BEFORE_FREEZE, value)
    suspend fun setRefreshOnResume(value: Boolean) = write(Keys.REFRESH_ON_RESUME, value)
    suspend fun setUninstallEnabled(value: Boolean) = write(Keys.UNINSTALL_ENABLED, value)
    suspend fun setSortOrder(value: SortOrder) = write(Keys.SORT_ORDER, value.name)
    suspend fun setAutoClearCacheMinutes(value: Int) = write(Keys.AUTO_CLEAR_CACHE, value)
    suspend fun setAutoUpdate(value: Boolean) = write(Keys.AUTO_UPDATE, value)
    suspend fun setNotify(value: Boolean) = write(Keys.NOTIFY, value)
    suspend fun setAutoQuickStopMinutes(value: Int) = write(Keys.AUTO_QUICK_STOP, value)

    // ---- Lists ----

    val quickStopList: Flow<Set<String>> = read { it[Keys.QUICK_STOP_LIST] ?: emptySet() }

    private suspend fun change(key: Preferences.Key<Set<String>>, block: (Set<String>) -> Set<String>) {
        context.dataStore.edit { it[key] = block(it[key] ?: emptySet()) }
    }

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

    suspend fun modesNow(): List<Mode> = modes.first()

    /** The id of the mode behind the quick panel button, or null when none was picked. */
    val tileMode: Flow<String?> = read { p -> p[Keys.TILE_MODE]?.ifEmpty { null } }

    /** Puts the mode with this [id] behind the quick panel button, or takes it away from there. */
    suspend fun setTileMode(id: String, on: Boolean) {
        context.dataStore.edit {
            if (on) it[Keys.TILE_MODE] = id
            else if (it[Keys.TILE_MODE] == id) it.remove(Keys.TILE_MODE)
        }
    }

    suspend fun tileModeNow(): Mode? = tileMode.first()?.let { id -> modesNow().firstOrNull { it.id == id } }

    /** Up to when scheduled changes have been carried out. 0 before the first time. */
    suspend fun modesCheckedAt(): Long = context.dataStore.data.first()[Keys.MODES_CHECKED_AT] ?: 0L

    suspend fun setModesCheckedAt(time: Long) = write(Keys.MODES_CHECKED_AT, time)

    // ---- History ----

    val history: Flow<List<HistoryEntry>> = read { HistoryEntry.listFromJson(it[Keys.HISTORY]) }

    suspend fun addHistory(action: HistoryAction, packages: Collection<String>, label: String) {
        if (packages.isEmpty()) return
        val entry = HistoryEntry(System.currentTimeMillis(), action, packages.toList(), label)
        context.dataStore.edit { prefs ->
            val entries = (listOf(entry) + HistoryEntry.listFromJson(prefs[Keys.HISTORY])).take(HistoryEntry.MAX_ENTRIES)
            prefs[Keys.HISTORY] = JSONArray().apply { entries.forEach { put(it.toJson()) } }.toString()
            // Every freeze and unfreeze passes through here, so this list can't miss one.
            prefs[Keys.KEEP_FROZEN]?.let { keep ->
                when (action) {
                    HistoryAction.FREEZE -> prefs[Keys.KEEP_FROZEN] = keep + packages
                    HistoryAction.UNFREEZE, HistoryAction.UNINSTALL -> prefs[Keys.KEEP_FROZEN] = keep - packages.toSet()
                    else -> Unit
                }
            }
        }
    }

    /** Apps that were frozen here and are meant to stay that way. */
    val keepFrozen: Flow<Set<String>> = read { it[Keys.KEEP_FROZEN] ?: emptySet() }

    /** Null until [startKeepFrozen]. */
    suspend fun keepFrozenNow(): Set<String>? = context.dataStore.data.first()[Keys.KEEP_FROZEN]

    suspend fun startKeepFrozen(packages: Set<String>) = write(Keys.KEEP_FROZEN, packages)

    suspend fun forgetFrozen(packages: Set<String>) = change(Keys.KEEP_FROZEN) { it - packages }

    // ---- Notifications ----

    /** What was already told, so it isn't told again every day. */
    suspend fun notifiedNow(): Set<String> = context.dataStore.data.first()[Keys.NOTIFIED] ?: emptySet()

    suspend fun changeNotified(block: (Set<String>) -> Set<String>) = change(Keys.NOTIFIED, block)

    /** The version an auto update is installing. Android ends the app before it can say that it worked. */
    suspend fun updatingTo(): String = context.dataStore.data.first()[Keys.UPDATING_TO].orEmpty()

    suspend fun setUpdatingTo(version: String) = write(Keys.UPDATING_TO, version)

    suspend fun clearHistory() = write(Keys.HISTORY, "[]")

    suspend fun quickStopListNow(): Set<String> = quickStopList.first()
}
