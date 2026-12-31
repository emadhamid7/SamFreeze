package com.samfreeze.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.model.AppFilter
import com.samfreeze.app.model.AppInfo
import com.samfreeze.app.model.FreezeLevel
import com.samfreeze.app.model.SortOrder
import com.samfreeze.app.ui.MainViewModel
import com.samfreeze.app.ui.RootState
import com.samfreeze.app.ui.UiState
import com.samfreeze.app.ui.formatBytes
import com.samfreeze.app.ui.oneui.BarItem
import com.samfreeze.app.ui.oneui.Card
import com.samfreeze.app.ui.oneui.ChipAccent
import com.samfreeze.app.ui.oneui.Chips
import com.samfreeze.app.ui.oneui.ChoiceDialog
import com.samfreeze.app.ui.oneui.ConfirmDialog
import com.samfreeze.app.ui.oneui.Dialog
import com.samfreeze.app.ui.oneui.DialogButton
import com.samfreeze.app.ui.oneui.EmptyState
import com.samfreeze.app.ui.oneui.FloatingBar
import com.samfreeze.app.ui.oneui.FloatingBarSpace
import com.samfreeze.app.ui.oneui.FloatingButton
import com.samfreeze.app.ui.oneui.GoToTop
import com.samfreeze.app.ui.oneui.Hint
import com.samfreeze.app.ui.oneui.IconBadge
import com.samfreeze.app.ui.oneui.Icons
import com.samfreeze.app.ui.oneui.ListRow
import com.samfreeze.app.ui.oneui.MenuItem
import com.samfreeze.app.ui.oneui.MoreButton
import com.samfreeze.app.ui.oneui.PillButton
import com.samfreeze.app.ui.oneui.PlaceholderRows
import com.samfreeze.app.ui.oneui.Screen
import com.samfreeze.app.ui.oneui.SearchToolbar
import com.samfreeze.app.ui.oneui.SelectionToolbar
import com.samfreeze.app.ui.oneui.Spinner
import com.samfreeze.app.ui.oneui.Text
import com.samfreeze.app.ui.oneui.ToolbarButton
import com.samfreeze.app.ui.oneui.cardItems
import com.samfreeze.app.ui.oneui.rememberSwipeState
import com.samfreeze.app.ui.oneui.toFirstRow
import com.samfreeze.app.ui.theme.OneUi
import kotlinx.coroutines.launch

/** Ice blue, so the frozen apps are easy to find among the other tabs. */
private val FrozenAccent = ChipAccent(Color(0xFF149BE0), Icons.Snowflake)

/**
 * Shown instead of a page's content while there is none yet. Returns true when it did so.
 * [rows] is for pages that are a list of apps, which show the outline of one.
 */
fun LazyListScope.notReady(state: UiState, onRetry: () -> Unit, rows: Boolean = true): Boolean {
    if (state.root == RootState.UNAVAILABLE) {
        item(key = "no_root") {
            EmptyState(
                Icons.Lock, stringResource(R.string.root_needed_title), stringResource(R.string.root_needed_body)
            ) { PillButton(stringResource(R.string.try_again), onRetry) }
        }
        return true
    }
    if (state.root == RootState.CHECKING || state.loading) {
        item(key = "loading") {
            if (rows) PlaceholderRows()
            else Box(Modifier.fillMaxWidth().padding(top = 90.dp), Alignment.Center) { Spinner() }
        }
        return true
    }
    return false
}

