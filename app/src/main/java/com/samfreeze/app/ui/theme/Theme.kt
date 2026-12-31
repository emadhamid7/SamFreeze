package com.samfreeze.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import com.samfreeze.app.data.AppSettings
import com.samfreeze.app.model.FreezeLevel

/** One UI's colour roles. */
@Immutable
data class OneUiColors(
    val dark: Boolean,
    val background: Color,
    val card: Color,
    /** Floating bars, toolbar buttons and popup menus. */
    val floating: Color,
    val dialog: Color,
    val field: Color,
    val primary: Color,
    val text: Color,
    val textSecondary: Color,
    val divider: Color,
    val switchOff: Color,
    val danger: Color,
    val press: Color
)

private val Light = OneUiColors(
    dark = false,
    background = Color(0xFFF1F1F3),
    card = Color(0xFFFDFDFF),
    floating = Color(0xFFFFFFFF),
    dialog = Color(0xFFFCFCFF),
    field = Color(0xFFE6E6EA),
    primary = Color(0xFF387AFF),
    text = Color(0xFF010102),
    textSecondary = Color(0xFF76767C),
    divider = Color(0x14000000),
    switchOff = Color(0xFFB4B4BA),
    danger = Color(0xFFDB3B26),
    press = Color(0x12000000)
)

private val Dark = OneUiColors(
    dark = true,
    background = Color(0xFF010102),
    card = Color(0xFF17171A),
    floating = Color(0xFF26262A),
    dialog = Color(0xFF252528),
    field = Color(0xFF2C2C30),
    primary = Color(0xFF5B93FF),
    text = Color(0xFFFAFAFF),
    textSecondary = Color(0xFF98989F),
    divider = Color(0x1FFFFFFF),
    switchOff = Color(0xFF646368),
    danger = Color(0xFFFF6B55),
    press = Color(0x1AFFFFFF)
)

private val LocalColors = staticCompositionLocalOf { Light }

object OneUi {
    val colors: OneUiColors
        @Composable @ReadOnlyComposable get() = LocalColors.current

    /** Samsung's own font where the phone has it, the default font elsewhere. */
    val font: FontFamily = FontFamily(
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
            .map { Font(DeviceFontFamilyName("sec"), it) }
    )
}

/** Green = safe to freeze, up to red = leave alone. */
fun riskColor(level: FreezeLevel): Color = when (level) {
    FreezeLevel.RECOMMENDED -> Color(0xFF3DBE5B)
    FreezeLevel.ADVANCED -> Color(0xFFF2B51D)
    FreezeLevel.EXPERT -> Color(0xFFFF8126)
    FreezeLevel.UNSAFE -> Color(0xFFF0433A)
}

/** The same colours, strong enough for a filled shape with [onRiskFill] on top. */
fun riskFill(level: FreezeLevel): Color = when (level) {
    FreezeLevel.RECOMMENDED -> Color(0xFF23893C)
    FreezeLevel.ADVANCED -> Color(0xFFF6BE2E)
    FreezeLevel.EXPERT -> Color(0xFFD95F0E)
    FreezeLevel.UNSAFE -> Color(0xFFD5342B)
}

fun onRiskFill(level: FreezeLevel): Color = if (level == FreezeLevel.ADVANCED) Color(0xFF1B1400) else Color.White

/** The card colour with a hint of the group's own. [strong] is for the card at the top of the group. */
@Composable
fun riskTint(level: FreezeLevel, strong: Boolean = false): Color {
    val colors = OneUi.colors
    val share = if (colors.dark) (if (strong) 0.19f else 0.11f) else (if (strong) 0.18f else 0.09f)
    return riskColor(level).copy(alpha = share).compositeOver(colors.card)
}

@Composable
fun isDarkTheme(theme: String): Boolean = when (theme) {
    "light" -> false
    "dark" -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun SamFreezeTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = isDarkTheme(settings.theme)
    var colors = if (dark) Dark else Light
    if (settings.usePalette && Build.VERSION.SDK_INT >= 31) {
        val accent = if (dark) android.R.color.system_accent1_300 else android.R.color.system_accent1_600
        colors = colors.copy(primary = Color(LocalContext.current.getColor(accent)))
    }

    // Dark icons in the status and navigation bars on a light screen.
    val view = LocalView.current
    SideEffect {
        var context: Context? = view.context
        while (context is ContextWrapper && context !is Activity) context = context.baseContext
        val window = (context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(LocalColors provides colors, content = content)
}
