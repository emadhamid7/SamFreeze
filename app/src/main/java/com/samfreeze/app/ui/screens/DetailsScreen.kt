package com.samfreeze.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.ui.MainViewModel
import com.samfreeze.app.ui.UiState
import com.samfreeze.app.ui.formatBytes
import com.samfreeze.app.ui.oneui.BarItem
import com.samfreeze.app.ui.oneui.Card
import com.samfreeze.app.ui.oneui.ConfirmDialog
import com.samfreeze.app.ui.oneui.Divider
import com.samfreeze.app.ui.oneui.EmptyState
import com.samfreeze.app.ui.oneui.FloatingBar
import com.samfreeze.app.ui.oneui.FloatingBarSpace
import com.samfreeze.app.ui.oneui.Icons
import com.samfreeze.app.ui.oneui.ListRow
import com.samfreeze.app.ui.oneui.MenuItem
import com.samfreeze.app.ui.oneui.MoreButton
import com.samfreeze.app.ui.oneui.PillButton
import com.samfreeze.app.ui.oneui.Screen
import com.samfreeze.app.ui.oneui.SectionTitle
import com.samfreeze.app.ui.oneui.SwitchRow
import com.samfreeze.app.ui.oneui.Text
import com.samfreeze.app.ui.oneui.ToolbarButton
import com.samfreeze.app.ui.theme.OneUi
import com.samfreeze.app.ui.theme.riskColor
import kotlinx.coroutines.launch

