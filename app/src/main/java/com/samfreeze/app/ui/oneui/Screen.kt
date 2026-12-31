package com.samfreeze.app.ui.oneui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.ui.theme.OneUi
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val ToolbarHeight = 60.dp
private val ExpandedHeight = 136.dp
private val HeaderActionHeight = 48.dp

private val BarCorner = 22.dp

/** Room to leave at the end of a list so the floating bar never covers the last row. */
val FloatingBarSpace = 86.dp

/**
 * The page every One UI app is built on: a large centred title that scrolls
 * away into a compact toolbar, with content in cards below it.
 *
 * [toolbar] replaces the whole toolbar while it is set (search, selection). It
 * is handed the opacity its own title should have while the large one is showing.
 *
 * [pinned] is a row of tabs that starts under the large title and slides into
 * the toolbar next to the buttons as the page scrolls, so it is always within
 * reach. It takes the place of the small title. Pages with a back button have no
 * room for that, so there it stops right below the toolbar.
 */
@Composable
fun Screen(
    title: String,
    subtitle: String? = null,
    /** A small button under the large title. */
    headerAction: (@Composable () -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    expandable: Boolean = true,
    /** For pages that show their own large heading: the toolbar title waits until that has scrolled away. */
    titleOnScroll: Boolean = false,
    bottomSpace: Dp = 28.dp,
    toolbar: (@Composable (titleAlpha: () -> Float) -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    pinned: (@Composable () -> Unit)? = null,
    /** Runs when the list is pulled down from the top, and returns once it is done. */
    onRefresh: (suspend () -> Unit)? = null,
    /** Lets the page move sideways between groups. */
    swipe: SwipeState<*>? = null,
    content: LazyListScope.() -> Unit
) {
    val colors = OneUi.colors
    val pull = rememberPullState(onRefresh)
    // Only for requests made while this page is showing.
    val request = LocalTopRequest.current
    val seen = remember { intArrayOf(request) }
    LaunchedEffect(request) {
        if (seen[0] != request) {
            seen[0] = request
            listState.glideToTop()
        }
    }
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val expanded = if (headerAction != null) ExpandedHeight + HeaderActionHeight else ExpandedHeight
    val headerHeight by animateDpAsState(if (expandable) expanded else 0.dp, tween(240), label = "header")
    val density = LocalDensity.current
    val headerPx = with(density) { expanded.toPx() }
    val toolbarPx = with(density) { ToolbarHeight.toPx() }
    val statusBarPx = with(density) { statusBar.toPx() }
    var actionsPx by remember { mutableStateOf(0) }
    val docks = pinned != null && toolbar == null && onBack == null
    val restPx = if (docks) headerPx + toolbarPx else headerPx

    // 0 = large title showing, 1 = only the toolbar left.
    val collapsed by remember(listState, expandable, titleOnScroll, headerPx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 1 || (!titleOnScroll && (!expandable || listState.firstVisibleItemIndex > 0))) 1f
            else if (titleOnScroll) (if (listState.firstVisibleItemIndex == 0) 0f else (listState.firstVisibleItemScrollOffset / headerPx).coerceIn(0f, 1f))
            else (listState.firstVisibleItemScrollOffset / headerPx).coerceIn(0f, 1f)
        }
    }

    // Never rest half way: settle on the large title or on the toolbar.
    LaunchedEffect(listState, expandable, restPx) {
        if (!expandable) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            val offset = listState.firstVisibleItemScrollOffset
            if (!scrolling && listState.firstVisibleItemIndex == 0 && offset > 0 && offset < restPx - 1f) {
                listState.animateScrollToItem(0, if (offset < restPx / 2) 0 else restPx.roundToInt())
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
        // On tablets and in landscape the column stays readable instead of stretching.
        val side = maxOf(10.dp, (maxWidth - 640.dp) / 2)
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = side, end = side,
                top = statusBar + ToolbarHeight,
                bottom = navigationBar + bottomSpace
            ),
            modifier = Modifier.fillMaxSize().backdropSource(listState).let { swipe?.gestures(it) ?: it }.nestedScroll(pull)
        ) {
            item(key = "one_ui_header") {
                val tabs = if (pinned != null) ToolbarHeight else 0.dp
                Column(
                    Modifier.fillMaxWidth().padding(bottom = tabs).height(headerHeight).graphicsLayer {
                        alpha = (1f - collapsed * 1.7f).coerceIn(0f, 1f)
                        translationY = collapsed * headerPx * 0.35f
                    }.padding(start = 24.dp, end = 24.dp, bottom = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(title, size = 32.sp, align = TextAlign.Center, maxLines = 2)
                    if (subtitle != null) {
                        Text(
                            subtitle, Modifier.padding(top = 4.dp),
                            size = 15.sp, color = colors.textSecondary, align = TextAlign.Center, maxLines = 2
                        )
                    }
                    if (headerAction != null) {
                        Spacer(Modifier.height(14.dp))
                        headerAction()
                    }
                }
            }
            content()
        }

        PullIndicator(pull, statusBar + ToolbarHeight, Modifier.align(Alignment.TopCenter))

        // Content fades out behind the toolbar rather than being cut off.
        Box(
            Modifier.fillMaxWidth().height(statusBar + ToolbarHeight + 12.dp)
                .background(
                    Brush.verticalGradient(
                        0f to colors.background,
                        // Solid where tabs sit right below, or rows would show between the two.
                        0.62f to colors.background.copy(alpha = if (pinned != null && !docks) 1f else 0.94f),
                        (if (pinned != null && !docks) 0.99f else 0.63f) to
                            colors.background.copy(alpha = if (pinned != null && !docks) 1f else 0.88f),
                        1f to colors.background.copy(alpha = 0f)
                    )
                )
        )
        if (pinned != null) {
            val top = {
                val scrolled = if (listState.firstVisibleItemIndex > 0) Float.MAX_VALUE else listState.firstVisibleItemScrollOffset.toFloat()
                val rest = if (docks) statusBarPx else statusBarPx + toolbarPx
                (statusBarPx + toolbarPx + headerPx - scrolled).coerceAtLeast(rest)
            }
            if (!docks) {
                // Rows pass behind the tabs, so they need a backdrop of their own.
                Box(
                    Modifier.offset { IntOffset(0, top().roundToInt()) }.fillMaxWidth()
                        .height(ToolbarHeight + 10.dp)
                        .background(Brush.verticalGradient(0f to colors.background, 0.85f to colors.background.copy(alpha = 0.95f), 1f to colors.background.copy(alpha = 0f)))
                )
            }
            Column(Modifier.offset { IntOffset(0, top().roundToInt()) }.padding(horizontal = side)) {
                Box(
                    Modifier.fillMaxWidth().height(ToolbarHeight).layout { measurable, constraints ->
                        // Gives way to the buttons over the last stretch, as it slides in beside them.
                        val docked = if (!docks) 0f else (1f - (top() - statusBarPx) / toolbarPx).coerceIn(0f, 1f)
                        val width = (constraints.maxWidth - docked * actionsPx).roundToInt().coerceAtLeast(0)
                        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                        layout(constraints.maxWidth, placeable.height) { placeable.place(0, 0) }
                    },
                    Alignment.CenterStart
                ) { pinned() }
            }
        }

        val titleAlpha = { ((collapsed - 0.6f) / 0.4f).coerceIn(0f, 1f) }
        Box(Modifier.statusBarsPadding().padding(horizontal = side).fillMaxWidth().height(ToolbarHeight), Alignment.Center) {
            if (toolbar != null) toolbar(titleAlpha)
            else Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    ToolbarGroup { ToolbarButton(Icons.Back, stringResource(R.string.back), onBack) }
                }
                if (docks) Spacer(Modifier.weight(1f))
                else Text(
                    title,
                    Modifier.weight(1f).padding(horizontal = 14.dp)
                        .graphicsLayer { alpha = titleAlpha() },
                    size = 20.sp, weight = FontWeight.SemiBold, maxLines = 1
                )
                if (actions != null) Box(Modifier.onSizeChanged { actionsPx = it.width }) { ToolbarGroup(actions) }
            }
        }
    }
}

