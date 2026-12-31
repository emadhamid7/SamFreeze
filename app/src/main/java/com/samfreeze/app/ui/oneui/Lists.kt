package com.samfreeze.app.ui.oneui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.ui.theme.OneUi

val CardCorner = 26.dp
val RowPadding = 22.dp

private fun partShape(index: Int, count: Int): RoundedCornerShape {
    val top = if (index == 0) CardCorner else 0.dp
    val bottom = if (index == count - 1) CardCorner else 0.dp
    return RoundedCornerShape(top, top, bottom, bottom)
}

/**
 * Lazy rows that together look like one rounded card, so a list of 500 apps
 * is still one card without drawing all of it.
 */
fun <T> LazyListScope.cardItems(
    items: List<T>,
    key: (T) -> Any,
    dividerInset: Dp = RowPadding,
    modifier: Modifier = Modifier,
    /** Whether rows slide to their new place when the list changes. */
    slide: Boolean = true,
    row: @Composable (T) -> Unit
) {
    itemsIndexed(items, key = { _, item -> key(item) }, contentType = { _, _ -> "card" }) { index, item ->
        Column(
            Modifier.animateItem(fadeInSpec = null, placementSpec = if (slide) spring(stiffness = 400f) else null, fadeOutSpec = null)
                .then(modifier)
                .fillMaxWidth().clip(partShape(index, items.size)).background(OneUi.colors.card)
                .padding(top = if (index == 0) 4.dp else 0.dp, bottom = if (index == items.size - 1) 4.dp else 0.dp)
        ) {
            row(item)
            if (index < items.size - 1) Divider(dividerInset)
        }
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, color: Color = OneUi.colors.card, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(CardCorner)).background(color),
        content = content
    )
}

@Composable
fun Divider(start: Dp = RowPadding, end: Dp = RowPadding) {
    Box(Modifier.fillMaxWidth().padding(start = start, end = end).height(0.8.dp).background(OneUi.colors.divider))
}

/** The outline of an app list, gently pulsing while the real one is being read. */
@Composable
fun PlaceholderRows(count: Int = 9) {
    val pulse by rememberInfiniteTransition(label = "loading").animateFloat(
        initialValue = 1f, targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "pulse"
    )
    val fill = OneUi.colors.field
    Card {
        Column(Modifier.graphicsLayer { alpha = pulse }.padding(vertical = 4.dp)) {
            repeat(count) { index ->
                Row(
                    Modifier.fillMaxWidth().height(66.dp).padding(start = RowPadding, end = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(fill))
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        // Uneven lengths, as real names are.
                        Box(Modifier.width((96 + index * 37 % 64).dp).height(13.dp).clip(CircleShape).background(fill))
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.width((130 + index * 53 % 60).dp).height(10.dp).clip(CircleShape).background(fill))
                    }
                    Box(Modifier.size(37.dp, 22.5.dp).clip(CircleShape).background(fill))
                }
            }
        }
    }
}

/** Small grey heading above a card. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().padding(start = RowPadding, end = RowPadding, top = 18.dp, bottom = 8.dp),
        size = 14.sp, weight = FontWeight.SemiBold, color = OneUi.colors.textSecondary
    )
}

/** Explanatory text under or between cards. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().padding(horizontal = RowPadding, vertical = 10.dp),
        size = 14.sp, color = OneUi.colors.textSecondary
    )
}

/** The standard One UI list row. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleColor: Color = OneUi.colors.textSecondary,
    subtitleLines: Int = 4,
    titleColor: Color = OneUi.colors.text,
    titleLines: Int = 2,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    haptic: Haptic? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val press = if (onClick == null) Modifier
    else Modifier.pressable(enabled = enabled, onLongClick = onLongClick, haptic = haptic, onClick = onClick)
    Row(
        modifier.fillMaxWidth().then(press).alpha(if (enabled) 1f else 0.4f)
            .defaultMinSize(minHeight = 62.dp)
            .padding(start = RowPadding, end = if (trailing == null) RowPadding else 14.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = titleColor, maxLines = titleLines)
            if (!subtitle.isNullOrEmpty()) {
                Text(subtitle, Modifier.padding(top = 1.dp), size = 14.sp, color = subtitleColor, maxLines = subtitleLines)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

/** Row whose whole width toggles its switch. */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null
) {
    ListRow(
        title = title, subtitle = subtitle, enabled = enabled, leading = leading,
        haptic = if (checked) Haptic.SWITCH_OFF else Haptic.SWITCH_ON,
        onClick = { onCheckedChange(!checked) },
        trailing = { Switch(checked, onCheckedChange, enabled = enabled) }
    )
}

