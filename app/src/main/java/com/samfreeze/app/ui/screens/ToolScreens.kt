package com.samfreeze.app.ui.screens

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.model.AppInfo
import com.samfreeze.app.model.FreezeLevel
import com.samfreeze.app.model.HistoryAction
import com.samfreeze.app.model.HistoryEntry
import com.samfreeze.app.ui.MainViewModel
import com.samfreeze.app.ui.RootState
import com.samfreeze.app.ui.UiState
import com.samfreeze.app.ui.formatBytes
import com.samfreeze.app.ui.oneui.Card
import com.samfreeze.app.ui.oneui.ConfirmDialog
import com.samfreeze.app.ui.oneui.Divider
import com.samfreeze.app.ui.oneui.EmptyState
import com.samfreeze.app.ui.oneui.Hint
import com.samfreeze.app.ui.oneui.Icon
import com.samfreeze.app.ui.oneui.IconBadge
import com.samfreeze.app.ui.oneui.Icons
import com.samfreeze.app.ui.oneui.ListRow
import com.samfreeze.app.ui.oneui.MenuItem
import com.samfreeze.app.ui.oneui.MoreButton
import com.samfreeze.app.ui.oneui.PillButton
import com.samfreeze.app.ui.oneui.Screen
import com.samfreeze.app.ui.oneui.SearchToolbar
import com.samfreeze.app.ui.oneui.SectionTitle
import com.samfreeze.app.ui.oneui.SegmentLook
import com.samfreeze.app.ui.oneui.Segments
import com.samfreeze.app.ui.oneui.Spinner
import com.samfreeze.app.ui.oneui.Switch
import com.samfreeze.app.ui.oneui.Text
import com.samfreeze.app.ui.oneui.ToolbarButton
import com.samfreeze.app.ui.oneui.cardItems
import com.samfreeze.app.ui.oneui.rememberSwipeState
import com.samfreeze.app.ui.oneui.toFirstRow
import com.samfreeze.app.ui.theme.OneUi
import com.samfreeze.app.ui.theme.onRiskFill
import com.samfreeze.app.ui.theme.riskColor
import com.samfreeze.app.ui.theme.riskFill
import com.samfreeze.app.ui.theme.riskTint
import kotlinx.coroutines.launch

@Composable
fun levelDescription(level: FreezeLevel): String = stringResource(
    when (level) {
        FreezeLevel.RECOMMENDED -> R.string.level_recommended_desc
        FreezeLevel.ADVANCED -> R.string.level_advanced_desc
        FreezeLevel.EXPERT -> R.string.level_expert_desc
        FreezeLevel.UNSAFE -> R.string.level_unsafe_desc
    }
)

private fun LazyListScope.loadingItem() = item(key = "loading") {
    Box(Modifier.fillMaxWidth().padding(top = 60.dp), Alignment.Center) { Spinner() }
}

/** Rows with a freeze switch, asking first where that is wanted. Shared by the tool screens. */
@Composable
private fun rememberFreezeRequest(state: UiState, vm: MainViewModel): (AppInfo, Boolean) -> Unit {
    var pending by remember { mutableStateOf<AppInfo?>(null) }
    pending?.let { app -> FreezeDialog(app, vm.isRisky(app), { pending = null }) { vm.setFrozen(app, true) } }
    return { app, freeze ->
        if (freeze && (state.settings.confirmBeforeFreeze || vm.isRisky(app))) pending = app
        else vm.setFrozen(app, freeze)
    }
}

