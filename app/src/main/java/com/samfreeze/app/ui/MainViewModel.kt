package com.samfreeze.app.ui

import android.app.ActivityManager
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.annotation.PluralsRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.samfreeze.app.R
import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.data.AppSettings
import com.samfreeze.app.data.Backup
import com.samfreeze.app.data.PackageRepository.OpResult
import com.samfreeze.app.data.Release
import com.samfreeze.app.model.AppDetails
import com.samfreeze.app.model.AppInfo
import com.samfreeze.app.model.AppState
import com.samfreeze.app.model.AppStorage
import com.samfreeze.app.model.FreezeLevel
import com.samfreeze.app.model.HistoryAction
import com.samfreeze.app.model.HistoryEntry
import com.samfreeze.app.model.Mode
import com.samfreeze.app.model.UadPackageInfo
import com.samfreeze.app.modes.ModeScheduler
import com.samfreeze.app.util.ProtectedPackages
import com.samfreeze.app.work.Automation
import com.samfreeze.app.work.FrozenWatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RootState { CHECKING, AVAILABLE, UNAVAILABLE }

data class Progress(val current: Int, val total: Int, val label: String)

/** Apps an action did not work on, with the reason the system gave. */
data class Failures(val succeeded: Int, val failed: List<Pair<String, String>>)

data class DeviceStats(val ramUsed: Long, val ramTotal: Long, val storageUsed: Long, val storageTotal: Long)

/** Where the app's own update stands. */
sealed class UpdateState {
    object Unknown : UpdateState()
    object Checking : UpdateState()
    object Latest : UpdateState()
    data class Available(val release: Release) : UpdateState()
    data class Downloading(val percent: Int) : UpdateState()
    object Installing : UpdateState()
    data class Failed(val reason: String) : UpdateState()
}

data class UiState(
    /** False until the settings are in, so the app never flashes the wrong theme. */
    val settingsLoaded: Boolean = false,
    val root: RootState = RootState.CHECKING,
    val loading: Boolean = true,
    val apps: List<AppInfo> = emptyList(),
    /** Packages with a change under way. Their switch already shows the new position. */
    val busy: Set<String> = emptySet(),
    val settings: AppSettings = AppSettings(),
    val quickStop: Set<String> = emptySet(),
    val modes: List<Mode> = emptyList(),
    /** The mode behind the quick panel button. */
    val tileMode: String? = null,
    val history: List<HistoryEntry> = emptyList(),
    /** Frozen here and never unfrozen here. */
    val keepFrozen: Set<String> = emptySet(),
    /** Which of those were found running at the last refresh. */
    val foundActive: Set<String> = emptySet(),
    val storage: Map<String, AppStorage> = emptyMap(),
    /** Null until it has been read. */
    val lastUsed: Map<String, Long>? = null,
    val usageLoading: Boolean = false,
    val uninstalled: List<AppInfo>? = null,
    val device: DeviceStats? = null,
    val listSize: Int = 0,
    val listUpdating: Boolean = false,
    val update: UpdateState = UpdateState.Unknown,
    val progress: Progress? = null,
    val failures: Failures? = null
) {
    val frozenCount: Int get() = apps.count { it.isFrozen }
    val runningCount: Int get() = apps.count { it.isRunning && !it.isFrozen }

    /** Apps that were frozen here, but that something else switched on again. */
    val cameBack: List<AppInfo>
        get() = if (progress != null) emptyList()
        else apps.filter { it.packageName in foundActive && it.packageName in keepFrozen && !it.isFrozen && it.packageName !in busy }

    fun app(packageName: String): AppInfo? = apps.firstOrNull { it.packageName == packageName }

    /** Whether the switch for this app should show as on. */
    fun showsFrozen(app: AppInfo): Boolean = if (app.packageName in busy) !app.isFrozen else app.isFrozen
}

/** Shared by every screen, so a change made on one is already there on the next. */
class MainViewModel(private val app: SamFreezeApp, start: Boolean = true) : ViewModel() {

    private val packages = app.packages
    private val prefs = app.preferences

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var refreshJob: Job? = null
    private var usageGranted = false

    init {
        if (start) {
            app.prepareDebloatList()
            observe()
            checkRoot()
            Automation.scheduleFrozenWatch(app)
        }
    }

