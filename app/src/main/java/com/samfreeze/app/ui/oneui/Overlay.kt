package com.samfreeze.app.ui.oneui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.ui.theme.OneUi

private enum class OverlayKind { DIALOG, MENU }

private class OverlayEntry(val kind: OverlayKind, val dismiss: () -> Unit, val content: @Composable () -> Unit) {
    var visible by mutableStateOf(true)
}

private class OverlayState {
    val entries = mutableStateListOf<OverlayEntry>()
}

private val LocalOverlay = staticCompositionLocalOf { OverlayState() }

/**
 * Draws dialogs and menus over everything else, floating bars included. They
 * are part of the app's own window, which is what allows One UI's slide-up
 * from the bottom edge.
 */
@Composable
fun OverlayHost(content: @Composable () -> Unit) {
    val state = remember { OverlayState() }
    CompositionLocalProvider(LocalOverlay provides state) {
        Box(Modifier.fillMaxSize()) {
            content()
            state.entries.forEach { entry -> key(entry) { OverlayLayer(state, entry) } }
        }
    }
}

@Composable
private fun OverlayLayer(state: OverlayState, entry: OverlayEntry) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(entry.visible) {
        progress.animateTo(if (entry.visible) 1f else 0f, tween(if (entry.visible) 260 else 160, easing = FastOutSlowInEasing))
        if (!entry.visible) state.entries.remove(entry)
    }
    if (entry.visible) BackHandler(onBack = entry.dismiss)

    val dialog = entry.kind == OverlayKind.DIALOG
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .background(if (dialog) Color.Black.copy(alpha = if (OneUi.colors.dark) 0.55f else 0.32f) else Color.Transparent)
                .then(if (entry.visible) Modifier.blockTouches(entry.dismiss) else Modifier)
        )
        if (dialog) {
            Box(
                Modifier.fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .graphicsLayer {
                        alpha = progress.value
                        translationY = (1f - progress.value) * 90.dp.toPx()
                    },
                Alignment.BottomCenter
            ) { entry.content() }
        } else {
            Box(
                Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 8.dp, end = 10.dp)
                    .graphicsLayer {
                        alpha = progress.value
                        val scale = 0.85f + 0.15f * progress.value
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(1f, 0f)
                    }
            ) { entry.content() }
        }
    }
}

@Composable
private fun Overlay(kind: OverlayKind, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val state = LocalOverlay.current
    val latestDismiss by rememberUpdatedState(onDismiss)
    val latestContent by rememberUpdatedState(content)
    DisposableEffect(state) {
        val entry = OverlayEntry(kind, { latestDismiss() }) { latestContent() }
        state.entries.add(entry)
        onDispose { entry.visible = false }
    }
}

class DialogButton(val text: String, val danger: Boolean = false, val enabled: Boolean = true, val onClick: () -> Unit)

/** One UI dialog: a card at the bottom of the screen with text buttons side by side. */
@Composable
fun Dialog(
    onDismiss: () -> Unit,
    title: String? = null,
    message: String? = null,
    buttons: List<DialogButton> = emptyList(),
    content: (@Composable ColumnScope.() -> Unit)? = null
) = Overlay(OverlayKind.DIALOG, onDismiss) {
    val colors = OneUi.colors
    Column(
        Modifier.widthIn(max = 440.dp).fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(colors.dialog)
            .blockTouches()
            .padding(top = 24.dp, bottom = if (buttons.isEmpty()) 20.dp else 10.dp)
    ) {
        if (title != null) {
            Text(title, Modifier.padding(horizontal = 26.dp), size = 20.sp, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
        }
        Column(Modifier.weight(1f, fill = false).heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
            if (message != null) {
                Text(message, Modifier.padding(horizontal = 26.dp), size = 16.sp, color = colors.text.copy(alpha = 0.86f))
                Spacer(Modifier.height(14.dp))
            }
            content?.invoke(this)
        }
        if (buttons.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                buttons.forEachIndexed { index, button ->
                    if (index > 0) Box(Modifier.width(0.8.dp).height(16.dp).background(colors.divider))
                    val color = if (button.danger) colors.danger else colors.text
                    Box(
                        Modifier.weight(1f).clip(CircleShape)
                            .pressable(enabled = button.enabled, role = Role.Button, onClick = button.onClick)
                            .padding(horizontal = 6.dp, vertical = 13.dp),
                        Alignment.Center
                    ) {
                        Text(
                            button.text, size = 17.sp, weight = FontWeight.SemiBold, align = TextAlign.Center, maxLines = 2,
                            color = if (button.enabled) color else color.copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }
    }
}

/** Cancel plus one action. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onDismiss: () -> Unit,
    danger: Boolean = false,
    onConfirm: () -> Unit
) = Dialog(
    onDismiss = onDismiss, title = title, message = message,
    buttons = listOf(
        DialogButton(stringResource(R.string.cancel), onClick = onDismiss),
        DialogButton(confirm, danger = danger) { onDismiss(); onConfirm() }
    )
)

/** Pick one of a few options. Choosing closes the dialog. */
@Composable
fun <T> ChoiceDialog(title: String, options: List<Pair<T, String>>, selected: T, onDismiss: () -> Unit, onSelect: (T) -> Unit) =
    Dialog(
        onDismiss = onDismiss, title = title,
        buttons = listOf(DialogButton(stringResource(R.string.cancel), onClick = onDismiss))
    ) {
        options.forEach { (value, label) ->
            Row(
                Modifier.fillMaxWidth()
                    .pressable(role = Role.RadioButton) { onDismiss(); onSelect(value) }
                    .padding(horizontal = 26.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Radio(value == selected)
                Spacer(Modifier.width(16.dp))
                Text(label)
            }
        }
    }

class MenuItem(val text: String, val enabled: Boolean = true, val onClick: () -> Unit)

/** The three-dot menu, opening from the top corner. */
@Composable
fun PopupMenu(items: List<MenuItem>, onDismiss: () -> Unit) = Overlay(OverlayKind.MENU, onDismiss) {
    val colors = OneUi.colors
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.shadow(18.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
            .clip(shape)
            .background(colors.floating)
            .width(IntrinsicSize.Max)
            .widthIn(min = 190.dp, max = 300.dp)
            .padding(vertical = 8.dp)
    ) {
        items.forEach { item ->
            Text(
                item.text,
                Modifier.fillMaxWidth()
                    .pressable(enabled = item.enabled) { onDismiss(); item.onClick() }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                color = if (item.enabled) colors.text else colors.text.copy(alpha = 0.35f)
            )
        }
    }
}