/** Apps the UAD list knows, grouped by how safe they are to freeze. A search looks through all groups at once. */
@Composable
fun DebloatScreen(state: UiState, vm: MainViewModel, open: (String) -> Unit, onBack: () -> Unit) {
    var level by rememberSaveable { mutableStateOf(FreezeLevel.RECOMMENDED) }
    val swipe = rememberSwipeState(FreezeLevel.values().toList(), level) { level = it }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val requestFreeze = rememberFreezeRequest(state, vm)
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    val searching = query != null
    val words = query?.trim().orEmpty()
    val apps = remember(state.apps, level, words) {
        if (words.isEmpty()) state.apps.filter { it.uadInfo?.freezeLevel == level }.byName()
        else {
            val rated = state.apps.filter { it.uadInfo != null }
            val named = rated.matching(words).byName()
            // Apps that only mention it in their description come after those that are called it.
            named + (rated - named.toSet()).filter { it.uadInfo?.description?.contains(words, ignoreCase = true) == true }.byName()
        }
    }
    BackHandler(enabled = searching) { query = null }
    LaunchedEffect(words) { if (searching) listState.scrollToItem(0) }

    var shown by remember { mutableStateOf(level) }
    LaunchedEffect(level) {
        if (shown != level) {
            shown = level
            listState.toFirstRow(density, docked = false)
        }
    }

    val tint = riskTint(level)
    Screen(
        title = stringResource(R.string.debloat),
        subtitle = when {
            state.listUpdating -> stringResource(R.string.list_updating)
            state.listSize > 0 -> stringResource(R.string.list_size, state.listSize)
            else -> stringResource(R.string.debloat_desc)
        },
        onBack = onBack,
        listState = listState,
        expandable = !searching,
        toolbar = if (!searching) null else {
            { SearchToolbar(query.orEmpty(), { query = it }, onClose = { query = null }) }
        },
        swipe = if (searching || state.loading) null else swipe,
        actions = {
            if (state.listUpdating) Box(Modifier.size(44.dp), Alignment.Center) { Spinner(size = 20.dp) }
            else ToolbarButton(Icons.Sync, stringResource(R.string.update_list), vm::updateDebloatList)
            ToolbarButton(Icons.Search, stringResource(R.string.search), { query = "" })
        },
        pinned = if (state.loading || searching) null else {
            {
                Segments(
                    FreezeLevel.values().map { it to levelName(it) }, swipe.target, swipe::go,
                    look = { SegmentLook(riskColor(it), riskFill(it), onRiskFill(it)) }, modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        },
    ) {
        if (notReady(state, vm::checkRoot)) return@Screen
        if (!searching) item(key = "about") {
            Card(swipe.content.padding(top = 4.dp, bottom = 10.dp), color = riskTint(level, strong = true)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(riskFill(level)), Alignment.Center) {
                        Icon(if (level == FreezeLevel.RECOMMENDED) Icons.Care else Icons.Warning, null, tint = onRiskFill(level), size = 23.dp)
                    }
                    Column(Modifier.weight(1f).padding(start = 15.dp)) {
                        Text(pluralStringResource(R.plurals.n_apps_on_phone, apps.size, apps.size), weight = FontWeight.SemiBold)
                        Text(levelDescription(level), Modifier.padding(top = 2.dp), size = 14.sp, color = OneUi.colors.text.copy(alpha = 0.68f))
                    }
                }
            }
        }
        if (apps.isEmpty()) item(key = "empty") {
            if (words.isEmpty()) EmptyState(Icons.Check, stringResource(R.string.no_apps_here))
            else EmptyState(Icons.Search, stringResource(R.string.no_results))
        }
        else cardItems(
            apps, key = { it.packageName }, dividerInset = AppDividerInset,
            // Search results come from every group, so they keep the plain colour.
            color = if (words.isEmpty()) tint else null, modifier = swipe.content
        ) { app ->
            val frozen = state.showsFrozen(app)
            val openInfo = { open(Routes.details(app.packageName)) }
            AppRow(
                app, frozen = frozen, subtitleLines = 2,
                showRisk = words.isNotEmpty(), // Results come from every group.
                subtitle = app.uadInfo?.description?.lineSequence()?.firstOrNull { it.isNotBlank() } ?: app.packageName,
                onClick = openInfo,
                trailing = { RowSwitch(frozen, { requestFreeze(app, it) }, onInfo = openInfo) }
            )
        }
        item(key = "source") { Hint(stringResource(R.string.debloat_source)) }
    }
}