    private fun observe() {
        viewModelScope.launch { prefs.settings.collect { v -> _state.update { it.copy(settings = v, settingsLoaded = true) } } }
        viewModelScope.launch { prefs.quickStopList.collect { v -> _state.update { it.copy(quickStop = v) } } }
        viewModelScope.launch { prefs.modes.collect { v -> _state.update { it.copy(modes = v) } } }
        viewModelScope.launch { prefs.keepFrozen.collect { v -> _state.update { it.copy(keepFrozen = v) } } }
        viewModelScope.launch { prefs.tileMode.collect { v -> _state.update { it.copy(tileMode = v) } } }
        viewModelScope.launch { app.changedOutside.collect { if (_state.value.root == RootState.AVAILABLE) refresh() } }
        viewModelScope.launch { prefs.history.collect { v -> _state.update { it.copy(history = v) } } }
        viewModelScope.launch {
            app.uadList.entries.collect { list ->
                _state.update { s -> s.copy(listSize = list.size, apps = s.apps.withDebloatInfo(list)) }
            }
        }
    }

    private fun List<AppInfo>.withDebloatInfo(list: Map<String, UadPackageInfo>) =
        map { it.copy(uadInfo = list[it.packageName]) }

    // ---- Loading ----

    fun checkRoot() {
        _state.update { it.copy(root = RootState.CHECKING) }
        viewModelScope.launch {
            val ok = app.rootShell.checkRoot()
            _state.update { it.copy(root = if (ok) RootState.AVAILABLE else RootState.UNAVAILABLE) }
            if (ok) {
                refresh()
                // Catches up on scheduled modes that Android or a missing root got in the way of.
                app.scope.launch { ModeScheduler.sync(app) }
            }
        }
    }

    /** Called when the app comes back to the front. */
    fun onResume() {
        viewModelScope.launch {
            if (!prefs.settings.first().refreshOnResume) return@launch
            if (_state.value.root == RootState.AVAILABLE && !_state.value.loading) refresh()
        }
    }

    /** Re-reads every app and its state. The list stays on screen while this runs. */
    fun refresh(): Job {
        refreshJob?.let { if (it.isActive) return it }
        return viewModelScope.launch {
            val apps = packages.loadInstalledApps()
            val running = packages.runningPackages()
            FrozenWatch.prepare(app)
            val keep = prefs.keepFrozenNow().orEmpty()
            _state.update { s ->
                s.copy(
                    loading = false,
                    // Half way through a change, apps are briefly out of step with the list.
                    foundActive = if (s.progress != null) emptySet()
                    else apps.filter { !it.isFrozen && it.packageName in keep && it.packageName !in s.busy }.map { it.packageName }.toSet(),
                    apps = apps.map { it.copy(isRunning = it.packageName in running) }
                        .withDebloatInfo(app.uadList.entries.value)
                )
            }
            refreshDeviceStats()
        }.also { refreshJob = it }
    }

    private suspend fun refreshRunning() {
        val running = packages.runningPackages()
        _state.update { s -> s.copy(apps = s.apps.map { it.copy(isRunning = it.packageName in running) }) }
        refreshDeviceStats()
    }

    private suspend fun refreshDeviceStats() = withContext(Dispatchers.IO) {
        val stats = runCatching {
            val memory = ActivityManager.MemoryInfo()
            app.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
            val data = StatFs(Environment.getDataDirectory().path)
            DeviceStats(
                ramUsed = memory.totalMem - memory.availMem,
                ramTotal = memory.totalMem,
                storageUsed = data.totalBytes - data.availableBytes,
                storageTotal = data.totalBytes
            )
        }.getOrNull()
        _state.update { it.copy(device = stats) }
    }

    private suspend fun ensureUsageAccess() {
        if (usageGranted) return
        packages.grantUsageAccess()
        usageGranted = true
    }

    /** Reads last-used times, and with [sizes] also every app's size, which takes a few seconds. */
    fun loadUsage(sizes: Boolean) {
        if (_state.value.usageLoading || _state.value.root != RootState.AVAILABLE) return
        _state.update { it.copy(usageLoading = true) }
        viewModelScope.launch {
            ensureUsageAccess()
            val used = packages.lastUsedTimes()
            _state.update { it.copy(lastUsed = used) }
            if (sizes) {
                val all = packages.storageOfAll(_state.value.apps.map { it.packageName })
                _state.update { it.copy(storage = all) }
            }
            _state.update { it.copy(usageLoading = false) }
        }
    }