/** After switching tabs: back to the first row, with the tabs staying where they are. */
suspend fun LazyListState.toFirstRow(density: Density, docked: Boolean = true, headerAction: Boolean = false) {
    val extra = (if (docked) ToolbarHeight else 0.dp) + (if (headerAction) HeaderActionHeight else 0.dp)
    val rest = with(density) { (ExpandedHeight + extra).roundToPx() }
    if (firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > rest) scrollToItem(0, rest)
}

/** Counts how often the page was asked to go back to its top. */
val LocalTopRequest = compositionLocalOf { 0 }

suspend fun LazyListState.glideToTop() {
    // Jump close first: animating over hundreds of rows takes seconds.
    if (firstVisibleItemIndex > 30) scrollToItem(20)
    animateScrollToItem(0)
}

/** The capsule that toolbar buttons sit in. */
@Composable
fun ToolbarGroup(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.floating(CircleShape, 5.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
fun ToolbarButton(icon: ImageVector, description: String, onClick: () -> Unit, tint: Color = OneUi.colors.text) {
    Box(Modifier.size(44.dp).clip(CircleShape).pressable(role = Role.Button, onClick = onClick), Alignment.Center) {
        Icon(icon, description, tint = tint, size = 22.dp)
    }
}

/** The three-dot button and its menu. */
@Composable
fun MoreButton(items: List<MenuItem>) {
    var open by remember { mutableStateOf(false) }
    ToolbarButton(Icons.More, stringResource(R.string.more_options), { open = true })
    if (open) PopupMenu(items) { open = false }
}

/** Surface that hovers above the content, which shines through it where the phone can blur. */
@Composable
fun Modifier.floating(shape: androidx.compose.ui.graphics.Shape, elevation: Dp = 12.dp): Modifier {
    val colors = OneUi.colors
    val shade = Color.Black.copy(alpha = if (colors.dark) 0.5f else 0.16f)
    return this
        .shadow(elevation, shape, clip = false, ambientColor = shade, spotColor = shade)
        .clip(shape)
        .frosted(colors.floating)
        .border(0.7.dp, if (colors.dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.04f), shape)
}

/** Search field that takes the place of the toolbar. */
@Composable
fun SearchToolbar(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    val colors = OneUi.colors
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(
        Modifier.fillMaxWidth().height(48.dp).floating(CircleShape, 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToolbarButton(Icons.Back, stringResource(R.string.back), onClose)
        Box(Modifier.weight(1f), Alignment.CenterStart) {
            if (query.isEmpty()) Text(stringResource(R.string.search), color = colors.textSecondary, maxLines = 1)
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = colors.text, fontSize = 17.sp, fontFamily = OneUi.font),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        }
        if (query.isNotEmpty()) ToolbarButton(Icons.Close, stringResource(R.string.clear), { onQueryChange("") })
        else Spacer(Modifier.width(16.dp))
    }
}

/** Toolbar for selection mode: an "All" tick box and the number selected. */
@Composable
fun SelectionToolbar(title: String, titleAlpha: () -> Float, allSelected: Boolean, onSelectAll: () -> Unit, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.clip(CircleShape).pressable(role = Role.Checkbox, onClick = onSelectAll).padding(horizontal = 14.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CheckCircle(allSelected)
            Text(stringResource(R.string.all), size = 11.sp)
        }
        Text(
            title,
            Modifier.weight(1f).padding(horizontal = 10.dp).graphicsLayer { alpha = titleAlpha() },
            size = 20.sp, weight = FontWeight.SemiBold, maxLines = 1
        )
        ToolbarGroup { ToolbarButton(Icons.Close, stringResource(R.string.cancel), onClose) }
    }
}

class BarItem(
    val icon: ImageVector,
    val label: String,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val danger: Boolean = false,
    val onClick: () -> Unit
)

/** Floating bar at the bottom: the app's tabs, or the actions for a selection. */
@Composable
fun FloatingBar(items: List<BarItem>, modifier: Modifier = Modifier, tabs: Boolean = false) {
    val colors = OneUi.colors
    val shape = RoundedCornerShape(BarCorner - 5.dp)
    BoxWithConstraints(
        modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .floating(RoundedCornerShape(BarCorner), 14.dp)
            .padding(5.dp)
    ) {
        if (tabs) {
            // One capsule that slides to the chosen tab.
            val width = maxWidth / items.size
            val index = items.indexOfFirst { it.selected }.coerceAtLeast(0)
            val place by animateDpAsState(width * index.toFloat(), spring(dampingRatio = 0.8f, stiffness = 420f), label = "tab")
            Box(
                Modifier.offset(x = place).size(width, 54.dp).clip(shape)
                    .background(colors.text.copy(alpha = if (colors.dark) 0.14f else 0.075f))
            )
        }
        Row(Modifier.fillMaxWidth()) {
            items.forEach { item ->
                val content = when {
                    item.danger -> colors.danger
                    tabs && !item.selected -> colors.textSecondary
                    else -> colors.text
                }.let { if (item.enabled) it else it.copy(alpha = 0.35f) }
                Column(
                    Modifier.weight(1f).clip(shape)
                        .pressable(enabled = item.enabled, role = if (tabs) Role.Tab else Role.Button, haptic = if (tabs) Haptic.TICK else Haptic.TAP, onClick = item.onClick)
                        .height(54.dp).padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(item.icon, null, tint = content, size = 22.dp)
                    Text(
                        item.label, Modifier.padding(top = 1.dp), size = 12.sp, color = content, maxLines = 1,
                        weight = if (item.selected) FontWeight.Bold else FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/** The one action a page wants noticed, floating over its lower corner. [count] shows as a badge. */
@Composable
fun FloatingButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, count: Int = 0) {
    val colors = OneUi.colors
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .shadow(14.dp, shape, ambientColor = colors.primary.copy(alpha = 0.5f), spotColor = colors.primary.copy(alpha = 0.6f))
            .clip(shape).background(colors.primary)
            .pressable(role = Role.Button, haptic = Haptic.TAP, onClick = onClick)
            .height(56.dp).padding(start = 18.dp, end = if (count > 0) 12.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, size = 24.dp)
        Text(label, Modifier.padding(start = 9.dp), size = 17.sp, weight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
        if (count > 0) Text(
            count.toString(),
            Modifier.padding(start = 10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.24f)).padding(horizontal = 10.dp, vertical = 3.dp),
            size = 14.sp, weight = FontWeight.Bold, color = Color.White, maxLines = 1
        )
    }
}

/** Round arrow that appears while a long list is scrolled down. */
@Composable
fun GoToTop(listState: LazyListState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val show by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 12 } }
    AnimatedVisibility(show, modifier, enter = fadeIn(tween(180)), exit = fadeOut(tween(180))) {
        Box(
            Modifier.padding(8.dp).size(44.dp).floating(CircleShape, 6.dp)
                .pressable(role = Role.Button) {
                    scope.launch { listState.glideToTop() }
                },
            Alignment.Center
        ) { Icon(Icons.Up, stringResource(R.string.go_to_top), size = 20.dp) }
    }
}