/** Coloured round icon, as on the Device care and Settings home pages. */
@Composable
fun IconBadge(icon: ImageVector, color: Color, size: Dp = 38.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color), Alignment.Center) {
        Icon(icon, null, tint = Color.White, size = size * 0.56f)
    }
}

/** Gives one chip a colour and icon of its own, to set it apart from the rest. */
class ChipAccent(val color: Color, val icon: ImageVector)

/** Sideways-scrolling filter chips. */
@Composable
fun <T> Chips(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accent: (T) -> ChipAccent? = { null }
) {
    val colors = OneUi.colors
    val scroll = rememberScrollState()
    val edge = with(LocalDensity.current) { 24.dp.roundToPx() }
    val spans = remember { mutableStateMapOf<T, IntRange>() }
    // The chosen chip is always in view, also after the row became narrower.
    val span = spans[selected]
    LaunchedEffect(span, scroll.viewportSize) {
        if (span == null || scroll.viewportSize == 0) return@LaunchedEffect
        if (span.first - edge < scroll.value) scroll.animateScrollTo((span.first - edge).coerceAtLeast(0))
        else if (span.last + edge > scroll.value + scroll.viewportSize) scroll.animateScrollTo(span.last + edge - scroll.viewportSize)
    }
    Row(
        modifier.fillMaxWidth().fadingEnd(14.dp).horizontalScroll(scroll).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            val special = accent(value)
            val fill by animateColorAsState(
                when {
                    special != null -> if (on) special.color else special.color.copy(alpha = if (colors.dark) 0.24f else 0.15f)
                    else -> if (on) colors.text else colors.card
                }, tween(180), label = "chip"
            )
            val content = when {
                special != null -> if (on) Color.White else special.color
                else -> if (on) colors.background else colors.text
            }
            Row(
                Modifier
                    .onPlaced { val x = it.positionInParent().x.toInt(); spans[value] = x..x + it.size.width }
                    .clip(CircleShape).background(fill)
                    .pressable(role = Role.Tab) { onSelect(value) }
                    .height(36.dp).padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (special != null) {
                    Icon(special.icon, null, tint = content, size = 15.dp)
                    Spacer(Modifier.width(5.dp))
                }
                Text(label, size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1, color = content)
            }
        }
        Spacer(Modifier.width(8.dp))
    }
}

/** Lets a sideways-scrolling row fade out at its end instead of being cut off. */
private fun Modifier.fadingEnd(width: Dp): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        drawRect(
            Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - width.toPx(), endX = size.width),
            blendMode = BlendMode.DstIn
        )
    }

/** How a choice in [Segments] looks: its [dot], and the [fill] with [content] on it while it is chosen. */
class SegmentLook(val dot: Color, val fill: Color, val content: Color)

/** Equal-width choices in one container. A pill in the choice's own colour slides to the one that is selected. */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, look: (T) -> SegmentLook, modifier: Modifier = Modifier) {
    val colors = OneUi.colors
    val shape = RoundedCornerShape(21.dp)
    BoxWithConstraints(modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(colors.field).padding(4.dp)) {
        val width = maxWidth / options.size
        val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
        val place by animateDpAsState(width * index.toFloat(), spring(dampingRatio = 0.8f, stiffness = 420f), label = "place")
        val fill by animateColorAsState(look(selected).fill, tween(220), label = "fill")
        Box(
            Modifier.offset(x = place).size(width, 42.dp)
                .shadow(5.dp, shape, ambientColor = fill, spotColor = fill)
                .clip(shape).background(fill)
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEach { (value, label) ->
                val on = value == selected
                val content by animateColorAsState(if (on) look(value).content else colors.textSecondary, tween(180), label = "segment")
                Row(
                    Modifier.weight(1f).height(42.dp).clip(shape)
                        .pressable(role = Role.Tab) { onSelect(value) }
                        .semantics { this.selected = on },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!on) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(look(value).dot))
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        label, size = if (on) 14.sp else 13.sp, maxLines = 1, color = content,
                        weight = if (on) FontWeight.Bold else FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/** Icon with a line or two of text, for an empty or blocked screen. */
@Composable
fun EmptyState(icon: ImageVector, title: String, body: String? = null, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = OneUi.colors.textSecondary.copy(alpha = 0.6f), size = 54.dp)
        Spacer(Modifier.height(18.dp))
        Text(title, weight = FontWeight.SemiBold, size = 18.sp, align = androidx.compose.ui.text.style.TextAlign.Center)
        if (body != null) {
            Spacer(Modifier.height(6.dp))
            Text(body, size = 15.sp, color = OneUi.colors.textSecondary, align = androidx.compose.ui.text.style.TextAlign.Center)
        }
        if (action != null) {
            Spacer(Modifier.height(24.dp))
            action()
        }
    }
}