/** App info, in the same order as Samsung's own App info page. */
@Composable
fun DetailsScreen(packageName: String, state: UiState, vm: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val app = state.app(packageName)
    var confirmFreeze by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    var confirmUninstall by remember { mutableStateOf(false) }
    var background by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(packageName) {
        vm.loadStorage(packageName)
        background = vm.isBackgroundAllowed(packageName)
    }

    if (app == null) {
        Screen(stringResource(R.string.app_info), onBack = onBack, expandable = false) {
            item { EmptyState(Icons.Apps, stringResource(R.string.app_gone)) }
        }
        return
    }

    val frozen = state.showsFrozen(app)
    val launchIntent = remember(packageName, app.state) { vm.launchIntent(packageName) }
    fun requestFreeze(freeze: Boolean) {
        if (freeze && (state.settings.confirmBeforeFreeze || vm.isRisky(app))) confirmFreeze = true
        else vm.setFrozen(app, freeze)
    }

    Box(Modifier.fillMaxSize()) {
        Screen(
            title = stringResource(R.string.app_info),
            onBack = onBack,
            expandable = false,
            bottomSpace = FloatingBarSpace,
            actions = {
                ToolbarButton(
                    if (app.isFavorite) Icons.StarFilled else Icons.Star,
                    stringResource(R.string.favorite),
                    { vm.toggleFavorite(packageName) },
                    tint = if (app.isFavorite) OneUi.colors.primary else OneUi.colors.text
                )
                MoreButton(
                    listOfNotNull(
                        MenuItem(stringResource(R.string.open_in_settings)) {
                            context.open(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                            )
                        },
                        MenuItem(stringResource(R.string.copy_package_name)) {
                            context.getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText("package", packageName))
                        },
                        if (!state.settings.uninstallEnabled) null
                        else MenuItem(stringResource(R.string.uninstall)) { confirmUninstall = true }
                    )
                )
            }
        ) {
            item(key = "head") {
                Column(
                    Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 24.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppIcon(app, size = 72.dp, frozen = frozen)
                    Spacer(Modifier.height(14.dp))
                    Text(app.label, size = 24.sp, weight = FontWeight.SemiBold, align = TextAlign.Center)
                    Text(
                        stringResource(
                            when {
                                frozen -> R.string.frozen
                                app.isRunning -> R.string.running
                                else -> R.string.active
                            }
                        ),
                        Modifier.padding(top = 2.dp), size = 15.sp, weight = FontWeight.SemiBold,
                        color = if (frozen || app.isRunning) OneUi.colors.primary else OneUi.colors.textSecondary
                    )
                }
            }
            app.uadInfo?.let { info ->
                item(key = "safety") {
                    Card(Modifier.padding(bottom = 10.dp)) {
                        Column(Modifier.padding(horizontal = 22.dp, vertical = 17.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(riskColor(info.freezeLevel)))
                                Spacer(Modifier.width(9.dp))
                                Text(levelName(info.freezeLevel), weight = FontWeight.SemiBold)
                            }
                            Text(
                                info.description.trim().ifEmpty { levelDescription(info.freezeLevel) },
                                Modifier.padding(top = 5.dp), size = 14.sp, color = OneUi.colors.textSecondary
                            )
                        }
                    }
                }
            }
            item(key = "switches") {
                Card {
                    SwitchRow(
                        stringResource(R.string.freeze_app), frozen, ::requestFreeze,
                        subtitle = stringResource(R.string.freeze_app_desc)
                    )
                    Divider()
                    SwitchRow(
                        stringResource(R.string.quick_stop), packageName in state.quickStop, { vm.toggleQuickStop(packageName) },
                        subtitle = stringResource(R.string.quick_stop_row_desc)
                    )
                    Divider()
                    SwitchRow(
                        stringResource(R.string.background_usage), background != false,
                        { allowed ->
                            background = allowed
                            scope.launch { if (!vm.setBackgroundAllowed(packageName, allowed)) background = !allowed }
                        },
                        subtitle = stringResource(R.string.background_usage_desc),
                        enabled = background != null && !frozen
                    )
                }
            }
            item(key = "storage") {
                SectionTitle(stringResource(R.string.usage))
                Card {
                    val storage = state.storage[packageName]
                    ListRow(
                        stringResource(R.string.storage),
                        subtitle = if (storage == null) stringResource(R.string.measuring) else stringResource(
                            R.string.storage_detail,
                            formatBytes(storage.total), formatBytes(storage.appBytes), formatBytes(storage.dataBytes)
                        )
                    )
                    Divider()
                    ListRow(
                        stringResource(R.string.cache),
                        subtitle = storage?.let { formatBytes(it.cacheBytes) },
                        trailing = {
                            PillButton(stringResource(R.string.clear), { vm.clearCache(app) }, quiet = true, small = true)
                        }
                    )
                    state.lastUsed?.let { used ->
                        Divider()
                        ListRow(
                            stringResource(R.string.last_used),
                            subtitle = used[packageName]?.let { relativeTime(it) } ?: stringResource(R.string.not_used_lately)
                        )
                    }
                }
            }
            item(key = "about") {
                SectionTitle(stringResource(R.string.app_details))
                Card {
                    ListRow(stringResource(R.string.package_name), subtitle = packageName)
                    Divider()
                    ListRow(stringResource(R.string.version), subtitle = app.versionName ?: "-")
                    Divider()
                    ListRow(
                        stringResource(R.string.type),
                        subtitle = stringResource(if (app.isSystemApp) R.string.system_app else R.string.user_app)
                    )
                    Divider()
                    ListRow(stringResource(R.string.uid), subtitle = app.uid.toString())
                    app.apkPath?.let {
                        Divider()
                        ListRow(stringResource(R.string.location), subtitle = it)
                    }
                }
            }
        }

        FloatingBar(
            listOf(
                // Opening a frozen app unfreezes it first.
                BarItem(Icons.Open, stringResource(R.string.open), enabled = frozen || launchIntent != null) {
                    if (frozen) vm.setFrozen(app, false) { context.open(vm.launchIntent(packageName)) }
                    else context.open(launchIntent)
                },
                BarItem(
                    if (frozen) Icons.Sun else Icons.Snowflake,
                    stringResource(if (frozen) R.string.unfreeze else R.string.freeze)
                ) { requestFreeze(!frozen) },
                BarItem(Icons.Stop, stringResource(R.string.force_stop), enabled = !frozen) { confirmStop = true }
            ),
            Modifier.align(Alignment.BottomCenter)
        )
    }

    if (confirmFreeze) FreezeDialog(app, vm.isRisky(app), { confirmFreeze = false }) { vm.setFrozen(app, true) }
    if (confirmStop) ConfirmDialog(
        title = stringResource(R.string.force_stop_title),
        message = stringResource(R.string.force_stop_body),
        confirm = stringResource(R.string.force_stop),
        onDismiss = { confirmStop = false }
    ) { vm.forceStop(listOf(packageName)) }
    if (confirmUninstall) ConfirmDialog(
        title = stringResource(R.string.uninstall_title, app.label),
        message = stringResource(if (app.isSystemApp) R.string.uninstall_system_body else R.string.uninstall_user_body),
        confirm = stringResource(R.string.uninstall),
        danger = true,
        onDismiss = { confirmUninstall = false }
    ) { vm.uninstall(app, then = onBack) }
}