@Composable
fun FrozenScreen(state: UiState, vm: MainViewModel, open: (String) -> Unit, onBack: () -> Unit) {
    var confirmAll by remember { mutableStateOf(false) }
    val frozen = remember(state.apps) { state.apps.filter { it.isFrozen }.byName() }
    Screen(
        title = stringResource(R.string.frozen_apps),
        subtitle = pluralStringResource(R.plurals.n_apps, frozen.size, frozen.size),
        onBack = onBack,
        actions = {
            MoreButton(listOf(MenuItem(stringResource(R.string.unfreeze_all), enabled = frozen.isNotEmpty()) { confirmAll = true }))
        }
    ) {
        if (notReady(state, vm::checkRoot)) return@Screen
        if (frozen.isEmpty()) item(key = "empty") {
            EmptyState(Icons.Snowflake, stringResource(R.string.no_frozen_apps), stringResource(R.string.no_frozen_apps_body))
        } else cardItems(frozen, key = { it.packageName }, dividerInset = AppDividerInset) { app ->
            AppRow(
                app, subtitle = app.packageName, frozen = false,
                onClick = { open(Routes.details(app.packageName)) },
                trailing = {
                    PillButton(
                        stringResource(R.string.unfreeze), { vm.setFrozen(app, false) },
                        quiet = true, small = true, busy = app.packageName in state.busy
                    )
                }
            )
        }
    }
    if (confirmAll) ConfirmDialog(
        title = stringResource(R.string.unfreeze_all_title),
        message = pluralStringResource(R.plurals.unfreeze_all_body, frozen.size, frozen.size),
        confirm = stringResource(R.string.unfreeze),
        onDismiss = { confirmAll = false },
        onConfirm = vm::unfreezeAll
    )
}

private const val UNUSED_AFTER = 30L * DateUtils.DAY_IN_MILLIS

/** User apps installed over a month ago and not opened since. Null until usage has been read. */
fun unusedApps(state: UiState): List<AppInfo>? {
    // An empty answer means usage access is missing, not that nothing was ever used.
    val used = state.lastUsed?.takeIf { it.isNotEmpty() } ?: return null
    val limit = System.currentTimeMillis() - UNUSED_AFTER
    return state.apps.filter {
        !it.isSystemApp && !it.isFrozen && it.installedAt < limit && (used[it.packageName] ?: 0L) < limit
    }.sortedBy { used[it.packageName] ?: 0L }
}

@Composable
fun UnusedScreen(state: UiState, vm: MainViewModel, open: (String) -> Unit, onBack: () -> Unit) {
    val requestFreeze = rememberFreezeRequest(state, vm)
    var confirmAll by remember { mutableStateOf(false) }
    // Rows stay put after being frozen here, so the switch can be turned back.
    var frozenHere by rememberSaveable { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(Unit) { vm.loadUsage(sizes = false) }

    val unused = remember(state.apps, state.lastUsed) { unusedApps(state) }
    val shown = unused?.let { list -> (list + state.apps.filter { it.packageName in frozenHere }).distinctBy { it.packageName } }

    Screen(
        title = stringResource(R.string.unused_apps),
        subtitle = stringResource(R.string.unused_apps_desc),
        onBack = onBack
    ) {
        if (notReady(state, vm::checkRoot)) return@Screen
        when {
            shown == null && state.usageLoading -> loadingItem()
            shown == null -> item(key = "none") { EmptyState(Icons.Moon, stringResource(R.string.usage_unavailable)) }
            shown.isEmpty() -> item(key = "none") {
                EmptyState(Icons.Moon, stringResource(R.string.no_unused_apps), stringResource(R.string.no_unused_apps_body))
            }
            else -> {
                if (!unused.isNullOrEmpty()) item(key = "all") {
                    PillButton(
                        pluralStringResource(R.plurals.freeze_all_n, unused.size, unused.size), { confirmAll = true },
                        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 16.dp)
                    )
                }
                cardItems(shown, key = { it.packageName }, dividerInset = AppDividerInset) { app ->
                    val frozen = state.showsFrozen(app)
                    AppRow(
                        app, frozen = frozen,
                        subtitle = state.lastUsed?.get(app.packageName)?.let { relativeTime(it) } ?: stringResource(R.string.not_used_lately),
                        onClick = { open(Routes.details(app.packageName)) },
                        trailing = {
                            Switch(frozen, { on ->
                                if (on) frozenHere = frozenHere + app.packageName
                                requestFreeze(app, on)
                            })
                        }
                    )
                }
            }
        }
    }
    val risky = remember(unused, confirmAll) { if (confirmAll) unused.orEmpty().count { vm.isRisky(it) } else 0 }
    if (confirmAll && unused != null) ConfirmDialog(
        title = pluralStringResource(R.plurals.freeze_n_title, unused.size, unused.size),
        message = freezeManyMessage(risky),
        confirm = stringResource(R.string.freeze),
        danger = risky > 0,
        onDismiss = { confirmAll = false }
    ) {
        frozenHere = frozenHere + unused.map { it.packageName }
        vm.setFrozen(unused.map { it.packageName }, freeze = true)
    }
}