@Composable
fun AppsTab(
    state: UiState, vm: MainViewModel, open: (String) -> Unit, onSelectionChange: (Boolean) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var filter by rememberSaveable { mutableStateOf(AppFilter.USER) }
    val swipe = rememberSwipeState(listOf(AppFilter.USER, AppFilter.SYSTEM, AppFilter.ALL, AppFilter.FROZEN), filter) { filter = it }
    val refreeze = rememberFreezeManyRequest(state, vm)
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var confirmFreeze by remember { mutableStateOf<AppInfo?>(null) }
    var confirmSelection by remember { mutableStateOf(false) }
    var choosingSort by remember { mutableStateOf(false) }
    var moreActions by remember { mutableStateOf(false) }

    val settings = state.settings
    val sort = settings.sortOrder
    val searching = query != null

    fun stopSelecting() {
        selecting = false
        selected = emptyList()
    }

    LaunchedEffect(selecting) { onSelectionChange(selecting) }
    BackHandler(enabled = searching) { query = null }
    BackHandler(enabled = selecting) { stopSelecting() }

    // Sizes and last-used times cost a while to read, so only when sorted by them.
    LaunchedEffect(sort, state.root, state.apps.isEmpty()) {
        if (state.apps.isEmpty()) return@LaunchedEffect
        if (sort == SortOrder.SIZE && state.storage.size < state.apps.size / 2) vm.loadUsage(sizes = true)
        if (sort == SortOrder.LAST_USED && state.lastUsed == null) vm.loadUsage(sizes = false)
    }

    // A search looks through every app, whatever the chip says.
    val visible = remember(state.apps, filter, query, sort, state.storage, state.lastUsed) {
        val filtered = when {
            searching && !query.isNullOrBlank() -> state.apps.matching(query.orEmpty())
            filter == AppFilter.USER -> state.apps.filter { !it.isSystemApp }
            filter == AppFilter.SYSTEM -> state.apps.filter { it.isSystemApp }
            filter == AppFilter.FROZEN -> state.apps.filter { it.isFrozen }
            else -> state.apps
        }.byName()
        when (sort) {
            SortOrder.NAME -> filtered
            SortOrder.SIZE -> filtered.sortedByDescending { state.storage[it.packageName]?.total ?: 0L }
            SortOrder.LAST_USED -> filtered.sortedByDescending { state.lastUsed?.get(it.packageName) ?: 0L }
            SortOrder.INSTALLED -> filtered.sortedByDescending { it.installedAt }
        }
    }
    // Another tab starts at its first row. Only on a real switch, so coming back
    // from an app's page leaves the list where it was.
    var shown by remember { mutableStateOf(filter) }
    LaunchedEffect(filter) {
        if (shown != filter) {
            shown = filter
            listState.toFirstRow(density)
        }
    }
    // Results start at the top, wherever the list was before.
    LaunchedEffect(query) { if (searching) listState.scrollToItem(0) }

    fun requestFreeze(app: AppInfo, freeze: Boolean) {
        if (freeze && (settings.confirmBeforeFreeze || vm.isRisky(app))) confirmFreeze = app
        else vm.setFrozen(app, freeze)
    }

    val title = when {
        !selecting -> stringResource(R.string.app_name)
        selected.isEmpty() -> stringResource(R.string.select_apps)
        else -> stringResource(R.string.n_selected, selected.size)
    }

    Box(Modifier.fillMaxSize()) {
        Screen(
            title = title,
            subtitle = if (selecting || state.loading) null else stringResource(
                R.string.apps_subtitle,
                pluralStringResource(R.plurals.n_apps, state.apps.size, state.apps.size),
                state.frozenCount
            ),
            listState = listState,
            expandable = !searching,
            swipe = if (searching || state.loading) null else swipe,
            bottomSpace = FloatingBarSpace + 66.dp,
            onRefresh = if (state.root == RootState.AVAILABLE && !state.loading && !selecting && !searching) {
                { vm.refresh().join() }
            } else null,
            toolbar = when {
                selecting -> {
                    { titleAlpha ->
                        val all = visible.map { it.packageName }
                        val allSelected = all.isNotEmpty() && selected.containsAll(all)
                        SelectionToolbar(
                            title = title,
                            titleAlpha = titleAlpha,
                            allSelected = allSelected,
                            onSelectAll = { selected = if (allSelected) emptyList() else (selected + all).distinct() },
                            onClose = ::stopSelecting
                        )
                    }
                }
                searching -> {
                    { SearchToolbar(query.orEmpty(), { query = it }, onClose = { query = null }) }
                }
                else -> null
            },
            pinned = if (searching || state.root == RootState.UNAVAILABLE) null else {
                {
                    Chips(
                        listOf(
                            AppFilter.USER to stringResource(R.string.filter_user),
                            AppFilter.SYSTEM to stringResource(R.string.filter_system),
                            AppFilter.ALL to stringResource(R.string.all),
                            AppFilter.FROZEN to stringResource(R.string.filter_frozen)
                        ),
                        selected = swipe.target,
                        onSelect = swipe::go,
                        accent = { if (it == AppFilter.FROZEN) FrozenAccent else null }
                    )
                }
            },
            actions = {
                ToolbarButton(Icons.Search, stringResource(R.string.search), { query = "" })
                MoreButton(
                    listOf(
                        MenuItem(stringResource(R.string.select), enabled = visible.isNotEmpty()) { selecting = true },
                        MenuItem(stringResource(R.string.sort_by)) { choosingSort = true },
                        MenuItem(stringResource(R.string.refresh), enabled = state.root == RootState.AVAILABLE) { vm.refresh() },
                        MenuItem(stringResource(R.string.settings)) { open(Routes.SETTINGS) }
                    )
                )
            }
        ) {
            if (notReady(state, vm::checkRoot)) return@Screen

            val cameBack = state.cameBack
            if (cameBack.isNotEmpty() && !searching && !selecting) item(key = "came_back") {
                CameBackCard(
                    cameBack,
                    onLeave = { vm.leaveActive(cameBack.map { it.packageName }.toSet()) },
                    onFreeze = { refreeze(cameBack.map { it.packageName }, null) }
                )
            }
            if (visible.isEmpty()) {
                item(key = "empty") {
                    when {
                        !query.isNullOrBlank() -> EmptyState(Icons.Search, stringResource(R.string.no_results))
                        filter == AppFilter.FROZEN -> EmptyState(
                            Icons.Snowflake, stringResource(R.string.no_frozen_apps), stringResource(R.string.no_frozen_apps_body), swipe.content
                        )
                        else -> EmptyState(Icons.Apps, stringResource(R.string.no_apps), modifier = swipe.content)
                    }
                }
                return@Screen
            }
            cardItems(
                visible, key = { it.packageName }, dividerInset = AppDividerInset,
                modifier = swipe.content, slide = swipe.settled
            ) { app ->
                val frozen = state.showsFrozen(app)
                AppRow(
                    app = app,
                    frozen = frozen,
                    subtitle = when {
                        sort == SortOrder.SIZE && app.packageName in state.storage ->
                            formatBytes(state.storage.getValue(app.packageName).total)
                        sort == SortOrder.LAST_USED && state.lastUsed != null ->
                            state.lastUsed[app.packageName]?.let { relativeTime(it) } ?: stringResource(R.string.not_used_lately)
                        sort == SortOrder.INSTALLED && app.installedAt > 0 -> relativeTime(app.installedAt)
                        settings.showPackageNames -> app.packageName
                        frozen -> stringResource(R.string.frozen)
                        else -> null
                    },
                    subtitleColor = if (frozen) OneUi.colors.primary else OneUi.colors.textSecondary,
                    showRisk = settings.showRiskDots,
                    checked = if (selecting) app.packageName in selected else null,
                    onClick = {
                        if (!selecting) open(Routes.details(app.packageName))
                        else selected = if (app.packageName in selected) selected - app.packageName else selected + app.packageName
                    },
                    onLongClick = {
                        if (!selecting) selecting = true
                        if (app.packageName !in selected) selected = selected + app.packageName
                    },
                    trailing = if (selecting) null else {
                        { RowSwitch(frozen, { requestFreeze(app, it) }) }
                    }
                )
            }
            item(key = "hint") { Hint(stringResource(R.string.switch_hint)) }
        }

        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 68.dp)) { GoToTop(listState) }

        // Always there on the main screen: the quickest way to what is safe to freeze.
        if (!selecting && !searching && state.root == RootState.AVAILABLE && !state.loading) {
            val toFreeze = remember(state.apps) {
                state.apps.count { !it.isFrozen && it.uadInfo?.freezeLevel == FreezeLevel.RECOMMENDED }
            }
            FloatingButton(
                Icons.Broom, stringResource(R.string.debloat), count = toFreeze,
                onClick = { open(Routes.DEBLOAT) },
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 18.dp, bottom = 82.dp)
            )
        }

        if (selecting) {
            FloatingBar(
                listOf(
                    BarItem(Icons.Snowflake, stringResource(R.string.freeze), enabled = selected.isNotEmpty()) { confirmSelection = true },
                    BarItem(Icons.Sun, stringResource(R.string.unfreeze), enabled = selected.isNotEmpty()) {
                        vm.setFrozen(selected, freeze = false)
                        stopSelecting()
                    },
                    BarItem(Icons.Stop, stringResource(R.string.force_stop), enabled = selected.isNotEmpty()) {
                        vm.forceStop(selected)
                        stopSelecting()
                    },
                    BarItem(Icons.More, stringResource(R.string.more), enabled = selected.isNotEmpty()) { moreActions = true }
                ),
                Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    confirmFreeze?.let { app ->
        FreezeDialog(app, vm.isRisky(app), onDismiss = { confirmFreeze = null }) { vm.setFrozen(app, true) }
    }
    if (confirmSelection) {
        val risky = state.apps.count { it.packageName in selected && !it.isFrozen && vm.isRisky(it) }
        ConfirmDialog(
            title = pluralStringResource(R.plurals.freeze_n_title, selected.size, selected.size),
            message = freezeManyMessage(risky),
            confirm = stringResource(R.string.freeze),
            danger = risky > 0,
            onDismiss = { confirmSelection = false }
        ) {
            vm.setFrozen(selected, freeze = true)
            stopSelecting()
        }
    }
    if (choosingSort) {
        ChoiceDialog(
            stringResource(R.string.sort_by),
            listOf(
                SortOrder.NAME to stringResource(R.string.sort_name),
                SortOrder.SIZE to stringResource(R.string.sort_size),
                SortOrder.LAST_USED to stringResource(R.string.sort_last_used),
                SortOrder.INSTALLED to stringResource(R.string.sort_installed)
            ),
            selected = sort, onDismiss = { choosingSort = false }
        ) { order ->
            vm.edit { setSortOrder(order) }
            scope.launch { listState.scrollToItem(0) }
        }
    }
    if (moreActions) {
        val chosen = selected.toSet()
        Dialog(
            onDismiss = { moreActions = false },
            title = stringResource(R.string.n_selected, selected.size),
            buttons = listOf(DialogButton(stringResource(R.string.cancel)) { moreActions = false })
        ) {
            ListRow(stringResource(R.string.add_to_quick_stop), onClick = {
                moreActions = false
                vm.addToQuickStop(chosen)
                stopSelecting()
            })
            ListRow(stringResource(R.string.create_mode), onClick = {
                moreActions = false
                stopSelecting()
                open(Routes.newMode(chosen))
            })
        }
    }
}

/** Something else switched these on again. Shown above the list until it is dealt with either way. */
@Composable
private fun CameBackCard(apps: List<AppInfo>, onLeave: () -> Unit, onFreeze: () -> Unit) = Card(Modifier.padding(bottom = 10.dp)) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Restore, Color(0xFFFF8126))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(pluralStringResource(R.plurals.came_back_title, apps.size, apps.size), weight = FontWeight.SemiBold)
                Text(
                    if (apps.size == 1) apps[0].label else stringResource(R.string.name_and_n_more, apps[0].label, apps.size - 1),
                    Modifier.padding(top = 1.dp), size = 14.sp, color = OneUi.colors.textSecondary, maxLines = 1
                )
            }
        }
        Text(
            stringResource(R.string.came_back_body), Modifier.padding(top = 12.dp, bottom = 14.dp),
            size = 14.sp, color = OneUi.colors.textSecondary
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(stringResource(R.string.leave_active), onLeave, Modifier.weight(1f), quiet = true, small = true)
            PillButton(stringResource(R.string.freeze_again), onFreeze, Modifier.weight(1f), small = true)
        }
    }
}
