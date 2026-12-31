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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.model.Access
import com.samfreeze.app.model.AppDetails
import com.samfreeze.app.model.AppInfo
import com.samfreeze.app.model.Origin
import com.samfreeze.app.ui.MainViewModel
import com.samfreeze.app.ui.UiState
import com.samfreeze.app.ui.formatBytes
import com.samfreeze.app.ui.oneui.BarItem
import com.samfreeze.app.ui.oneui.Card
import com.samfreeze.app.ui.oneui.ConfirmDialog
import com.samfreeze.app.ui.oneui.Dialog
import com.samfreeze.app.ui.oneui.DialogButton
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
    var allPermissions by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf<AppDetails?>(null) }
    var background by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(packageName) {
        details = vm.details(packageName)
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
            title = app.label,
            onBack = onBack,
            expandable = false,
            titleOnScroll = true,
            bottomSpace = FloatingBarSpace,
            actions = {
                MoreButton(
                    listOf(
                        MenuItem(stringResource(R.string.open_in_settings)) {
                            context.open(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                            )
                        },
                        MenuItem(stringResource(R.string.copy_package_name)) {
                            context.getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText("package", packageName))
                        }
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
            item(key = "purpose") { PurposeCard(app, details) }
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
            details?.let { info ->
                item(key = "permissions") {
                    SectionTitle(stringResource(R.string.permissions))
                    Card { PermissionRows(info) { allPermissions = true } }
                }
                item(key = "origin") {
                    SectionTitle(stringResource(R.string.origin))
                    Card { OriginRows(app, info) }
                }
            }
            item(key = "about") {
                SectionTitle(stringResource(R.string.app_details))
                Card {
                    ListRow(stringResource(R.string.package_name), subtitle = packageName)
                    Divider()
                    ListRow(stringResource(R.string.version), subtitle = app.versionName ?: "-")
                    details?.let { info ->
                        Divider()
                        ListRow(stringResource(R.string.last_updated), subtitle = relativeTime(info.updatedAt))
                        Divider()
                        ListRow(stringResource(R.string.made_for), subtitle = stringResource(R.string.android_api, info.targetSdk))
                        Divider()
                        ListRow(
                            stringResource(R.string.parts),
                            subtitle = stringResource(R.string.parts_detail, info.screens, info.services)
                        )
                    }
                    Divider()
                    ListRow(stringResource(R.string.uid), subtitle = app.uid.toString())
                }
            }
        }

        FloatingBar(
            listOfNotNull(
                // Opening a frozen app unfreezes it first.
                BarItem(Icons.Open, stringResource(R.string.open), enabled = frozen || launchIntent != null) {
                    if (frozen) vm.setFrozen(app, false) { context.open(vm.launchIntent(packageName)) }
                    else context.open(launchIntent)
                },
                BarItem(
                    if (frozen) Icons.Sun else Icons.Snowflake,
                    stringResource(if (frozen) R.string.unfreeze else R.string.freeze)
                ) { requestFreeze(!frozen) },
                BarItem(Icons.Stop, stringResource(R.string.force_stop), enabled = !frozen) { confirmStop = true },
                if (!state.settings.uninstallEnabled) null
                else BarItem(Icons.Trash, stringResource(R.string.uninstall)) { confirmUninstall = true }
            ),
            Modifier.align(Alignment.BottomCenter)
        )
    }

    if (allPermissions) Dialog(
        onDismiss = { allPermissions = false },
        title = stringResource(R.string.permissions),
        buttons = listOf(DialogButton(stringResource(R.string.ok)) { allPermissions = false })
    ) {
        details?.permissions.orEmpty().forEach { (name, granted) ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 6.dp)) {
                Text(name.substringAfterLast('.'), size = 14.sp)
                Text(
                    stringResource(if (granted) R.string.allowed else R.string.not_allowed), size = 13.sp,
                    color = if (granted) OneUi.colors.primary else OneUi.colors.textSecondary
                )
            }
        }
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
        message = listOfNotNull(
            if (vm.isRisky(app)) stringResource(R.string.uninstall_risky) else null,
            stringResource(if (app.isSystemApp) R.string.uninstall_system_body else R.string.uninstall_user_body)
        ).joinToString("\n\n"),
        confirm = stringResource(R.string.uninstall),
        danger = true,
        onDismiss = { confirmUninstall = false }
    ) { vm.uninstall(app, then = onBack) }
}