@Composable
fun CacheScreen(state: UiState, vm: MainViewModel, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var size by remember { mutableStateOf<Long?>(null) }
    var measured by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf(false) }
    val failedText = stringResource(R.string.cache_failed)
    val context = LocalContext.current

    LaunchedEffect(state.root) {
        if (state.root != RootState.AVAILABLE) return@LaunchedEffect
        size = vm.cacheFootprint()
        measured = true
    }

    Screen(title = stringResource(R.string.clean_cache), subtitle = stringResource(R.string.clean_cache_desc), onBack = onBack) {
        if (notReady(state, vm::checkRoot)) return@Screen
        item(key = "clean") {
            Card {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when {
                        !measured || working -> Spinner(Modifier.padding(vertical = 5.dp))
                        else -> Text(size?.let { formatBytes(it) } ?: "-", size = 40.sp, weight = FontWeight.SemiBold)
                    }
                    Text(
                        when {
                            working -> stringResource(R.string.cleaning)
                            !measured -> stringResource(R.string.measuring)
                            result != null -> result.orEmpty()
                            size == 0L -> stringResource(R.string.cache_empty)
                            else -> stringResource(R.string.can_be_cleaned)
                        },
                        Modifier.padding(top = 6.dp, bottom = 22.dp), size = 15.sp, color = OneUi.colors.textSecondary
                    )
                    PillButton(
                        stringResource(R.string.clean_now),
                        onClick = {
                            working = true
                            scope.launch {
                                val freed = vm.clearAllCaches()
                                result = if (freed == null) failedText else context.getString(R.string.freed, formatBytes(freed))
                                size = vm.cacheFootprint()
                                working = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = measured && !working && (size ?: 0L) > 0L
                    )
                }
            }
            Hint(stringResource(R.string.clean_cache_hint))
        }
        item(key = "auto") {
            Card {
                ListRow(
                    stringResource(R.string.auto_clean), subtitle = intervalName(state.settings.autoClearCacheMinutes),
                    subtitleColor = OneUi.colors.primary, onClick = { choosing = true }
                )
            }
        }
    }
    if (choosing) IntervalDialog(
        stringResource(R.string.auto_clean), state.settings.autoClearCacheMinutes, { choosing = false }, vm::setAutoClearCache
    )
}

