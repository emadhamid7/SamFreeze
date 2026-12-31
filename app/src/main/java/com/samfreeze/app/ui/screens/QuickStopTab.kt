package com.samfreeze.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.model.AppFilter
import com.samfreeze.app.ui.MainViewModel
import com.samfreeze.app.ui.RootState
import com.samfreeze.app.ui.UiState
import com.samfreeze.app.ui.oneui.Card
import com.samfreeze.app.ui.oneui.Chips
import com.samfreeze.app.ui.oneui.ConfirmDialog
import com.samfreeze.app.ui.oneui.EmptyState
import com.samfreeze.app.ui.oneui.FloatingBarSpace
import com.samfreeze.app.ui.oneui.GoToTop
import com.samfreeze.app.ui.oneui.Hint
import com.samfreeze.app.ui.oneui.Icons
import com.samfreeze.app.ui.oneui.MenuItem
import com.samfreeze.app.ui.oneui.MoreButton
import com.samfreeze.app.ui.oneui.PillButton
import com.samfreeze.app.ui.oneui.Screen
import com.samfreeze.app.ui.oneui.SearchToolbar
import com.samfreeze.app.ui.oneui.Switch
import com.samfreeze.app.ui.oneui.Text
import com.samfreeze.app.ui.oneui.ToolbarButton
import com.samfreeze.app.ui.oneui.cardItems
import com.samfreeze.app.ui.oneui.rememberSwipeState
import com.samfreeze.app.ui.theme.OneUi

@Composable
fun QuickStopTab(state: UiState, vm: MainViewModel, open: (String) -> Unit) {
    val listState = rememberLazyListState()
    var filter by rememberSaveable { mutableStateOf(AppFilter.RUNNING) }
    val swipe = rememberSwipeState(listOf(AppFilter.RUNNING, AppFilter.SELECTED, AppFilter.USER, AppFilter.SYSTEM), filter) { filter = it }
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val searching = query != null
    val quickStopName = stringResource(R.string.quick_stop)

    BackHandler(enabled = searching) { query = null }
    LaunchedEffect(query) { if (searching) listState.scrollToItem(0) }

    // Frozen apps cannot run, so there is nothing to stop.
    val visible = remember(state.apps, state.quickStop, filter, query) {
        val stoppable = state.apps.filter { !it.isFrozen }
        when {
            !query.isNullOrBlank() -> stoppable.matching(query.orEmpty())
            filter == AppFilter.RUNNING -> stoppable.filter { it.isRunning }
            filter == AppFilter.SELECTED -> stoppable.filter { it.packageName in state.quickStop }
            filter == AppFilter.SYSTEM -> stoppable.filter { it.isSystemApp }
            else -> stoppable.filter { !it.isSystemApp }
        }.byName()
    }

    Box(Modifier.fillMaxSize()) {
        Screen(
            title = quickStopName,
            subtitle = if (state.loading) null else stringResource(R.string.n_running, state.runningCount),
            listState = listState,
            expandable = !searching,
            swipe = if (searching || state.loading) null else swipe,
            bottomSpace = FloatingBarSpace,
            onRefresh = if (state.root == RootState.AVAILABLE && !state.loading && !searching) {
                { vm.refresh().join() }
            } else null,
            toolbar = if (!searching) null else {
                { SearchToolbar(query.orEmpty(), { query = it }, onClose = { query = null }) }
            },
            actions = {
                ToolbarButton(Icons.Search, stringResource(R.string.search), { query = "" })
                MoreButton(
                    listOf(
                        MenuItem(stringResource(R.string.refresh)) { vm.refresh() },
                        MenuItem(stringResource(R.string.clear_list), enabled = state.quickStop.isNotEmpty()) { confirmClear = true },
                        MenuItem(stringResource(R.string.settings)) { open(Routes.SETTINGS) }
                    )
                )
            }
        ) {
            if (notReady(state, vm::checkRoot)) return@Screen

            if (!searching) item(key = "stop") {
                val inList = state.apps.filter { it.packageName in state.quickStop && !it.isFrozen }
                val running = inList.count { it.isRunning }
                Card {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (state.quickStop.isEmpty()) stringResource(R.string.quick_stop_empty)
                            else pluralStringResource(R.plurals.n_in_list, inList.size, inList.size),
                            size = 19.sp, weight = FontWeight.SemiBold
                        )
                        Text(
                            if (state.quickStop.isEmpty()) stringResource(R.string.quick_stop_empty_body)
                            else stringResource(R.string.n_running, running),
                            Modifier.padding(top = 3.dp), size = 14.sp, color = OneUi.colors.textSecondary,
                            align = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        PillButton(
                            stringResource(R.string.stop_now),
                            onClick = { vm.forceStop(state.quickStop, quickStopName) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = inList.isNotEmpty()
                        )
                    }
                }
            }
            if (query.isNullOrBlank()) item(key = "chips") {
                Chips(
                    listOf(
                        AppFilter.RUNNING to stringResource(R.string.filter_running),
                        AppFilter.SELECTED to stringResource(R.string.filter_in_list),
                        AppFilter.USER to stringResource(R.string.filter_user),
                        AppFilter.SYSTEM to stringResource(R.string.filter_system)
                    ),
                    selected = swipe.target, onSelect = swipe::go
                )
            }
            if (visible.isEmpty()) {
                item(key = "empty") { EmptyState(Icons.Stop, stringResource(if (searching) R.string.no_results else R.string.no_apps), modifier = swipe.content) }
                return@Screen
            }
            cardItems(
                visible, key = { it.packageName }, dividerInset = AppDividerInset,
                modifier = swipe.content, slide = swipe.settled
            ) { app ->
                AppRow(
                    app = app,
                    subtitle = if (app.isRunning) stringResource(R.string.running) else stringResource(R.string.not_running),
                    subtitleColor = if (app.isRunning) OneUi.colors.primary else OneUi.colors.textSecondary,
                    showRisk = state.settings.showRiskDots,
                    onClick = { open(Routes.details(app.packageName)) },
                    trailing = { Switch(app.packageName in state.quickStop, { vm.toggleQuickStop(app.packageName) }) }
                )
            }
            item(key = "hint") { Hint(stringResource(R.string.quick_stop_hint)) }
        }
        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 68.dp)) { GoToTop(listState) }
    }

    if (confirmClear) ConfirmDialog(
        title = stringResource(R.string.clear_list_title),
        message = stringResource(R.string.clear_list_body),
        confirm = stringResource(R.string.clear),
        onDismiss = { confirmClear = false }
    ) { vm.clearQuickStop() }
}
