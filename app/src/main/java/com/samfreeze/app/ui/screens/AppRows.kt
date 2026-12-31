package com.samfreeze.app.ui.screens

import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samfreeze.app.R
import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.model.AppInfo
import com.samfreeze.app.model.FreezeLevel
import com.samfreeze.app.ui.MainViewModel
import com.samfreeze.app.ui.UiState
import com.samfreeze.app.ui.oneui.CheckCircle
import com.samfreeze.app.ui.oneui.ConfirmDialog
import com.samfreeze.app.ui.oneui.Haptic
import com.samfreeze.app.ui.oneui.Icon
import com.samfreeze.app.ui.oneui.Icons
import com.samfreeze.app.ui.oneui.ListRow
import com.samfreeze.app.ui.oneui.RowPadding
import com.samfreeze.app.ui.oneui.Switch
import com.samfreeze.app.ui.oneui.Text
import com.samfreeze.app.ui.oneui.pressable
import com.samfreeze.app.ui.theme.OneUi
import com.samfreeze.app.ui.theme.riskColor

private val IconSize = 40.dp

/** Where dividers start in app lists: under the text, not under the icon. */
val AppDividerInset = RowPadding + IconSize + 16.dp

@Composable
fun levelName(level: FreezeLevel): String = stringResource(
    when (level) {
        FreezeLevel.RECOMMENDED -> R.string.level_recommended
        FreezeLevel.ADVANCED -> R.string.level_advanced
        FreezeLevel.EXPERT -> R.string.level_expert
        FreezeLevel.UNSAFE -> R.string.level_unsafe
    }
)

/** App icon, faded while the app is frozen, with an optional safety dot. */
@Composable
fun AppIcon(app: AppInfo, size: Dp = IconSize, frozen: Boolean = app.isFrozen, risk: FreezeLevel? = null) {
    val repository = (LocalContext.current.applicationContext as SamFreezeApp).packages
    var bitmap by remember(app.packageName) {
        mutableStateOf(repository.cachedIcon(app.packageName)?.asImageBitmap())
    }
    LaunchedEffect(app.packageName) {
        if (bitmap == null) bitmap = repository.loadIcon(app.packageName)?.asImageBitmap()
    }
    Box(Modifier.size(size)) {
        val icon = bitmap
        if (icon != null) {
            Image(icon, null, Modifier.fillMaxSize().alpha(if (frozen) 0.45f else 1f))
        } else {
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(size * 0.32f)).background(OneUi.colors.field),
                Alignment.Center
            ) {
                Text(
                    app.label.take(1).uppercase(), size = (size.value * 0.42f).sp,
                    weight = FontWeight.SemiBold, color = OneUi.colors.textSecondary
                )
            }
        }
        if (risk != null) {
            Box(
                Modifier.align(Alignment.BottomEnd).offset(2.dp, 2.dp).size(13.dp)
                    .clip(CircleShape).background(riskColor(risk))
                    .border(2.dp, OneUi.colors.card, CircleShape)
            )
        }
    }
}

/** One app in a list. [checked] is set while picking apps, and shows a tick box in front. */
@Composable
fun AppRow(
    app: AppInfo,
    subtitle: String?,
    onClick: () -> Unit,
    subtitleColor: Color = OneUi.colors.textSecondary,
    subtitleLines: Int = 1,
    frozen: Boolean = app.isFrozen,
    showRisk: Boolean = false,
    checked: Boolean? = null,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    ListRow(
        haptic = if (checked != null) Haptic.TICK else null,
        title = app.label,
        titleLines = 1,
        subtitle = subtitle,
        subtitleLines = subtitleLines,
        subtitleColor = subtitleColor,
        onClick = onClick,
        onLongClick = onLongClick,
        leading = {
            if (checked != null) {
                Box(Modifier.size(IconSize), Alignment.Center) { CheckCircle(checked) }
            } else {
                AppIcon(app, frozen = frozen, risk = if (showRisk) app.uadInfo?.freezeLevel else null)
            }
        },
        trailing = trailing
    )
}

/**
 * Freeze switch at the end of a row. The line in front of it shows that the row
 * itself does something else: it opens the app's page. With [onInfo] there is
 * an info button for that as well.
 */
@Composable
fun RowSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, onInfo: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onInfo != null) Box(
            Modifier.size(40.dp).clip(CircleShape).pressable(role = Role.Button, onClick = onInfo), Alignment.Center
        ) { Icon(Icons.Info, stringResource(R.string.app_info), tint = OneUi.colors.textSecondary, size = 22.dp) }
        Box(Modifier.padding(horizontal = 6.dp).width(0.8.dp).height(24.dp).background(OneUi.colors.divider))
        Switch(checked, onCheckedChange)
    }
}

/** Asks before freezing. Apps that can break the phone get a stronger text. */
@Composable
fun FreezeDialog(app: AppInfo, risky: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) = ConfirmDialog(
    title = stringResource(R.string.freeze_title, app.label),
    message = when {
        app.uadInfo?.freezeLevel == FreezeLevel.UNSAFE -> stringResource(R.string.freeze_unsafe_body)
        risky -> stringResource(R.string.freeze_risky_body)
        else -> stringResource(R.string.freeze_body)
    },
    confirm = stringResource(R.string.freeze),
    danger = risky,
    onDismiss = onDismiss,
    onConfirm = onConfirm
)

/** What freezing several apps at once means, with a warning when [risky] of them can break the phone. */
@Composable
fun freezeManyMessage(risky: Int): String =
    if (risky == 0) stringResource(R.string.freeze_body_many) else pluralStringResource(R.plurals.freeze_n_risky, risky, risky)

/**
 * Freezes a whole set of apps, asking first where that is wanted or when any of
 * them can break the phone. The second argument is the name for it in History.
 */
@Composable
fun rememberFreezeManyRequest(state: UiState, vm: MainViewModel): (Collection<String>, String?) -> Unit {
    var pending by remember { mutableStateOf<Pair<List<AppInfo>, String?>?>(null) }
    pending?.let { (apps, label) ->
        val risky = apps.count { vm.isRisky(it) }
        ConfirmDialog(
            title = pluralStringResource(R.plurals.freeze_n_title, apps.size, apps.size),
            message = freezeManyMessage(risky),
            confirm = stringResource(R.string.freeze),
            danger = risky > 0,
            onDismiss = { pending = null }
        ) { vm.setFrozen(apps.map { it.packageName }, freeze = true, label = label) }
    }
    return { packages, label ->
        val apps = vm.notFrozen(packages)
        if (apps.isNotEmpty() && (state.settings.confirmBeforeFreeze || apps.any { vm.isRisky(it) })) pending = apps to label
        else vm.setFrozen(packages, freeze = true, label = label)
    }
}

fun List<AppInfo>.matching(query: String): List<AppInfo> {
    val q = query.trim()
    if (q.isEmpty()) return this
    return filter { it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
}

fun List<AppInfo>.byName(): List<AppInfo> = sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })

fun relativeTime(time: Long): String =
    DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

/** Opens another screen or app. Not every phone has something that can handle every intent. */
fun Context.open(intent: Intent?) {
    val opened = intent != null && runCatching { startActivity(intent) }.isSuccess
    if (!opened) Toast.makeText(this, getString(R.string.could_not_open), Toast.LENGTH_SHORT).show()
}
