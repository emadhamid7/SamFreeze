package com.samfreeze.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.samfreeze.app.R
import com.samfreeze.app.data.Backup
import com.samfreeze.app.ui.MainViewModel
import com.samfreeze.app.ui.RootState
import com.samfreeze.app.ui.UiState
import com.samfreeze.app.ui.UpdateState
import com.samfreeze.app.ui.oneui.Card
import com.samfreeze.app.ui.oneui.ChoiceDialog
import com.samfreeze.app.ui.oneui.ConfirmDialog
import com.samfreeze.app.ui.oneui.Divider
import com.samfreeze.app.ui.oneui.Haptic
import com.samfreeze.app.ui.oneui.IconBadge
import com.samfreeze.app.ui.oneui.Icons
import com.samfreeze.app.ui.oneui.ListRow
import com.samfreeze.app.ui.oneui.LocalHaptics
import com.samfreeze.app.ui.oneui.Radio
import com.samfreeze.app.ui.oneui.RowPadding
import com.samfreeze.app.ui.oneui.Screen
import com.samfreeze.app.ui.oneui.SectionTitle
import com.samfreeze.app.ui.oneui.Spinner
import com.samfreeze.app.ui.oneui.SwitchRow
import com.samfreeze.app.ui.oneui.Text
import com.samfreeze.app.ui.oneui.pressable
import com.samfreeze.app.ui.theme.OneUi
import com.samfreeze.app.ui.theme.isDarkTheme
import com.samfreeze.app.work.Notifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REPO_URL = "https://github.com/emadhamid7/SamFreeze"
private const val PROFILE_URL = "https://github.com/emadhamid7"
private const val TELEGRAM_URL = "https://t.me/Samfreeze"
private const val COFFEE_URL = "https://buymeacoffee.com/Eimad"
private const val UAD_URL = "https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation"

@Composable
fun intervalName(minutes: Int): String = stringResource(
    when (minutes) {
        60 -> R.string.every_hour
        6 * 60 -> R.string.every_6_hours
        12 * 60 -> R.string.every_12_hours
        24 * 60 -> R.string.every_day
        7 * 24 * 60 -> R.string.every_week
        else -> R.string.off
    }
)

@Composable
fun IntervalDialog(title: String, selected: Int, onDismiss: () -> Unit, onSelect: (Int) -> Unit) = ChoiceDialog(
    title, listOf(0, 60, 6 * 60, 12 * 60, 24 * 60, 7 * 24 * 60).map { it to intervalName(it) },
    selected, onDismiss, onSelect
)

