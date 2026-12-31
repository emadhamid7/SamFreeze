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

/** A list as it looks right now. */
internal class BackdropSource(val layer: GraphicsLayer, val list: LazyListState) {
    var origin by mutableStateOf(Offset.Zero)
    /** Changes whenever the list was drawn anew. */
    var drawn by mutableStateOf(0)
}

/** What the bars that hover above a page blur. [outer] belongs to bars that stay while pages inside change. */
class Backdrop internal constructor(private val outer: Backdrop?) {
    internal var source by mutableStateOf<BackdropSource?>(null)
        private set

    internal fun show(new: BackdropSource) {
        source = new
        outer?.show(new)
    }

    internal fun hide(old: BackdropSource) {
        if (source === old) source = null
        outer?.hide(old)
    }
}

/** Null where Android can't blur (before 12), and in menus and dialogs, which stay solid. */
private val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Every page has one of its own, so two pages sliding past each other don't mix. */
@Composable
fun BackdropHost(content: @Composable () -> Unit) {
    val outer = LocalBackdrop.current
    val backdrop = remember(outer) { if (Build.VERSION.SDK_INT >= 31) Backdrop(outer) else null }
    CompositionLocalProvider(LocalBackdrop provides backdrop, content = content)
}

/** Marks a page's list as what shines through its bars. */
@Composable
internal fun Modifier.backdropSource(list: LazyListState): Modifier {
    val backdrop = LocalBackdrop.current ?: return this
    val layer = rememberGraphicsLayer()
    val source = remember(layer, list) { BackdropSource(layer, list) }
    DisposableEffect(backdrop, source) {
        backdrop.show(source)
        onDispose { backdrop.hide(source) }
    }
    // A plain number: reading the state back while drawing would make it draw forever.
    val count = remember { IntArray(1) }
    return this
        .onGloballyPositioned { source.origin = it.positionInRoot() }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            source.drawn = ++count[0]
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
            val source = backdrop.source
            if (source == null) {
                drawRect(color)
                return@drawBehind
            }
            // Read only so that this is drawn again when the list scrolls or changes.
            source.drawn
            source.list.firstVisibleItemIndex
            source.list.firstVisibleItemScrollOffset
            val radius = 22.dp.toPx()
            blur.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            blur.record {
                drawRect(page)
                translate(source.origin.x - place.x, source.origin.y - place.y) { drawLayer(source.layer) }
            }
            drawLayer(blur)
            drawRect(glass)
        }
}
