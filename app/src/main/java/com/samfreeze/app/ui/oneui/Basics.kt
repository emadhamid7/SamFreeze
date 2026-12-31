package com.samfreeze.app.ui.oneui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.ui.theme.OneUi

@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 17.sp,
    color: Color = OneUi.colors.text,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontWeight = weight,
            fontFamily = OneUi.font,
            textAlign = align,
            lineHeight = size * 1.3f
        ),
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines
    )
}

@Composable
fun Icon(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = OneUi.colors.text,
    size: Dp = 24.dp
) {
    Image(
        painter = rememberVectorPainter(icon),
        contentDescription = contentDescription,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size)
    )
}

/** One UI's press effect: the pressed area dims for a moment and shrinks a little. [haptic] is felt on a tap. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressable(
    enabled: Boolean = true,
    role: Role? = null,
    onLongClick: (() -> Unit)? = null,
    haptic: Haptic? = hapticFor(role),
    onClick: () -> Unit
): Modifier = composed {
    val haptics = LocalHaptics.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val overlay by animateColorAsState(
        if (pressed) OneUi.colors.press else OneUi.colors.press.copy(alpha = 0f),
        tween(if (pressed) 80 else 260), label = "press"
    )
    val shrink by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.6f, stiffness = 600f), label = "shrink")
    drawWithContent {
        if (shrink == 1f) drawContent() else scale(shrink) { this@drawWithContent.drawContent() }
        drawRect(overlay)
    }.combinedClickable(
        interactionSource = source,
        indication = null,
        enabled = enabled,
        role = role,
        onLongClick = onLongClick?.let { action -> { haptics.play(Haptic.LONG_PRESS); action() } },
        onClick = { haptic?.let { haptics.play(it) }; onClick() }
    )
}

/** The thumb stretches under the finger, then springs across. */
@Composable
fun Switch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = OneUi.colors
    val haptics = LocalHaptics.current
    val track by animateColorAsState(if (checked) colors.primary else colors.switchOff, tween(200), label = "track")
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val length = if (pressed) 22.dp else 17.5.dp
    val thumb by animateDpAsState(length, spring(dampingRatio = 0.7f, stiffness = 700f), label = "length")
    val place by animateDpAsState(if (checked) 34.5.dp - length else 2.5.dp, spring(dampingRatio = 0.72f, stiffness = 520f), label = "place")
    val toggle = if (onCheckedChange == null) Modifier else Modifier.toggleable(
        value = checked,
        interactionSource = source,
        indication = null,
        enabled = enabled,
        role = Role.Switch,
        onValueChange = { haptics.switch(it); onCheckedChange(it) }
    )
    // The touch area is larger than the drawing.
    Box(modifier.then(toggle).size(48.dp, 44.dp).alpha(if (enabled) 1f else 0.4f), Alignment.Center) {
        Box(Modifier.size(37.dp, 22.5.dp).clip(CircleShape).background(track), Alignment.CenterStart) {
            Box(Modifier.offset(x = place).size(thumb, 17.5.dp).clip(CircleShape).background(Color(0xFFFCFCFE)))
        }
    }
}

/** Round tick box used in selection mode and pickers. */
@Composable
fun CheckCircle(checked: Boolean, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val colors = OneUi.colors
    val fill by animateColorAsState(if (checked) colors.primary else Color.Transparent, tween(140), label = "check")
    Box(
        modifier.size(size).clip(CircleShape).background(fill)
            .border(1.7.dp, if (checked) colors.primary else colors.switchOff, CircleShape),
        Alignment.Center
    ) {
        if (checked) Icon(Icons.Check, null, tint = Color.White, size = size * 0.7f)
    }
}

@Composable
fun Radio(selected: Boolean, modifier: Modifier = Modifier) {
    val colors = OneUi.colors
    val color = if (selected) colors.primary else colors.switchOff
    Box(modifier.size(21.dp).border(1.8.dp, color, CircleShape), Alignment.Center) {
        if (selected) Box(Modifier.size(11.dp).clip(CircleShape).background(color))
    }
}

/** Filled pill button. The quiet version is grey, for everything but the main action. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    quiet: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    small: Boolean = false,
    busy: Boolean = false,
    icon: ImageVector? = null
) {
    val colors = OneUi.colors
    val fill = if (quiet) colors.field else colors.primary
    val content = when {
        danger -> colors.danger
        quiet -> colors.text
        else -> Color.White
    }
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .background(fill)
            .pressable(enabled = enabled && !busy, role = Role.Button, haptic = Haptic.TAP, onClick = onClick)
            .defaultMinSize(minHeight = if (small) 34.dp else 48.dp)
            .padding(PaddingValues(horizontal = if (small) 16.dp else 26.dp)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (busy) {
            Spinner(size = 16.dp, color = content)
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(icon, null, tint = content, size = if (small) 16.dp else 20.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, size = if (small) 14.sp else 17.sp, weight = FontWeight.SemiBold, color = content, maxLines = 1)
    }
}

@Composable
fun Spinner(modifier: Modifier = Modifier, size: Dp = 44.dp, color: Color = OneUi.colors.primary) {
    val angle by rememberInfiniteTransition(label = "spin").animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)), label = "angle"
    )
    Canvas(modifier.size(size).padding(size / 14)) {
        val width = this.size.width / 8
        drawArc(color.copy(alpha = 0.18f), 0f, 360f, false, style = Stroke(width))
        drawArc(color, angle, 100f, false, style = Stroke(width, cap = StrokeCap.Round))
    }
}

/** Swallows taps so they do not reach what lies behind. */
fun Modifier.blockTouches(onClick: () -> Unit = {}): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
}