@Composable
fun SettingsScreen(state: UiState, vm: MainViewModel, open: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = state.settings
    val dark = isDarkTheme(settings.theme)
    var choosingClean by remember { mutableStateOf(false) }
    var showUpdate by remember { mutableStateOf(false) }
    var choosingStop by remember { mutableStateOf(false) }
    val haptics = LocalHaptics.current
    // Android's own switch for this can be changed while the app is in the background.
    var allowed by remember { mutableStateOf(Notifier.isAllowed(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = Notifier.isAllowed(context)
        onPauseOrDispose { }
    }
    val askToNotify = rememberNotificationRequest()
    val turnOnNotify = rememberNotificationRequest(onDenied = {
        context.open(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    })
    // Asked for when something that runs by itself is switched on.
    fun automatic(on: Boolean) {
        if (on && settings.notify) askToNotify()
    }
    val requestFreeze = rememberFreezeManyRequest(state, vm)
    val fromBackup = stringResource(R.string.from_backup)

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = vm.createBackup().toJson()
            val saved = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) } }.isSuccess
            }
            vm.toast(context.getString(if (saved) R.string.backup_saved else R.string.backup_not_saved))
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val backup = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() } }
                    .getOrNull()?.let { Backup.fromJson(it) }
            }
            if (backup == null) vm.toast(context.getString(R.string.backup_unreadable))
            else vm.applyBackup(backup).let { if (it.isNotEmpty()) requestFreeze(it, fromBackup) }
        }
    }
    val ready = state.root == RootState.AVAILABLE && !state.loading

    Screen(title = stringResource(R.string.settings), onBack = onBack) {
        item(key = "display") {
            SectionTitle(stringResource(R.string.display))
            Card {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 20.dp)) {
                    ThemeChoice(false, !dark, stringResource(R.string.light), Modifier.weight(1f)) { vm.edit { setTheme("light") } }
                    ThemeChoice(true, dark, stringResource(R.string.dark), Modifier.weight(1f)) { vm.edit { setTheme("dark") } }
                }
                Divider(RowIconInset)
                SwitchRow(
                    stringResource(R.string.match_phone_theme), settings.theme == "system", { on ->
                        vm.edit { setTheme(if (on) "system" else if (dark) "dark" else "light") }
                    },
                    leading = { RowIcon(Icons.Theme, 0xFF6C5CE7) }
                )
                if (Build.VERSION.SDK_INT >= 31) {
                    Divider(RowIconInset)
                    SwitchRow(
                        stringResource(R.string.use_palette), settings.usePalette, { vm.edit { setUsePalette(it) } },
                        subtitle = stringResource(R.string.use_palette_desc),
                        leading = { RowIcon(Icons.Palette, 0xFFE84393) }
                    )
                }
            }
        }
        item(key = "vibration") {
            SectionTitle(stringResource(R.string.touch))
            Card {
                SwitchRow(
                    stringResource(R.string.haptics), settings.vibrate,
                    { on ->
                        if (on) haptics.play(Haptic.SWITCH_ON, always = true)
                        vm.edit { setVibrate(on) }
                    },
                    subtitle = stringResource(R.string.haptics_desc),
                    leading = { RowIcon(Icons.Vibrate, 0xFFFF8126) }
                )
            }
        }
        item(key = "list") {
            SectionTitle(stringResource(R.string.app_list))
            Card {
                SwitchRow(
                    stringResource(R.string.show_package_names), settings.showPackageNames, { vm.edit { setShowPackageNames(it) } },
                    leading = { RowIcon(Icons.Tag, 0xFF387AFF) }
                )
                Divider(RowIconInset)
                SwitchRow(
                    stringResource(R.string.show_risk_dots), settings.showRiskDots, { vm.edit { setShowRiskDots(it) } },
                    subtitle = stringResource(R.string.show_risk_dots_desc),
                    leading = { RowIcon(Icons.Care, 0xFF3DBE5B) }
                )
                Divider(RowIconInset)
                SwitchRow(
                    stringResource(R.string.confirm_before_freeze), settings.confirmBeforeFreeze, { vm.edit { setConfirmBeforeFreeze(it) } },
                    subtitle = stringResource(R.string.confirm_before_freeze_desc),
                    leading = { RowIcon(Icons.Question, 0xFFF2A007) }
                )
                Divider(RowIconInset)
                SwitchRow(
                    stringResource(R.string.refresh_on_resume), settings.refreshOnResume, { vm.edit { setRefreshOnResume(it) } },
                    leading = { RowIcon(Icons.Sync, 0xFF14B8A6) }
                )
            }
        }
        item(key = "automation") {
            SectionTitle(stringResource(R.string.automation))
            Card {
                ListRow(
                    stringResource(R.string.auto_quick_stop), subtitle = intervalName(settings.autoQuickStopMinutes),
                    subtitleColor = OneUi.colors.primary, onClick = { choosingStop = true },
                    leading = { RowIcon(Icons.Stop, 0xFFDB3B26) }
                )
                Divider(RowIconInset)
                ListRow(
                    stringResource(R.string.auto_clean), subtitle = intervalName(settings.autoClearCacheMinutes),
                    subtitleColor = OneUi.colors.primary, onClick = { choosingClean = true },
                    leading = { RowIcon(Icons.Broom, 0xFF14B8A6) }
                )
                Divider(RowIconInset)
                SwitchRow(
                    stringResource(R.string.notifications), settings.notify && allowed,
                    { on ->
                        vm.edit { setNotify(on) }
                        if (on) turnOnNotify()
                    },
                    subtitle = stringResource(R.string.notifications_desc),
                    leading = { RowIcon(Icons.Bell, 0xFFF2A007) }
                )
            }
        }
        item(key = "backup") {
            SectionTitle(stringResource(R.string.backup))
            Card {
                ListRow(
                    stringResource(R.string.backup_export), subtitle = stringResource(R.string.backup_export_desc),
                    enabled = ready, onClick = { export.launch("samfreeze-backup.json") },
                    leading = { RowIcon(Icons.Upload, 0xFF387AFF) }
                )
                Divider(RowIconInset)
                ListRow(
                    stringResource(R.string.backup_import), subtitle = stringResource(R.string.backup_import_desc),
                    enabled = ready, onClick = { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    leading = { RowIcon(Icons.Restore, 0xFF3DBE5B) }
                )
            }
        }
        item(key = "advanced") {
            SectionTitle(stringResource(R.string.advanced))
            Card {
                SwitchRow(
                    stringResource(R.string.allow_uninstall), settings.uninstallEnabled, { vm.edit { setUninstallEnabled(it) } },
                    subtitle = stringResource(R.string.allow_uninstall_desc),
                    leading = { RowIcon(Icons.Trash, 0xFFDB3B26) }
                )
                Divider(RowIconInset)
                ListRow(
                    stringResource(R.string.root_access),
                    subtitle = stringResource(
                        when (state.root) {
                            RootState.AVAILABLE -> R.string.root_granted
                            RootState.UNAVAILABLE -> R.string.root_not_granted
                            RootState.CHECKING -> R.string.root_checking
                        }
                    ),
                    subtitleColor = if (state.root == RootState.UNAVAILABLE) OneUi.colors.danger else OneUi.colors.textSecondary,
                    onClick = vm::checkRoot,
                    leading = { RowIcon(Icons.Key, 0xFF8A8A92) }
                )
            }
        }
        item(key = "update") {
            SectionTitle(stringResource(R.string.app_update))
            Card {
                val update = state.update
                ListRow(
                    stringResource(R.string.check_for_updates),
                    subtitle = when (update) {
                        is UpdateState.Unknown -> stringResource(R.string.version_n, vm.appVersion)
                        is UpdateState.Checking -> stringResource(R.string.update_checking)
                        is UpdateState.Latest -> stringResource(R.string.update_latest, vm.appVersion)
                        is UpdateState.Available -> stringResource(R.string.update_available, update.release.version)
                        is UpdateState.Downloading -> stringResource(R.string.update_downloading, update.percent)
                        is UpdateState.Installing -> stringResource(R.string.update_installing)
                        is UpdateState.Failed -> update.reason
                    },
                    subtitleColor = when (update) {
                        is UpdateState.Available -> OneUi.colors.primary
                        is UpdateState.Failed -> OneUi.colors.danger
                        else -> OneUi.colors.textSecondary
                    },
                    onClick = {
                        if (update is UpdateState.Available) showUpdate = true
                        else vm.checkForUpdate { showUpdate = true }
                    },
                    trailing = when (update) {
                        is UpdateState.Checking, is UpdateState.Downloading, is UpdateState.Installing -> {
                            { Spinner(Modifier.padding(end = 10.dp), size = 22.dp) }
                        }
                        is UpdateState.Available -> {
                            { Box(Modifier.padding(end = 12.dp).size(9.dp).clip(CircleShape).background(OneUi.colors.danger)) }
                        }
                        else -> null
                    },
                    leading = { RowIcon(Icons.Download, 0xFF387AFF) }
                )
                Divider(RowIconInset)
                SwitchRow(
                    stringResource(R.string.auto_update), settings.autoUpdate, { vm.setAutoUpdate(it); automatic(it) },
                    subtitle = stringResource(R.string.auto_update_desc),
                    leading = { RowIcon(Icons.Clock, 0xFF6C5CE7) }
                )
            }
        }
        item(key = "about") {
            Card(Modifier.padding(top = 18.dp)) {
                ListRow(
                    stringResource(R.string.about), onClick = { open(Routes.ABOUT) },
                    leading = { RowIcon(Icons.Info, 0xFF8A8A92) }
                )
            }
        }
    }

    val release = (state.update as? UpdateState.Available)?.release
    if (showUpdate && release != null) ConfirmDialog(
        title = stringResource(R.string.update_title, release.version),
        message = release.notes.ifEmpty { stringResource(R.string.update_body) },
        confirm = stringResource(R.string.update),
        onDismiss = { showUpdate = false }
    ) {
        // Without root the browser takes over, and Android installs it from there.
        if (state.root == RootState.AVAILABLE) vm.installUpdate(release)
        else context.open(Intent(Intent.ACTION_VIEW, Uri.parse(release.apkUrl)))
    }
    if (choosingStop) IntervalDialog(
        stringResource(R.string.auto_quick_stop), settings.autoQuickStopMinutes, { choosingStop = false }
    ) { vm.setAutoQuickStop(it); automatic(it > 0) }
    if (choosingClean) IntervalDialog(
        stringResource(R.string.auto_clean), settings.autoClearCacheMinutes, { choosingClean = false }
    ) { vm.setAutoClearCache(it); automatic(it > 0) }
}

