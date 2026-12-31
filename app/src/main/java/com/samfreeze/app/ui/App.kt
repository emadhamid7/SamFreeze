package com.samfreeze.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.ui.oneui.BackdropHost
import com.samfreeze.app.ui.oneui.BarItem
import com.samfreeze.app.ui.oneui.Dialog
import com.samfreeze.app.ui.oneui.DialogButton
import com.samfreeze.app.ui.oneui.FloatingBar
import com.samfreeze.app.ui.oneui.Haptic
import com.samfreeze.app.ui.oneui.Icons
import com.samfreeze.app.ui.oneui.LocalHaptics
import com.samfreeze.app.ui.oneui.LocalTopRequest
import com.samfreeze.app.ui.oneui.OverlayHost
import com.samfreeze.app.ui.oneui.Text
import com.samfreeze.app.ui.screens.AboutScreen
import com.samfreeze.app.ui.screens.AppsTab
import com.samfreeze.app.ui.screens.CacheScreen
import com.samfreeze.app.ui.screens.CareTab
import com.samfreeze.app.ui.screens.DebloatScreen
import com.samfreeze.app.ui.screens.DetailsScreen
import com.samfreeze.app.ui.screens.FrozenScreen
import com.samfreeze.app.ui.screens.HistoryScreen
import com.samfreeze.app.ui.screens.ModeEditScreen
import com.samfreeze.app.ui.screens.ModesScreen
import com.samfreeze.app.ui.screens.QuickStopTab
import com.samfreeze.app.ui.screens.RemovedScreen
import com.samfreeze.app.ui.screens.Routes
import com.samfreeze.app.ui.screens.SettingsScreen
import com.samfreeze.app.ui.screens.UnusedScreen
import com.samfreeze.app.ui.theme.OneUi

const val TAB_APPS = 0
const val TAB_QUICK_STOP = 1
const val TAB_CARE = 2

/** A tab asked for from outside, such as a home screen shortcut. [count] tells repeats apart. */
data class TabRequest(val tab: Int, val count: Int)

