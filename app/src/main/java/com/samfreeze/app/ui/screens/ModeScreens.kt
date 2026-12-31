package com.samfreeze.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.model.Mode
import com.samfreeze.app.ui.MainViewModel
import com.samfreeze.app.ui.UiState
import com.samfreeze.app.ui.oneui.BarItem
import com.samfreeze.app.ui.oneui.ConfirmDialog
import com.samfreeze.app.ui.oneui.EmptyState
import com.samfreeze.app.ui.oneui.FloatingBar
import com.samfreeze.app.ui.oneui.FloatingBarSpace
import com.samfreeze.app.ui.oneui.Hint
import com.samfreeze.app.ui.oneui.IconBadge
import com.samfreeze.app.ui.oneui.Icons
import com.samfreeze.app.ui.oneui.ListRow
import com.samfreeze.app.ui.oneui.PillButton
import com.samfreeze.app.ui.oneui.Screen
import com.samfreeze.app.ui.oneui.SearchToolbar
import com.samfreeze.app.ui.oneui.SectionTitle
import com.samfreeze.app.ui.oneui.Switch
import com.samfreeze.app.ui.oneui.Text
import com.samfreeze.app.ui.oneui.ToolbarButton
import com.samfreeze.app.ui.oneui.cardItems
import com.samfreeze.app.ui.theme.OneUi
import java.util.UUID

private val ModeColors = listOf(0xFF387AFF, 0xFFFF8126, 0xFF6C5CE7, 0xFF14B8A6, 0xFFE84393, 0xFF3DBE5B)

/** Groups of apps that freeze together, each with one switch. */
@Composable
fun ModesScreen(state: UiState, vm: MainViewModel, open: (String) -> Unit, onBack: () -> Unit) {
    Screen(
        title = stringResource(R.string.modes),
        subtitle = stringResource(R.string.modes_desc),
        onBack = onBack,
        actions = { ToolbarButton(Icons.Add, stringResource(R.string.create_mode), { open(Routes.newMode(emptySet())) }) }
    ) {
        if (notReady(state, vm::checkRoot)) return@Screen
        if (state.modes.isEmpty()) {
            item(key = "empty") {
                EmptyState(Icons.Routine, stringResource(R.string.no_modes), stringResource(R.string.no_modes_body)) {
                    PillButton(stringResource(R.string.create_mode), { open(Routes.newMode(emptySet())) })
                }
            }
            return@Screen
        }
        cardItems(state.modes.withIndex().toList(), key = { it.value.id }, dividerInset = 76.dp) { (index, mode) ->
            val apps = state.apps.filter { it.packageName in mode.packages }
            ListRow(
                mode.name,
                subtitle = pluralStringResource(R.plurals.n_apps, apps.size, apps.size),
                leading = { IconBadge(Icons.Snowflake, Color(ModeColors[index % ModeColors.size])) },
                onClick = { open(Routes.mode(mode.id)) },
                trailing = {
                    Switch(
                        checked = apps.isNotEmpty() && apps.all { it.isFrozen },
                        onCheckedChange = { vm.setFrozen(mode.packages, freeze = it, label = mode.name) },
                        enabled = apps.isNotEmpty()
                    )
                }
            )
        }
        item(key = "hint") { Hint(stringResource(R.string.modes_hint)) }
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
    val searching = query != null
    BackHandler(enabled = searching) { query = null }

    // Ticked apps come first, but only sorted once, so rows do not jump while ticking.
    val apps = remember(state.apps, query) {
        val matches = state.apps.byName().matching(query.orEmpty())
        if (query.isNullOrBlank()) matches.sortedByDescending { it.packageName in picked } else matches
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
                BarItem(Icons.Check, stringResource(R.string.save), enabled = name.isNotBlank() && picked.isNotEmpty()) {
                    vm.saveMode(Mode(existing?.id ?: UUID.randomUUID().toString(), name.trim(), picked.toSet()))
                    onBack()
                }
            ),
            Modifier.align(Alignment.BottomCenter)
        )
    }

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