private val RowIconInset = RowPadding + 36.dp + 16.dp

/** Coloured round icon in front of a row, as in Samsung's Settings. */
@Composable
private fun RowIcon(icon: ImageVector, color: Long) = IconBadge(icon, Color(color), 36.dp)

/** Light or Dark preview with its radio button, as on Samsung's Display page. */
@Composable
private fun ThemeChoice(dark: Boolean, selected: Boolean, label: String, modifier: Modifier, onClick: () -> Unit) {
    val outer = if (dark) Color(0xFF2B2D33) else Color(0xFFDDE1E8)
    val card = if (dark) Color(0xFF4A4E57) else Color.White
    val line = if (dark) Color(0xFF858A94) else Color(0xFFCDD0D6)
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).pressable(role = Role.RadioButton, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            Modifier.width(116.dp).height(82.dp).clip(RoundedCornerShape(18.dp)).background(outer).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(Color(0xFF387AFF), Color(0xFF3DBE5B)).forEach { dot ->
                Row(
                    Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(10.dp)).background(card).padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(11.dp).clip(CircleShape).background(dot))
                    Spacer(Modifier.width(7.dp))
                    Box(Modifier.width(44.dp).height(5.dp).clip(CircleShape).background(line))
                }
            }
        }
        Text(
            label, Modifier.padding(top = 10.dp, bottom = 9.dp), size = 15.sp,
            weight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) OneUi.colors.primary else OneUi.colors.text
        )
        Radio(selected)
    }
}