    fun loadStorage(packageName: String) {
        viewModelScope.launch {
            ensureUsageAccess()
            packages.storageOf(packageName)?.let { found ->
                _state.update { it.copy(storage = it.storage + (packageName to found)) }
            }
            if (_state.value.lastUsed == null) {
                val used = packages.lastUsedTimes()
                _state.update { it.copy(lastUsed = used) }
            }
        }
    }

    // ---- Freezing ----

    private fun setAppState(packageName: String, state: AppState) = _state.update { s ->
        s.copy(apps = s.apps.map {
            if (it.packageName == packageName) {
                it.copy(state = state, isRunning = it.isRunning && state != AppState.FROZEN)
            } else it
        })
    }

    /** True when freezing this app deserves a warning even if confirmations are off. */
    fun isRisky(target: AppInfo): Boolean =
        target.uadInfo?.freezeLevel.let { it == FreezeLevel.EXPERT || it == FreezeLevel.UNSAFE } ||
            target.packageName == ProtectedPackages.keyboardPackage(app)

    /** The apps among [packageNames] that freezing them all would still change. */
    fun notFrozen(packageNames: Collection<String>): List<AppInfo> {
        val wanted = packageNames.toSet()
        return _state.value.apps.filter { it.packageName in wanted && !it.isFrozen }
    }

    fun setFrozen(target: AppInfo, freeze: Boolean, then: () -> Unit = {}) {
        val pkg = target.packageName
        if (pkg in _state.value.busy || target.isFrozen == freeze) return
        _state.update { it.copy(busy = it.busy + pkg) }
        viewModelScope.launch {
            val result = if (freeze) packages.freeze(pkg) else packages.unfreeze(pkg)
            setAppState(pkg, packages.resolveState(pkg))
            _state.update { it.copy(busy = it.busy - pkg) }
            when (result) {
                is OpResult.Success -> {
                    prefs.addHistory(if (freeze) HistoryAction.FREEZE else HistoryAction.UNFREEZE, listOf(pkg), target.label)
                    then()
                }
                is OpResult.Failure ->
                    _state.update { it.copy(failures = Failures(0, listOf(target.label to result.reason))) }
            }
        }
    }

    fun setFrozen(packageNames: Collection<String>, freeze: Boolean, label: String? = null) {
        val wanted = packageNames.toSet()
        val targets = _state.value.apps.filter { it.packageName in wanted && it.isFrozen != freeze }
        batch(
            targets = targets,
            action = if (freeze) HistoryAction.FREEZE else HistoryAction.UNFREEZE,
            label = label,
            done = if (freeze) R.plurals.apps_frozen else R.plurals.apps_unfrozen
        ) { target ->
            val result = if (freeze) packages.freeze(target.packageName) else packages.unfreeze(target.packageName)
            setAppState(target.packageName, packages.resolveState(target.packageName))
            result
        }
    }

    fun unfreezeAll() = setFrozen(_state.value.apps.filter { it.isFrozen }.map { it.packageName }, freeze = false)

    /**
     * Runs [operation] on each target behind the progress dialog. Afterwards it
     * shows a short message, or the list of failures if there were any.
     */
    private fun batch(
        targets: List<AppInfo>,
        action: HistoryAction,
        label: String?,
        @PluralsRes done: Int,
        operation: suspend (AppInfo) -> OpResult
    ) {
        if (_state.value.progress != null) return
        if (targets.isEmpty()) {
            toast(app.getString(R.string.nothing_to_do))
            return
        }
        viewModelScope.launch {
            val ok = mutableListOf<AppInfo>()
            val failed = mutableListOf<Pair<String, String>>()
            targets.forEachIndexed { index, target ->
                _state.update { it.copy(progress = Progress(index + 1, targets.size, target.label)) }
                when (val result = operation(target)) {
                    is OpResult.Success -> ok += target
                    is OpResult.Failure -> failed += target.label to result.reason
                }
            }
            prefs.addHistory(action, ok.map { it.packageName }, label ?: describe(ok))
            _state.update { it.copy(progress = null, failures = if (failed.isEmpty()) null else Failures(ok.size, failed)) }
            if (failed.isEmpty()) toast(app.resources.getQuantityString(done, ok.size, ok.size))
        }
    }

    private fun describe(apps: List<AppInfo>): String = when {
        apps.isEmpty() -> ""
        apps.size == 1 -> apps[0].label
        else -> app.getString(R.string.name_and_n_more, apps[0].label, apps.size - 1)
    }

