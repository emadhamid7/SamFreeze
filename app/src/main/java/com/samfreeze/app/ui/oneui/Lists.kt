package com.samfreeze.app.ui.oneui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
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
@OptIn(ExperimentalFoundationApi::class)
fun <T> LazyListScope.cardItems(
    items: List<T>,
    key: (T) -> Any,
    dividerInset: Dp = RowPadding,
    row: @Composable (T) -> Unit
) {
    itemsIndexed(items, key = { _, item -> key(item) }, contentType = { _, _ -> "card" }) { index, item ->
        Column(
            Modifier.fillMaxWidth().clip(partShape(index, items.size)).background(OneUi.colors.card)
                .padding(top = if (index == 0) 4.dp else 0.dp, bottom = if (index == items.size - 1) 4.dp else 0.dp)
        ) {
            row(item)
            if (index < items.size - 1) Divider(dividerInset)
        }
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(CardCorner)).background(OneUi.colors.card),
        content = content
    )
}

@Composable
fun Divider(start: Dp = RowPadding, end: Dp = RowPadding) {
    Box(Modifier.fillMaxWidth().padding(start = start, end = end).height(0.8.dp).background(OneUi.colors.divider))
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
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val press = if (onClick == null) Modifier
    else Modifier.pressable(enabled = enabled, onLongClick = onLongClick, onClick = onClick)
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
    enabled: Boolean = true
) {
    ListRow(
        title = title, subtitle = subtitle, enabled = enabled,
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

/** Sideways-scrolling filter chips. */
@Composable
fun <T> Chips(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, dot: ((T) -> Color)? = null) {
    val colors = OneUi.colors
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(if (on) colors.text else colors.card)
                    .pressable(role = Role.Tab) { onSelect(value) }
                    .height(36.dp)
                    .padding(horizontal = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dot != null) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(dot(value)))
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    label, size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1,
                    color = if (on) colors.background else colors.text
                )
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
