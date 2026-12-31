package com.samfreeze.app.ui.oneui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.ui.theme.OneUi
import kotlinx.coroutines.launch

private val ToolbarHeight = 60.dp
private val ExpandedHeight = 148.dp

/** Room to leave at the end of a list so the floating bar never covers the last row. */
val FloatingBarSpace = 96.dp

/**
 * The page every One UI app is built on: a large centred title that scrolls
 * away into a compact toolbar, with content in cards below it.
 *
 * [toolbar] replaces the whole toolbar while it is set (search, selection). It
 * is handed the opacity its own title should have while the large one is showing.
 */
@Composable
fun Screen(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    expandable: Boolean = true,
    bottomSpace: Dp = 28.dp,
    toolbar: (@Composable (titleAlpha: () -> Float) -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    val colors = OneUi.colors
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val headerHeight by animateDpAsState(if (expandable) ExpandedHeight else 0.dp, tween(240), label = "header")
    val headerPx = with(LocalDensity.current) { ExpandedHeight.toPx() }

    // 0 = large title showing, 1 = only the toolbar left.
    val collapsed by remember(listState, expandable) {
        derivedStateOf {
            if (!expandable || listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / headerPx).coerceIn(0f, 1f)
        }
    }

    // Never rest half way: settle on the large title or on the toolbar.
    LaunchedEffect(listState, expandable) {
        if (!expandable) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (!scrolling && collapsed > 0f && collapsed < 1f) {
                listState.animateScrollToItem(0, if (collapsed < 0.5f) 0 else headerPx.toInt())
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
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "one_ui_header") {
                Column(
                    Modifier.fillMaxWidth().height(headerHeight).graphicsLayer {
                        alpha = (1f - collapsed * 1.7f).coerceIn(0f, 1f)
                        translationY = collapsed * headerPx * 0.35f
                    }.padding(start = 24.dp, end = 24.dp, bottom = 34.dp),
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
                }
            }
            content()
        }

        // Content fades out behind the toolbar rather than being cut off.
        Box(
            Modifier.fillMaxWidth().height(statusBar + ToolbarHeight + 12.dp)
                .background(
                    Brush.verticalGradient(
                        0f to colors.background,
                        0.62f to colors.background.copy(alpha = 0.94f),
                        1f to colors.background.copy(alpha = 0f)
                    )
                )
        )
        val titleAlpha = { ((collapsed - 0.6f) / 0.4f).coerceIn(0f, 1f) }
        Box(Modifier.statusBarsPadding().padding(horizontal = side).fillMaxWidth().height(ToolbarHeight), Alignment.Center) {
            if (toolbar != null) toolbar(titleAlpha)
            else Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    ToolbarGroup { ToolbarButton(Icons.Back, stringResource(R.string.back), onBack) }
                }
                Text(
                    title,
                    Modifier.weight(1f).padding(horizontal = 14.dp)
                        .graphicsLayer { alpha = titleAlpha() },
                    size = 20.sp, weight = FontWeight.SemiBold, maxLines = 1
                )
                if (actions != null) ToolbarGroup(actions)
            }
        }
    }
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

/** Surface that hovers above the content. */
@Composable
fun Modifier.floating(shape: androidx.compose.ui.graphics.Shape, elevation: Dp = 12.dp): Modifier {
    val colors = OneUi.colors
    val shade = Color.Black.copy(alpha = if (colors.dark) 0.5f else 0.16f)
    return this
        .shadow(elevation, shape, clip = false, ambientColor = shade, spotColor = shade)
        .clip(shape)
        .background(colors.floating)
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
    Row(
        modifier.navigationBarsPadding().padding(horizontal = 22.dp, vertical = 12.dp)
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .floating(CircleShape, 14.dp)
            .padding(5.dp)
    ) {
        items.forEach { item ->
            val capsule by animateColorAsState(
                if (item.selected) colors.text.copy(alpha = if (colors.dark) 0.14f else 0.075f) else Color.Transparent,
                tween(200), label = "tab"
            )
            val content = when {
                item.danger -> colors.danger
                tabs && !item.selected -> colors.textSecondary
                else -> colors.text
            }.let { if (item.enabled) it else it.copy(alpha = 0.35f) }
            Column(
                Modifier.weight(1f).clip(CircleShape).background(capsule)
                    .pressable(enabled = item.enabled, role = if (tabs) Role.Tab else Role.Button, onClick = item.onClick)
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

/** Round arrow that appears while a long list is scrolled down. */
@Composable
fun GoToTop(listState: LazyListState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val show by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 12 } }
    AnimatedVisibility(show, modifier, enter = fadeIn(tween(180)), exit = fadeOut(tween(180))) {
        Box(
            Modifier.padding(8.dp).size(44.dp).floating(CircleShape, 6.dp)
                .pressable(role = Role.Button) {
                    scope.launch {
                        // Jump close first: animating over hundreds of rows takes seconds.
                        if (listState.firstVisibleItemIndex > 30) listState.scrollToItem(20)
                        listState.animateScrollToItem(0)
                    }
                },
            Alignment.Center
        ) { Icon(Icons.Up, stringResource(R.string.go_to_top), size = 20.dp) }
    }
}