    fun clearFailures() = _state.update { it.copy(failures = null) }

    // ---- Other actions ----

    fun forceStop(packageNames: Collection<String>, label: String? = null) {
        viewModelScope.launch {
            val stopped = packages.forceStop(packageNames)
            if (stopped.isEmpty()) {
                toast(app.getString(R.string.could_not_stop))
                return@launch
            }
            prefs.addHistory(
                HistoryAction.FORCE_STOP, stopped,
                label ?: describe(_state.value.apps.filter { it.packageName in stopped })
            )
            toast(app.resources.getQuantityString(R.plurals.apps_stopped, stopped.size, stopped.size))
            refreshRunning()
        }
    }

    fun uninstall(target: AppInfo, then: () -> Unit) {
        viewModelScope.launch {
            when (val result = packages.uninstallForUser(target.packageName)) {
                is OpResult.Success -> {
                    prefs.addHistory(HistoryAction.UNINSTALL, listOf(target.packageName), target.label)
                    _state.update { s ->
                        s.copy(apps = s.apps.filter { it.packageName != target.packageName }, uninstalled = null)
                    }
                    toast(app.getString(R.string.app_uninstalled, target.label))
                    then()
                }
                is OpResult.Failure ->
                    _state.update { it.copy(failures = Failures(0, listOf(target.label to result.reason))) }
            }
        }
    }

    fun loadUninstalled() {
        viewModelScope.launch {
            val list = packages.loadUninstalledApps()
            _state.update { it.copy(uninstalled = list) }
        }
    }

    fun restore(target: AppInfo) {
        if (target.packageName in _state.value.busy) return
        _state.update { it.copy(busy = it.busy + target.packageName) }
        viewModelScope.launch {
            val result = packages.restore(target.packageName)
            _state.update { it.copy(busy = it.busy - target.packageName) }
            when (result) {
                is OpResult.Success -> {
                    prefs.addHistory(HistoryAction.RESTORE, listOf(target.packageName), target.label)
                    toast(app.getString(R.string.app_restored, target.label))
                    loadUninstalled()
                    refresh()
                }
                is OpResult.Failure ->
                    _state.update { it.copy(failures = Failures(0, listOf(target.label to result.reason))) }
            }
        }
    }

    fun clearCache(target: AppInfo) {
        viewModelScope.launch {
            val ok = packages.clearCache(target.packageName)
            toast(app.getString(if (ok) R.string.cache_cleared else R.string.cache_failed))
            if (ok) loadStorage(target.packageName)
        }
    }

    suspend fun cacheFootprint(): Long? = packages.cacheFootprint()

    suspend fun clearAllCaches(): Long? {
        val freed = packages.clearAllCaches()
        if (freed != null) {
            prefs.addHistory(HistoryAction.CLEAR_CACHE, listOf("*"), formatBytes(freed))
            refreshDeviceStats()
        }
        return freed
    }

    suspend fun isBackgroundAllowed(packageName: String): Boolean = packages.isBackgroundAllowed(packageName)

    suspend fun setBackgroundAllowed(packageName: String, allowed: Boolean): Boolean =
        packages.setBackgroundAllowed(packageName, allowed)

    suspend fun details(packageName: String): AppDetails? = packages.details(packageName)

    fun launchIntent(packageName: String) = packages.launchIntent(packageName)

    // ---- Lists, modes, history ----

    fun toggleQuickStop(packageName: String) = edit { prefs.toggleQuickStop(packageName) }
    fun clearQuickStop() = edit { prefs.clearQuickStop() }

    fun addToQuickStop(packageNames: Set<String>) = edit {
        prefs.addToQuickStop(packageNames)
        toast(app.getString(R.string.added_to_quick_stop))
    }

    /** [onTile] puts the mode behind the quick panel button, in place of any other. */
    fun saveMode(mode: Mode, onTile: Boolean) = changeModes {
        prefs.saveMode(mode)
        prefs.setTileMode(mode.id, onTile)
    }

    fun deleteMode(id: String) = changeModes {
        prefs.deleteMode(id)
        prefs.setTileMode(id, false)
    }

    /** Outlives the screen, so a schedule is never saved without its alarm. */
    private fun changeModes(change: suspend () -> Unit) {
        app.scope.launch {
            change()
            ModeScheduler.reschedule(app)
        }
    }

