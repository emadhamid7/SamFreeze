package com.samfreeze.app.ui.screens

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.model.AppInfo
import com.samfreeze.app.model.Mode
import com.samfreeze.app.model.ModeSchedule
import com.samfreeze.app.modes.ModeTileService
import com.samfreeze.app.ui.MainViewModel
import com.samfreeze.app.ui.UiState
import com.samfreeze.app.ui.oneui.BarItem
import com.samfreeze.app.ui.oneui.Card
import com.samfreeze.app.ui.oneui.ConfirmDialog
import com.samfreeze.app.ui.oneui.Divider
import com.samfreeze.app.ui.oneui.EmptyState
import com.samfreeze.app.ui.oneui.FloatingBar
import com.samfreeze.app.ui.oneui.FloatingBarSpace
import com.samfreeze.app.ui.oneui.Haptic
import com.samfreeze.app.ui.oneui.Hint
import com.samfreeze.app.ui.oneui.Icon
import com.samfreeze.app.ui.oneui.Icons
import com.samfreeze.app.ui.oneui.ListRow
import com.samfreeze.app.ui.oneui.PillButton
import com.samfreeze.app.ui.oneui.Screen
import com.samfreeze.app.ui.oneui.SearchToolbar
import com.samfreeze.app.ui.oneui.SectionTitle
import com.samfreeze.app.ui.oneui.SwitchRow
import com.samfreeze.app.ui.oneui.Text
import com.samfreeze.app.ui.oneui.ToolbarButton
import com.samfreeze.app.ui.oneui.cardItems
import com.samfreeze.app.ui.oneui.pressable
import com.samfreeze.app.ui.theme.OneUi
import java.time.DayOfWeek
import java.time.format.TextStyle as DayStyle
import java.time.temporal.WeekFields
import java.util.Calendar
import java.util.Locale
import java.util.UUID

/** Dark enough for white text. */
private val ModeColors = listOf(0xFF2F6FF0, 0xFFD95F0E, 0xFF6C5CE7, 0xFF0B857A, 0xFFD6337F, 0xFF23893C)

/** Groups of apps that freeze together, each a tile that is tapped on and off. */
@Composable
fun ModesScreen(state: UiState, vm: MainViewModel, open: (String) -> Unit, onBack: () -> Unit) {
    val requestFreeze = rememberFreezeManyRequest(state, vm)
    Screen(
        title = stringResource(R.string.modes),
        subtitle = stringResource(R.string.modes_desc),
        onBack = onBack,
        actions = { ToolbarButton(Icons.Add, stringResource(R.string.create_mode), { open(Routes.newMode(emptySet())) }) }
    ) {
        if (notReady(state, vm::checkRoot, rows = false)) return@Screen
        if (state.modes.isEmpty()) {
            item(key = "empty") {
                EmptyState(Icons.Routine, stringResource(R.string.no_modes), stringResource(R.string.no_modes_body)) {
                    PillButton(stringResource(R.string.create_mode), { open(Routes.newMode(emptySet())) })
                }
            }
            return@Screen
        }
        items(state.modes.withIndex().chunked(2), key = { it.first().value.id }) { pair ->
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (index, mode) ->
                    ModeTile(
                        mode, state.apps.filter { it.packageName in mode.packages }, Color(ModeColors[index % ModeColors.size]),
                        Modifier.weight(1f), onEdit = { open(Routes.mode(mode.id)) }
                    ) { on ->
                        if (on) requestFreeze(mode.packages, mode.name)
                        else vm.setFrozen(mode.packages, freeze = false, label = mode.name)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item(key = "hint") { Hint(stringResource(R.string.modes_hint)) }
    }
}

/** Filled in the mode's own colour while all of its [apps] are frozen. */
@Composable
private fun ModeTile(
    mode: Mode, apps: List<AppInfo>, color: Color, modifier: Modifier, onEdit: () -> Unit, onToggle: (Boolean) -> Unit
) {
    val colors = OneUi.colors
    val on = apps.isNotEmpty() && apps.all { it.isFrozen }
    val fill by animateColorAsState(if (on) color else colors.card, tween(260), label = "mode")
    val text = if (on) Color.White else colors.text
    val quiet = if (on) Color.White.copy(alpha = 0.85f) else colors.textSecondary
    val status = stringResource(if (on) R.string.on else R.string.off)
    Column(
        modifier.clip(RoundedCornerShape(26.dp)).background(fill)
            .pressable(enabled = apps.isNotEmpty(), role = Role.Switch, haptic = if (on) Haptic.SWITCH_OFF else Haptic.SWITCH_ON) { onToggle(!on) }
            .semantics { stateDescription = status }
            .height(172.dp).padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(if (on) Color.White.copy(alpha = 0.22f) else color), Alignment.Center) {
                Icon(Icons.Snowflake, null, tint = Color.White, size = 24.dp)
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(42.dp).clip(CircleShape).pressable(role = Role.Button, onClick = onEdit), Alignment.Center) {
                Icon(Icons.Edit, stringResource(R.string.edit_mode), tint = quiet, size = 20.dp)
            }
        }
        Spacer(Modifier.weight(1f))
        Text(mode.name, size = 18.sp, weight = FontWeight.SemiBold, color = text, maxLines = 1)
        Text(
            stringResource(R.string.history_line, status, pluralStringResource(R.plurals.n_apps, apps.size, apps.size)),
            Modifier.padding(top = 1.dp), size = 14.sp, color = quiet, maxLines = 1
        )
        // Keeps its line when empty, so names line up across tiles.
        Text(
            mode.schedule?.let { stringResource(R.string.mode_times, timeOfDay(it.freezeAt), timeOfDay(it.unfreezeAt)) }.orEmpty(),
            size = 13.sp, color = quiet, maxLines = 1
        )
    }
}

