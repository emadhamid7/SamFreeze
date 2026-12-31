package com.samfreeze.app.ui.oneui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.samfreeze.app.ui.theme.OneUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PullDistance = 72.dp

/** Follows a finger pulling a list down past its first row. */
class PullState internal constructor(
    private val distance: Float,
    private val scope: CoroutineScope,
    private val canRefresh: () -> Boolean,
    private val onReached: () -> Unit,
    private val refresh: suspend () -> Unit
) : NestedScrollConnection {

    internal var pulled by mutableStateOf(0f)
        private set
    internal var refreshing by mutableStateOf(false)
        private set
    private var settling: Job? = null

    /** 0 at rest, 1 when letting go would refresh. */
    internal val progress: Float get() = pulled / distance

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        // Moving back up undoes the pull before the list itself scrolls.
        if (refreshing || pulled <= 0f || available.y >= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
        val used = maxOf(available.y, -pulled)
        pulled += used
        return Offset(0f, used)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (refreshing || available.y <= 0f || source != NestedScrollSource.UserInput || !canRefresh()) return Offset.Zero
        settling?.cancel()
        val before = pulled
        // Gets heavier the further it is pulled.
        pulled = (pulled + available.y * 0.5f * (1f - pulled / (distance * 2f))).coerceIn(0f, distance * 1.6f)
        if (before < distance && pulled >= distance) onReached()
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (refreshing || pulled <= 0f) return Velocity.Zero
        if (pulled >= distance) start() else settle()
        return available
    }

    private fun start() {
        refreshing = true
        scope.launch {
            try {
                animate(pulled, distance) { value, _ -> pulled = value }
                refresh()
                delay(300) // Long enough to be seen when the refresh was instant.
            } finally {
                refreshing = false
            }
            settle()
        }
    }

    private fun settle() {
        settling?.cancel()
        settling = scope.launch { animate(pulled, 0f) { value, _ -> pulled = value } }
    }
}

/** [onRefresh] is null while there is nothing to refresh. It should return once the new content is in. */
@Composable
internal fun rememberPullState(onRefresh: (suspend () -> Unit)?): PullState {
    val distance = with(LocalDensity.current) { PullDistance.toPx() }
    val scope = rememberCoroutineScope()
    val refresh by rememberUpdatedState(onRefresh)
    val haptics by rememberUpdatedState(LocalHaptics.current)
    return remember(distance) {
        PullState(distance, scope, { refresh != null }, { haptics.play(Haptic.PULL) }, { refresh?.invoke() })
    }
}

/** The round spinner that comes down from behind the toolbar, [top] below the screen's edge. */
@Composable
internal fun PullIndicator(state: PullState, top: Dp, modifier: Modifier = Modifier) {
    if (state.pulled <= 0f && !state.refreshing) return
    val color = OneUi.colors.primary
    Box(
        modifier.padding(top = top)
            .offset { IntOffset(0, (state.pulled - 48.dp.toPx()).roundToInt()) }
            .graphicsLayer { alpha = (state.progress * 1.5f).coerceIn(0f, 1f) }
            .size(42.dp).floating(CircleShape, 6.dp),
        Alignment.Center
    ) {
        if (state.refreshing) Spinner(size = 24.dp)
        else Canvas(Modifier.size(24.dp).padding(2.dp)) {
            val width = 3.dp.toPx()
            drawArc(color.copy(alpha = 0.18f), 0f, 360f, false, style = Stroke(width))
            drawArc(color, -90f, 300f * state.progress.coerceIn(0f, 1f), false, style = Stroke(width, cap = StrokeCap.Round))
        }
    }
}