    /** These are fine as they are, so they are no longer brought up. */
    fun leaveActive(packageNames: Set<String>) = edit { prefs.forgetFrozen(packageNames) }
    fun clearHistory() = edit { prefs.clearHistory() }

    // ---- Settings ----

    fun edit(block: suspend com.samfreeze.app.data.PreferencesRepository.() -> Unit) {
        viewModelScope.launch { prefs.block() }
    }

    fun setAutoClearCache(minutes: Int) = edit {
        setAutoClearCacheMinutes(minutes)
        Automation.scheduleCacheClear(app, minutes)
    }

    fun setAutoQuickStop(minutes: Int) = edit {
        setAutoQuickStopMinutes(minutes)
        Automation.scheduleQuickStop(app, minutes)
    }

    fun setAutoUpdate(on: Boolean) = edit {
        setAutoUpdate(on)
        Automation.scheduleUpdates(app, on)
    }

    val appVersion: String get() = app.updater.currentVersion

    private fun setUpdate(update: UpdateState) = _state.update { it.copy(update = update) }

    /** Looks for a new version. [onFound] is called when there is one. */
    fun checkForUpdate(onFound: () -> Unit) {
        when (_state.value.update) {
            is UpdateState.Checking, is UpdateState.Downloading, is UpdateState.Installing -> return
            else -> setUpdate(UpdateState.Checking)
        }
        viewModelScope.launch {
            app.updater.findUpdate().fold(
                onSuccess = { release ->
                    setUpdate(if (release == null) UpdateState.Latest else UpdateState.Available(release))
                    if (release != null) onFound()
                },
                onFailure = { setUpdate(UpdateState.Failed(app.getString(R.string.update_check_failed))) }
            )
        }
    }

    fun installUpdate(release: Release) {
        setUpdate(UpdateState.Downloading(0))
        viewModelScope.launch {
            val apk = app.updater.download(release) { setUpdate(UpdateState.Downloading(it)) }.getOrNull()
            if (apk == null) {
                setUpdate(UpdateState.Failed(app.getString(R.string.update_download_failed)))
                return@launch
            }
            setUpdate(UpdateState.Installing)
            val problem = app.updater.install(apk, reopen = true)
            setUpdate(UpdateState.Failed(app.getString(R.string.update_install_failed, problem)))
        }
    }

    fun updateDebloatList() {
        if (_state.value.listUpdating) return
        _state.update { it.copy(listUpdating = true) }
        viewModelScope.launch {
            val result = app.uadList.downloadLatest()
            _state.update { it.copy(listUpdating = false) }
            toast(
                result.fold(
                    onSuccess = { app.getString(R.string.list_updated, it) },
                    onFailure = { app.getString(R.string.list_update_failed) }
                )
            )
        }
    }

    // ---- Backup ----

    suspend fun createBackup(): Backup = Backup(
        frozen = _state.value.apps.filter { it.isFrozen }.map { it.packageName }.toSet(),
        quickStop = prefs.quickStopList.first(),
        modes = prefs.modes.first()
    )

    /** Adds the lists from [backup] to the current ones. Returns the apps that were frozen back then and aren't now. */
    suspend fun applyBackup(backup: Backup): List<String> {
        val apps = _state.value.apps
        prefs.addToQuickStop(backup.quickStop.intersect(apps.mapTo(HashSet()) { it.packageName }))
        backup.modes.forEach { mode ->
            // Nobody has agreed on this phone to freezing risky apps unasked.
            val risky = apps.any { it.packageName in mode.packages && isRisky(it) }
            prefs.saveMode(if (risky) mode.copy(schedule = null) else mode)
            if (risky) prefs.setTileMode(mode.id, false)
        }
        ModeScheduler.reschedule(app)
        toast(app.getString(R.string.backup_restored))
        return notFrozen(backup.frozen).map { it.packageName }
    }

    fun toast(text: String) = Toast.makeText(app, text, Toast.LENGTH_SHORT).show()
}

internal fun formatBytes(bytes: Long): String {
    // Decimal units, the way Android's own storage screens count.
    val mb = bytes / 1_000_000.0
    return when {
        bytes < 1_000_000 -> "%.0f KB".format(bytes / 1000.0)
        mb < 1000 -> if (mb < 100) "%.1f MB".format(mb) else "%.0f MB".format(mb)
        else -> "%.2f GB".format(mb / 1000)
    }
}