/** [id] is null for a new mode, which starts out with [initial] ticked. */
@Composable
fun ModeEditScreen(id: String?, initial: Set<String>, state: UiState, vm: MainViewModel, onBack: () -> Unit) {
    val existing = remember(id) { state.modes.firstOrNull { it.id == id } }
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var picked by rememberSaveable { mutableStateOf((existing?.packages ?: initial).toList()) }
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmRisky by remember { mutableStateOf(false) }
    var scheduled by rememberSaveable { mutableStateOf(existing?.schedule != null) }
    var freezeAt by rememberSaveable { mutableStateOf(existing?.schedule?.freezeAt ?: (18 * 60)) }
    var unfreezeAt by rememberSaveable { mutableStateOf(existing?.schedule?.unfreezeAt ?: (9 * 60)) }
    var days by rememberSaveable { mutableStateOf((existing?.schedule?.days ?: DayOfWeek.values().toSet()).map { it.value }) }
    var onTile by rememberSaveable { mutableStateOf(existing != null && state.tileMode == existing.id) }
    val context = LocalContext.current
    val askToNotify = rememberNotificationRequest()
    val searching = query != null
    BackHandler(enabled = searching) { query = null }

    // Ticked apps come first, but only sorted once, so rows do not jump while ticking.
    val apps = remember(state.apps, query) {
        val matches = state.apps.byName().matching(query.orEmpty())
        if (query.isNullOrBlank()) matches.sortedByDescending { it.packageName in picked } else matches
    }

    // An app that is no longer installed can't be frozen, so it isn't worth a warning.
    val risky = remember(state.apps, picked) { state.apps.filter { it.packageName in picked }.count { vm.isRisky(it) } }
    val scheduleWorks = !scheduled || (freezeAt != unfreezeAt && days.isNotEmpty())

    fun save() {
        val schedule = if (scheduled) ModeSchedule(freezeAt, unfreezeAt, days.map { DayOfWeek.of(it) }.toSet()) else null
        vm.saveMode(Mode(existing?.id ?: UUID.randomUUID().toString(), name.trim(), picked.toSet(), schedule), onTile)
        if (onTile && (existing == null || state.tileMode != existing.id)) ModeTileService.offer(context)
        onBack()
    }

    Box(Modifier.fillMaxSize()) {
        Screen(
            title = stringResource(if (existing == null) R.string.create_mode else R.string.edit_mode),
            onBack = onBack,
            expandable = false,
            bottomSpace = FloatingBarSpace,
            toolbar = if (!searching) null else {
                { SearchToolbar(query.orEmpty(), { query = it }, { query = null }) }
            },
            actions = {
                ToolbarButton(Icons.Search, stringResource(R.string.search), { query = "" })
                if (existing != null) ToolbarButton(Icons.Trash, stringResource(R.string.delete), { confirmDelete = true })
            }
        ) {
            if (!searching) item(key = "name") {
                Field(name, { name = it }, stringResource(R.string.mode_name))
                Card(Modifier.padding(top = 10.dp)) {
                    SwitchRow(
                        stringResource(R.string.mode_schedule), scheduled, { scheduled = it; if (it && state.settings.notify) askToNotify() },
                        subtitle = stringResource(R.string.mode_schedule_desc)
                    )
                    if (scheduled) {
                        Divider()
                        TimeRow(stringResource(R.string.freeze_at), freezeAt) { freezeAt = it }
                        Divider()
                        TimeRow(stringResource(R.string.unfreeze_at), unfreezeAt) { unfreezeAt = it }
                        Divider()
                        DayPicker(days) { day -> days = if (day in days) days - day else days + day }
                    }
                    Divider()
                    SwitchRow(
                        stringResource(R.string.mode_tile), onTile, { onTile = it },
                        subtitle = stringResource(R.string.mode_tile_desc)
                    )
                }
                if (!scheduleWorks) Hint(stringResource(if (days.isEmpty()) R.string.schedule_no_days else R.string.schedule_same_time))
                SectionTitle(pluralStringResource(R.plurals.n_apps, picked.size, picked.size))
            }
            cardItems(apps, key = { it.packageName }, dividerInset = AppDividerInset) { app ->
                val on = app.packageName in picked
                AppRow(
                    app, subtitle = app.packageName, checked = on,
                    onClick = { picked = if (on) picked - app.packageName else picked + app.packageName },
                    trailing = { AppIcon(app) }
                )
            }
        }
        FloatingBar(
            listOf(
                BarItem(Icons.Close, stringResource(R.string.cancel), onClick = onBack),
                BarItem(Icons.Check, stringResource(R.string.save), enabled = name.isNotBlank() && picked.isNotEmpty() && scheduleWorks) {
                    if (risky > 0 && (scheduled || onTile)) confirmRisky = true else save()
                }
            ),
            Modifier.align(Alignment.BottomCenter)
        )
    }

    if (confirmRisky) ConfirmDialog(
        title = stringResource(R.string.mode_risky_title),
        message = pluralStringResource(R.plurals.mode_risky_body, risky, risky),
        confirm = stringResource(R.string.save),
        danger = true,
        onDismiss = { confirmRisky = false },
        onConfirm = ::save
    )
    if (confirmDelete && existing != null) ConfirmDialog(
        title = stringResource(R.string.delete_mode_title, existing.name),
        message = stringResource(R.string.delete_mode_body),
        confirm = stringResource(R.string.delete),
        danger = true,
        onDismiss = { confirmDelete = false }
    ) {
        vm.deleteMode(existing.id)
        onBack()
    }
}