/** The first thing on the page: what the app is for, and whether it is safe to freeze. */
@Composable
private fun PurposeCard(app: AppInfo, details: AppDetails?) {
    val context = LocalContext.current
    val info = app.uadInfo
    val color = info?.let { riskColor(it.freezeLevel) } ?: OneUi.colors.textSecondary
    Card(Modifier.padding(bottom = 10.dp)) {
        Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.what_it_does), Modifier.weight(1f), weight = FontWeight.SemiBold)
                Row(
                    Modifier.clip(CircleShape).background(color.copy(alpha = 0.16f)).padding(horizontal = 11.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        info?.let { levelName(it.freezeLevel) } ?: stringResource(R.string.not_rated),
                        size = 13.sp, weight = FontWeight.SemiBold
                    )
                }
            }
            val about = info?.description?.ifBlank { null } ?: details?.ownDescription
            Text(
                about ?: stringResource(if (app.isSystemApp) R.string.no_description_system else R.string.no_description_user),
                Modifier.padding(top = 8.dp), size = 15.sp
            )
            if (info != null) Text(
                levelDescription(info.freezeLevel), Modifier.padding(top = 8.dp), size = 14.sp, color = OneUi.colors.textSecondary
            )
            PillButton(
                stringResource(R.string.search_online),
                {
                    val search = Uri.parse("https://www.google.com/search").buildUpon()
                        .appendQueryParameter("q", app.packageName).build()
                    context.open(Intent(Intent.ACTION_VIEW, search))
                },
                Modifier.padding(top = 14.dp), quiet = true, small = true
            )
        }
    }
}

@Composable
private fun PermissionRows(details: AppDetails, onShowAll: () -> Unit) {
    val (sensitive, abilities) = details.granted.partition { it.sensitive }
    ListRow(
        stringResource(R.string.can_access),
        subtitle = if (sensitive.isEmpty()) stringResource(R.string.nothing_sensitive) else accessNames(sensitive), subtitleLines = 8
    )
    if (abilities.isNotEmpty()) {
        Divider()
        ListRow(stringResource(R.string.can_also), subtitle = accessNames(abilities), subtitleLines = 8)
    }
    if (details.denied.isNotEmpty()) {
        Divider()
        ListRow(stringResource(R.string.asked_not_allowed), subtitle = accessNames(details.denied), subtitleLines = 8)
    }
    if (details.permissions.isNotEmpty()) {
        Divider()
        ListRow(
            pluralStringResource(R.plurals.see_all_permissions, details.permissions.size, details.permissions.size),
            titleColor = OneUi.colors.primary, onClick = onShowAll
        )
    }
}

@Composable
private fun OriginRows(app: AppInfo, details: AppDetails) {
    ListRow(
        stringResource(R.string.comes_from),
        subtitle = stringResource(
            when (details.origin) {
                Origin.SYSTEM -> R.string.origin_system
                Origin.SYSTEM_PRIVILEGED -> R.string.origin_privileged
                Origin.PRODUCT -> R.string.origin_product
                Origin.VENDOR -> R.string.origin_vendor
                Origin.REGION -> R.string.origin_region
                Origin.UPDATED_SYSTEM -> R.string.origin_updated
                Origin.INSTALLED -> R.string.origin_installed
            }
        )
    )
    if (details.partOfSystem) {
        Divider()
        ListRow(
            stringResource(R.string.part_of_system), subtitle = stringResource(R.string.part_of_system_desc),
            titleColor = OneUi.colors.danger
        )
    }
    app.apkPath?.let {
        Divider()
        ListRow(stringResource(R.string.location), subtitle = it)
    }
    details.installer?.let {
        Divider()
        ListRow(stringResource(R.string.installed_by), subtitle = it)
    }
}

@Composable
private fun accessNames(list: List<Access>): String {
    val names = list.map {
        stringResource(
            when (it) {
                Access.LOCATION -> R.string.access_location
                Access.CAMERA -> R.string.access_camera
                Access.MICROPHONE -> R.string.access_microphone
                Access.CONTACTS -> R.string.access_contacts
                Access.PHONE -> R.string.access_phone
                Access.CALL_LOGS -> R.string.access_call_logs
                Access.MESSAGES -> R.string.access_messages
                Access.CALENDAR -> R.string.access_calendar
                Access.FILES -> R.string.access_files
                Access.NEARBY -> R.string.access_nearby
                Access.HEALTH -> R.string.access_health
                Access.NOTIFICATIONS -> R.string.access_notifications
                Access.INTERNET -> R.string.access_internet
                Access.START_AT_BOOT -> R.string.access_boot
                Access.OVERLAY -> R.string.access_overlay
                Access.INSTALL_APPS -> R.string.access_install
                Access.CHANGE_SETTINGS -> R.string.access_settings
                Access.SEE_USAGE -> R.string.access_usage
            }
        )
    }
    return names.joinToString(", ")
}
