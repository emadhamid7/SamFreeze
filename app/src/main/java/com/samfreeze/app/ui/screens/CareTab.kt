package com.samfreeze.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.model.FreezeLevel
import com.samfreeze.app.ui.MainViewModel
import com.samfreeze.app.ui.UiState
import com.samfreeze.app.ui.oneui.Card
import com.samfreeze.app.ui.oneui.ConfirmDialog
import com.samfreeze.app.ui.oneui.Divider
import com.samfreeze.app.ui.oneui.FloatingBarSpace
import com.samfreeze.app.ui.oneui.IconBadge
import com.samfreeze.app.ui.oneui.Icons
import com.samfreeze.app.ui.oneui.ListRow
import com.samfreeze.app.ui.oneui.MenuItem
import com.samfreeze.app.ui.oneui.MoreButton
import com.samfreeze.app.ui.oneui.PillButton
import com.samfreeze.app.ui.oneui.Screen
import com.samfreeze.app.ui.oneui.Text
import com.samfreeze.app.ui.theme.OneUi

private const val GB = 1_000_000_000.0

/** Overview and tools, laid out like Device care. */
@Composable
fun CareTab(state: UiState, vm: MainViewModel, open: (String) -> Unit) {
    var confirmUnfreezeAll by remember { mutableStateOf(false) }
    LaunchedEffect(state.apps.isEmpty()) {
        if (state.apps.isNotEmpty() && state.lastUsed == null) vm.loadUsage(sizes = false)
    }

    Screen(
        title = stringResource(R.string.app_care),
        subtitle = null,
        bottomSpace = FloatingBarSpace,
        actions = {
            MoreButton(
                listOf(
                    MenuItem(stringResource(R.string.unfreeze_all), enabled = state.frozenCount > 0) { confirmUnfreezeAll = true },
                    MenuItem(stringResource(R.string.settings)) { open(Routes.SETTINGS) }
                )
            )
        }
    ) {
        if (notReady(state, vm::checkRoot)) return@Screen

        item(key = "overview") {
            Card {
                Column(
                    Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 22.dp, start = 22.dp, end = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FrozenRing(state.frozenCount, state.apps.size)
                    Spacer(Modifier.height(20.dp))
                    PillButton(
                        stringResource(if (state.frozenCount > 0) R.string.view_frozen_apps else R.string.find_bloat),
                        onClick = { open(if (state.frozenCount > 0) Routes.FROZEN else Routes.LEVELS) },
                        quiet = state.frozenCount > 0
                    )
                }
            }
        }
        state.device?.let { device ->
            item(key = "device") {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Meter(stringResource(R.string.memory), device.ramUsed, device.ramTotal, Color(0xFF3DBE5B), Modifier.weight(1f))
                    Meter(stringResource(R.string.storage), device.storageUsed, device.storageTotal, Color(0xFF7A6BFF), Modifier.weight(1f))
                }
            }
        }
        item(key = "tools") {
            val recommended = state.apps.count { !it.isFrozen && it.uadInfo?.freezeLevel == FreezeLevel.RECOMMENDED }
            val unused = unusedApps(state)?.size
            Card(Modifier.padding(top = 10.dp)) {
                Tool(
                    Icons.Layers, Color(0xFF387AFF), stringResource(R.string.debloat),
                    pluralStringResource(R.plurals.n_safe_to_freeze, recommended, recommended)
                ) { open(Routes.LEVELS) }
                Divider(ToolDividerInset)
                Tool(
                    Icons.Moon, Color(0xFF6C5CE7), stringResource(R.string.unused_apps),
                    if (unused == null) stringResource(R.string.unused_apps_desc)
                    else pluralStringResource(R.plurals.n_apps, unused, unused)
                ) { open(Routes.UNUSED) }
                Divider(ToolDividerInset)
                Tool(
                    Icons.Routine, Color(0xFFFF8126), stringResource(R.string.modes),
                    if (state.modes.isEmpty()) stringResource(R.string.modes_desc) else state.modes.joinToString { it.name }
                ) { open(Routes.MODES) }
                Divider(ToolDividerInset)
                Tool(Icons.Broom, Color(0xFF14B8A6), stringResource(R.string.clean_cache), stringResource(R.string.clean_cache_desc)) {
                    open(Routes.CACHE)
                }
            }
        }
        item(key = "more_tools") {
            Card(Modifier.padding(top = 10.dp)) {
                Tool(Icons.Restore, Color(0xFF3DBE5B), stringResource(R.string.removed_apps), stringResource(R.string.removed_apps_desc)) {
                    open(Routes.REMOVED)
                }
                Divider(ToolDividerInset)
                Tool(Icons.Clock, Color(0xFF8A8A92), stringResource(R.string.history), stringResource(R.string.history_desc)) {
                    open(Routes.HISTORY)
                }
            }
        }
    }

    if (confirmUnfreezeAll) ConfirmDialog(
        title = stringResource(R.string.unfreeze_all_title),
        message = pluralStringResource(R.plurals.unfreeze_all_body, state.frozenCount, state.frozenCount),
        confirm = stringResource(R.string.unfreeze),
        onDismiss = { confirmUnfreezeAll = false },
        onConfirm = vm::unfreezeAll
    )
}

private val ToolDividerInset = 76.dp

@Composable
private fun Tool(icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, title: String, subtitle: String, onClick: () -> Unit) =
    ListRow(title, subtitle = subtitle, subtitleLines = 1, onClick = onClick, leading = { IconBadge(icon, color) })

@Composable
private fun FrozenRing(frozen: Int, total: Int) {
    val colors = OneUi.colors
    val share = if (total == 0) 0f else frozen / total.toFloat()
    Box(Modifier.size(168.dp), Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(7.dp)) {
            drawArc(colors.field, 0f, 360f, false, style = Stroke(13.dp.toPx()))
            if (share > 0f) drawArc(
                colors.primary, -90f, (360f * share).coerceAtLeast(4f), false,
                style = Stroke(13.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(frozen.toString(), size = 42.sp, weight = FontWeight.SemiBold)
            Text(stringResource(R.string.frozen_of_n, total), size = 14.sp, color = colors.textSecondary)
        }
    }
}

@Composable
private fun Meter(title: String, used: Long, total: Long, color: Color, modifier: Modifier) {
    val share = if (total <= 0) 0f else (used / total.toFloat()).coerceIn(0f, 1f)
    Card(modifier) {
        Column(Modifier.padding(20.dp)) {
            Text(title, size = 15.sp, weight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.used_of_total, "%.1f".format(used / GB), "%.0f".format(total / GB)),
                Modifier.padding(top = 2.dp, bottom = 14.dp), size = 13.sp, color = OneUi.colors.textSecondary, maxLines = 1
            )
            Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(OneUi.colors.field)) {
                Box(Modifier.fillMaxWidth(share).fillMaxHeight().clip(CircleShape).background(color))
            }
        }
    }
}
