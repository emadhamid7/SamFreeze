package com.samfreeze.app.ui.oneui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Moves between groups of the same list with a sideways swipe, or a tap on their tabs. */
class SwipeState<T> internal constructor(
    private val pages: List<T>,
    start: T,
    private val rightToLeft: Boolean,
    private val scope: CoroutineScope,
    private val onSwiped: () -> Unit,
    private val onChange: (T) -> Unit
) {
    /** Where it is heading. The list itself follows once the old group has slid away. */
    var target by mutableStateOf(start)
        private set
    internal var offset by mutableStateOf(0f)
        private set
    /** False while one group replaces another. Rows must not slide up and down on top of that. */
    var settled by mutableStateOf(true)
        private set
    private var shown = start
    private var width = 1f
    private var moving: Job? = null

    /** The group that comes in when the content moves this way, or null at either end. */
    private fun neighbour(movement: Float): T? {
        val forward = (movement < 0f) != rightToLeft
        return pages.getOrNull(pages.indexOf(target) + if (forward) 1 else -1)
    }

    fun go(to: T) {
        target = to
        moving?.cancel()
        moving = scope.launch {
            if (to != shown) {
                val forward = pages.indexOf(to) > pages.indexOf(shown)
                val away = if (forward != rightToLeft) -width else width
                animate(offset, away, animationSpec = tween(120)) { value, _ -> offset = value }
                shown = to
                settled = false
                onChange(to)
                offset = -away * 0.6f
            }
            animate(offset, 0f, animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)) { value, _ -> offset = value }
            settled = true
        }
    }

    internal fun gestures(modifier: Modifier): Modifier = modifier.pointerInput(this) {
        val velocity = VelocityTracker()
        val fast = 700.dp.toPx()
        width = size.width.toFloat()
        detectHorizontalDragGestures(
            onDragStart = {
                width = size.width.toFloat() // Split screen may have changed it.
                moving?.cancel()
                velocity.resetTracking()
            },
            onDragCancel = { go(target) },
            onDragEnd = {
                val speed = velocity.calculateVelocity().x
                val flung = abs(speed) > fast && speed * offset > 0f
                val next = if (abs(offset) > width * 0.24f || flung) neighbour(offset) else null
                if (next != null) onSwiped()
                go(next ?: target)
            }
        ) { change, amount ->
            change.consume()
            velocity.addPosition(change.uptimeMillis, change.position)
            // Past the first and last group it only gives a little.
            offset += if (neighbour(offset + amount) == null) amount * 0.2f else amount
        }
    }

    /** For the parts of the page that belong to the group and move with it. */
    val content: Modifier = Modifier.graphicsLayer {
        translationX = offset
        alpha = 1f - 0.6f * (abs(offset) / width).coerceIn(0f, 1f)
    }
}

@Composable
fun <T> rememberSwipeState(pages: List<T>, start: T, onChange: (T) -> Unit): SwipeState<T> {
    val scope = rememberCoroutineScope()
    val change by rememberUpdatedState(onChange)
    val haptics by rememberUpdatedState(LocalHaptics.current)
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    return remember(rightToLeft) {
        SwipeState(pages, start, rightToLeft, scope, { haptics.play(Haptic.TICK) }, { change(it) })
    }
}