/** [minutes] after midnight, written the way the phone shows its clock. */
@Composable
private fun timeOfDay(minutes: Int): String {
    val day = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minutes / 60)
        set(Calendar.MINUTE, minutes % 60)
    }
    return DateFormat.getTimeFormat(LocalContext.current).format(day.time)
}

/** Opens the phone's own time picker, which on One UI is Samsung's. */
@Composable
private fun TimeRow(title: String, minutes: Int, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    val theme = if (OneUi.colors.dark) android.R.style.Theme_DeviceDefault_Dialog_Alert
    else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
    ListRow(title, subtitle = timeOfDay(minutes), subtitleColor = OneUi.colors.primary, onClick = {
        TimePickerDialog(
            context, theme, { _, hour, minute -> onPick(hour * 60 + minute) },
            minutes / 60, minutes % 60, DateFormat.is24HourFormat(context)
        ).show()
    })
}

/** A round button for each day of the week, starting on the day the phone's language does. [days] counts from Monday, 1. */
@Composable
private fun DayPicker(days: List<Int>, onToggle: (Int) -> Unit) {
    val colors = OneUi.colors
    val locale = Locale.getDefault()
    val first = WeekFields.of(locale).firstDayOfWeek
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        (0L..6L).map { first.plus(it) }.forEach { day ->
            val on = day.value in days
            val name = day.getDisplayName(DayStyle.FULL, locale)
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(if (on) colors.primary else colors.field)
                    .pressable(role = Role.Checkbox) { onToggle(day.value) }
                    .semantics { contentDescription = name; selected = on },
                Alignment.Center
            ) {
                Text(
                    day.getDisplayName(DayStyle.NARROW, locale), size = 15.sp, weight = FontWeight.SemiBold,
                    color = if (on) Color.White else colors.textSecondary, maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String) {
    val colors = OneUi.colors
    Box(
        Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(26.dp)).background(colors.card)
            .padding(horizontal = 22.dp, vertical = 18.dp)
    ) {
        if (value.isEmpty()) Text(hint, color = colors.textSecondary)
        BasicTextField(
            value = value, onValueChange = { onChange(it.take(40)) }, singleLine = true,
            textStyle = TextStyle(color = colors.text, fontSize = 17.sp, fontFamily = OneUi.font),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