/** The whole app: a stack of screens, with dialogs and menus drawn on top. */
@Composable
fun App(state: UiState, vm: MainViewModel, request: TabRequest? = null, startStack: List<String> = listOf(Routes.MAIN)) {
    var stack by rememberSaveable { mutableStateOf(startStack) }
    var tab by rememberSaveable { mutableStateOf(TAB_APPS) }
    var goingBack by remember { mutableStateOf(false) }
    val screens = rememberSaveableStateHolder()

    LaunchedEffect(request) {
        if (request == null) return@LaunchedEffect
        stack = listOf(Routes.MAIN)
        tab = request.tab
    }

    fun open(route: String) {
        // A double tap must not open the same screen twice.
        if (stack.last() == route) return
        goingBack = false
        stack = stack + route
    }

    fun back() {
        if (stack.size < 2) return
        goingBack = true
        screens.removeState(stack.last())
        stack = stack.dropLast(1)
    }

    // A long job is felt when it ends, and so is anything that went wrong.
    val haptics = LocalHaptics.current
    var working by remember { mutableStateOf(false) }
    LaunchedEffect(state.progress != null, state.failures) {
        if (state.failures != null) haptics.play(Haptic.FAILED)
        else if (working && state.progress == null) haptics.play(Haptic.DONE)
        working = state.progress != null
    }

    OverlayHost {
        BackHandler(enabled = stack.size > 1, onBack = ::back)
        AnimatedContent(
            targetState = stack.last(),
            transitionSpec = {
                val ease = tween<androidx.compose.ui.unit.IntOffset>(320, easing = FastOutSlowInEasing)
                if (goingBack) {
                    (slideInHorizontally(ease) { -it / 5 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(ease) { it / 3 } + fadeOut(tween(160)))
                } else {
                    (slideInHorizontally(ease) { it / 3 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(ease) { -it / 5 } + fadeOut(tween(160)))
                }
            },
            label = "screen",
            modifier = Modifier.fillMaxSize().background(OneUi.colors.background)
        ) { route ->
            BackdropHost { screens.SaveableStateProvider(route) {
                when {
                    route == Routes.MAIN -> MainTabs(state, vm, tab, { tab = it }, ::open)
                    route == Routes.SETTINGS -> SettingsScreen(state, vm, ::open, ::back)
                    route == Routes.ABOUT -> AboutScreen(vm, ::back)
                    route == Routes.DEBLOAT -> DebloatScreen(state, vm, ::open, ::back)
                    route == Routes.FROZEN -> FrozenScreen(state, vm, ::open, ::back)
                    route == Routes.UNUSED -> UnusedScreen(state, vm, ::open, ::back)
                    route == Routes.MODES -> ModesScreen(state, vm, ::open, ::back)
                    route == Routes.CACHE -> CacheScreen(state, vm, ::back)
                    route == Routes.REMOVED -> RemovedScreen(state, vm, ::back)
                    route == Routes.HISTORY -> HistoryScreen(state, vm, ::back)
                    route.startsWith(Routes.DETAILS) ->
                        DetailsScreen(route.removePrefix(Routes.DETAILS), state, vm, ::back)
                    route.startsWith(Routes.MODE) ->
                        ModeEditScreen(route.removePrefix(Routes.MODE), emptySet(), state, vm, ::back)
                    route.startsWith(Routes.NEW_MODE) -> ModeEditScreen(
                        null, route.removePrefix(Routes.NEW_MODE).split(',').filter { it.isNotEmpty() }.toSet(), state, vm, ::back
                    )
                }
            } }
        }

        state.progress?.let { ProgressDialog(it) }
        state.failures?.let { FailureDialog(it, vm::clearFailures) }
    }
}

@Composable
private fun MainTabs(state: UiState, vm: MainViewModel, tab: Int, onTab: (Int) -> Unit, open: (String) -> Unit) {
    var selecting by remember { mutableStateOf(false) }
    var topRequest by remember { mutableStateOf(0) }
    val tabs = rememberSaveableStateHolder()
    // Tapping the tab that is already open goes back to its top.
    fun choose(to: Int) {
        if (to == tab) topRequest++ else onTab(to)
    }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                // Tabs come in from the side they sit on.
                val side = if (targetState > initialState) 1 else -1
                val ease = tween<androidx.compose.ui.unit.IntOffset>(300, easing = FastOutSlowInEasing)
                (slideInHorizontally(ease) { side * it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(ease) { -side * it / 3 } + fadeOut(tween(140)))
            },
            label = "tab",
            modifier = Modifier.fillMaxSize()
        ) { shown ->
            BackdropHost {
                CompositionLocalProvider(LocalTopRequest provides topRequest) {
                    tabs.SaveableStateProvider(shown) {
                        when (shown) {
                            TAB_QUICK_STOP -> QuickStopTab(state, vm, open)
                            TAB_CARE -> CareTab(state, vm, open)
                            else -> AppsTab(state, vm, open, onSelectionChange = { selecting = it })
                        }
                    }
                }
            }
        }
        // The Apps tab puts its own action bar here while selecting.
        if (!(selecting && tab == TAB_APPS)) FloatingBar(
            listOf(
                BarItem(Icons.Apps, stringResource(R.string.tab_apps), selected = tab == TAB_APPS) { choose(TAB_APPS) },
                BarItem(Icons.Stop, stringResource(R.string.quick_stop), selected = tab == TAB_QUICK_STOP) { choose(TAB_QUICK_STOP) },
                BarItem(Icons.Care, stringResource(R.string.tab_care), selected = tab == TAB_CARE) { choose(TAB_CARE) }
            ),
            Modifier.align(Alignment.BottomCenter),
            tabs = true
        )
    }
}

@Composable
private fun ProgressDialog(progress: Progress) = Dialog(onDismiss = {}, title = stringResource(R.string.working)) {
    val share = progress.current / progress.total.coerceAtLeast(1).toFloat()
    Text(progress.label, Modifier.padding(horizontal = 26.dp), size = 16.sp, maxLines = 1)
    Box(
        Modifier.padding(start = 26.dp, end = 26.dp, top = 16.dp, bottom = 10.dp)
            .fillMaxWidth().height(5.dp).clip(CircleShape).background(OneUi.colors.primary.copy(alpha = 0.2f))
    ) {
        Box(Modifier.fillMaxWidth(share).fillMaxHeight().clip(CircleShape).background(OneUi.colors.primary))
    }
    Text(
        "${progress.current}/${progress.total}",
        Modifier.align(Alignment.End).padding(horizontal = 26.dp), size = 14.sp, color = OneUi.colors.textSecondary
    )
}

@Composable
private fun FailureDialog(failures: Failures, onDismiss: () -> Unit) = Dialog(
    onDismiss = onDismiss,
    title = stringResource(R.string.could_not_complete),
    message = if (failures.succeeded == 0) null
    else stringResource(R.string.some_failed, failures.succeeded, failures.failed.size),
    buttons = listOf(DialogButton(stringResource(R.string.ok), onClick = onDismiss))
) {
    failures.failed.forEach { (label, reason) ->
        Text(label, Modifier.padding(horizontal = 26.dp), size = 16.sp)
        Text(
            reason.ifEmpty { stringResource(R.string.unknown_error) },
            Modifier.padding(start = 26.dp, end = 26.dp, bottom = 12.dp), size = 14.sp, color = OneUi.colors.textSecondary
        )
    }
}