/** System apps uninstalled for this user, with a way back. */
@Composable
fun RemovedScreen(state: UiState, vm: MainViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.loadUninstalled() }
    Screen(title = stringResource(R.string.removed_apps), subtitle = stringResource(R.string.removed_apps_desc), onBack = onBack) {
        if (notReady(state, vm::checkRoot)) return@Screen
        val list = state.uninstalled
        when {
            list == null -> loadingItem()
            list.isEmpty() -> item(key = "empty") {
                EmptyState(Icons.Restore, stringResource(R.string.no_removed_apps), stringResource(R.string.no_removed_apps_body))
            }
            else -> cardItems(list, key = { it.packageName }, dividerInset = AppDividerInset) { app ->
                ListRow(
                    app.label, subtitle = app.packageName, titleLines = 1, subtitleLines = 1,
                    leading = { AppIcon(app, frozen = false) },
                    trailing = {
                        PillButton(
                            stringResource(R.string.restore), { vm.restore(app) },
                            quiet = true, small = true, busy = app.packageName in state.busy
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun HistoryScreen(state: UiState, vm: MainViewModel, onBack: () -> Unit) {
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val requestFreeze = rememberFreezeManyRequest(state, vm)
    val days = remember(state.history) {
        state.history.groupBy {
            DateUtils.getRelativeTimeSpanString(it.time, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS).toString()
        }
    }
    Box(Modifier.fillMaxSize()) {
        Screen(
            title = stringResource(R.string.history), subtitle = stringResource(R.string.history_desc), onBack = onBack, listState = listState,
            actions = {
                MoreButton(listOf(MenuItem(stringResource(R.string.clear_history), enabled = state.history.isNotEmpty()) { confirmClear = true }))
            }
        ) {
            if (state.history.isEmpty()) item(key = "empty") { EmptyState(Icons.Clock, stringResource(R.string.no_history)) }
            days.forEach { (day, entries) ->
                item(key = "day_$day") { SectionTitle(day) }
                cardItems(entries.withIndex().toList(), key = { "$day${it.index}_${it.value.time}" }, dividerInset = 76.dp) { (_, entry) ->
                    HistoryRow(entry, canUndo = state.apps.isNotEmpty()) {
                        if (entry.action == HistoryAction.UNFREEZE) requestFreeze(entry.packages, null)
                        else vm.setFrozen(entry.packages, freeze = false)
                    }
                }
            }
        }
    }
    if (confirmClear) ConfirmDialog(
        title = stringResource(R.string.clear_history),
        message = stringResource(R.string.clear_history_body),
        confirm = stringResource(R.string.clear),
        onDismiss = { confirmClear = false },
        onConfirm = vm::clearHistory
    )
}

@Composable
private fun HistoryRow(entry: HistoryEntry, canUndo: Boolean, onUndo: () -> Unit) {
    val (icon, color, name) = when (entry.action) {
        HistoryAction.FREEZE -> Triple(Icons.Snowflake, Color(0xFF387AFF), R.string.history_frozen)
        HistoryAction.UNFREEZE -> Triple(Icons.Sun, Color(0xFFFF8126), R.string.history_unfrozen)
        HistoryAction.FORCE_STOP -> Triple(Icons.Stop, Color(0xFFDB3B26), R.string.history_stopped)
        HistoryAction.UNINSTALL -> Triple(Icons.Trash, Color(0xFF8A8A92), R.string.history_uninstalled)
        HistoryAction.RESTORE -> Triple(Icons.Restore, Color(0xFF3DBE5B), R.string.history_restored)
        HistoryAction.CLEAR_CACHE -> Triple(Icons.Broom, Color(0xFF14B8A6), R.string.history_cleaned)
    }
    val time = DateUtils.formatDateTime(LocalContext.current, entry.time, DateUtils.FORMAT_SHOW_TIME).orEmpty()
    val undoable = entry.action == HistoryAction.FREEZE || entry.action == HistoryAction.UNFREEZE
    ListRow(
        title = entry.label,
        titleLines = 1,
        subtitle = stringResource(R.string.history_line, stringResource(name), time),
        leading = { IconBadge(icon, color) },
        trailing = if (!undoable || !canUndo) null else {
            {
                PillButton(
                    stringResource(R.string.undo), onUndo, quiet = true, small = true
                )
            }
        }
    )
}
