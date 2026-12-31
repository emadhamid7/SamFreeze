package com.samfreeze.app.ui.oneui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import com.samfreeze.app.ui.theme.OneUi

/** What a page's list looks like right now, for the bars that hover above it to blur. */
class Backdrop {
    internal var layer by mutableStateOf<GraphicsLayer?>(null)
    internal var list by mutableStateOf<LazyListState?>(null)
    internal var origin by mutableStateOf(Offset.Zero)
    /** Changes whenever the list was drawn anew. */
    internal var drawn by mutableStateOf(0)
}

/** Null where Android can't blur (before 12), and in menus and dialogs, which stay solid. */
private val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Every page has one of its own, so two pages sliding past each other don't mix. */
@Composable
fun BackdropHost(content: @Composable () -> Unit) {
    val backdrop = remember { if (Build.VERSION.SDK_INT >= 31) Backdrop() else null }
    CompositionLocalProvider(LocalBackdrop provides backdrop, content = content)
}

/** Marks a page's list as what shines through its bars. */
@Composable
internal fun Modifier.backdropSource(list: LazyListState): Modifier {
    val backdrop = LocalBackdrop.current ?: return this
    val layer = rememberGraphicsLayer()
    DisposableEffect(backdrop, layer, list) {
        backdrop.layer = layer
        backdrop.list = list
        onDispose { if (backdrop.layer === layer) backdrop.layer = null }
    }
    // A plain number: reading the state back while drawing would make it draw forever.
    val count = remember { IntArray(1) }
    return this
        .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            backdrop.drawn = ++count[0]
        }
}

/** Frosted glass in [color], or plain [color] where there is nothing to blur. */
@Composable
internal fun Modifier.frosted(color: Color): Modifier {
    val backdrop = LocalBackdrop.current ?: return background(color)
    val blur = rememberGraphicsLayer()
    val page = OneUi.colors.background
    val glass = color.copy(alpha = if (OneUi.colors.dark) 0.66f else 0.7f)
    var place by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { place = it.positionInRoot() }
        .drawBehind {
            val source = backdrop.layer
            // Read only to be drawn again when the list scrolls or changes.
            val list = backdrop.list
            val seen = backdrop.drawn + (list?.firstVisibleItemIndex ?: 0) + (list?.firstVisibleItemScrollOffset ?: 0)
            if (source == null || seen < 0) {
                drawRect(color)
                return@drawBehind
            }
            val radius = 22.dp.toPx()
            blur.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            blur.record {
                drawRect(page)
                translate(backdrop.origin.x - place.x, backdrop.origin.y - place.y) { drawLayer(source) }
            }
            drawLayer(blur)
            drawRect(glass)
        }
}