/** Name, version and links, centred like the About page of any Samsung app. */
@Composable
fun AboutScreen(vm: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember { vm.appVersion }
    fun browse(url: String) = context.open(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    // No toolbar title: the name right below already says it.
    Screen(title = "", onBack = onBack, expandable = false) {
        item(key = "head") {
            Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AppLogo()
                Text(stringResource(R.string.app_name), Modifier.padding(top = 16.dp), size = 28.sp, weight = FontWeight.SemiBold)
                Text(stringResource(R.string.version_n, version), Modifier.padding(top = 2.dp), size = 15.sp, color = OneUi.colors.textSecondary)
            }
        }
        item(key = "links") {
            Card {
                ListRow(stringResource(R.string.github), subtitle = stringResource(R.string.github_desc), onClick = { browse(REPO_URL) },
                    leading = { LinkIcon(R.drawable.ic_github) })
                Divider(ICON_INSET)
                ListRow(stringResource(R.string.telegram), subtitle = stringResource(R.string.telegram_desc), onClick = { browse(TELEGRAM_URL) },
                    leading = { LinkIcon(R.drawable.ic_telegram) })
                Divider(ICON_INSET)
                ListRow(stringResource(R.string.coffee), subtitle = stringResource(R.string.coffee_desc), onClick = { browse(COFFEE_URL) },
                    leading = { LinkIcon(R.drawable.ic_coffee) })
            }
        }
        item(key = "credits") {
            SectionTitle(stringResource(R.string.credits))
            Card {
                ListRow(stringResource(R.string.credit_emad), subtitle = stringResource(R.string.credit_emad_desc), onClick = { browse(PROFILE_URL) })
                Divider()
                ListRow(stringResource(R.string.credit_uad), subtitle = stringResource(R.string.credit_uad_desc), onClick = { browse(UAD_URL) })
            }
            Text(
                stringResource(R.string.made_by), Modifier.fillMaxWidth().padding(26.dp),
                size = 14.sp, color = OneUi.colors.textSecondary, align = TextAlign.Center
            )
        }
    }
}

/** The launcher icon, put together from its two layers and cropped the way a home screen does it. */
@Composable
private fun AppLogo() = Box(Modifier.size(84.dp).clip(RoundedCornerShape(26.dp)), Alignment.Center) {
    listOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground).forEach {
        Image(painterResource(it), null, Modifier.requiredSize(126.dp))
    }
}

private val ICON_INSET = 62.dp

@Composable
private fun LinkIcon(id: Int) = Image(
    painterResource(id), null, Modifier.size(24.dp),
    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(OneUi.colors.text)
)
