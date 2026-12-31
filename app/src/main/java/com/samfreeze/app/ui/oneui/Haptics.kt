package com.samfreeze.app.ui.oneui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role

/**
 * What a touch should feel like. [samsung] is the number Samsung's own controls
 * use for it, so on One UI the app feels the same as the phone's Settings.
 */
enum class Haptic(internal val samsung: Int?) {
    SWITCH_ON(27),
    SWITCH_OFF(27),
    /** Tick boxes, radio buttons, tabs and chips. */
    TICK(41),
    /** Buttons that do something. */
    TAP(41),
    LONG_PRESS(28),
    /** Pulled far enough to refresh. */
    PULL(108),
    DONE(null),
    FAILED(null)
}

/** The feedback a control gives unless it asks for something else. */
internal fun hapticFor(role: Role?): Haptic? = when (role) {
    Role.Checkbox, Role.RadioButton, Role.Tab -> Haptic.TICK
    else -> null
}

/**
 * Plays vibrations through the system, which means they also follow the phone's
 * own touch vibration setting and strength, and need no permission.
 */
class Haptics(private val view: View?, private val enabled: Boolean) {

    /** [always] is for the switch that turns vibrations on: the setting is still off at that moment. */
    fun play(haptic: Haptic, always: Boolean = false) {
        if (view == null || !(enabled || always)) return
        val samsung = haptic.samsung?.let(::samsungConstant)
        // Ports and older versions may not know every one of Samsung's.
        if (samsung == null || !view.performHapticFeedback(samsung)) view.performHapticFeedback(standard(haptic))
    }

    fun switch(on: Boolean) = play(if (on) Haptic.SWITCH_ON else Haptic.SWITCH_OFF)

    private fun standard(haptic: Haptic): Int {
        val sdk = Build.VERSION.SDK_INT
        return when (haptic) {
            Haptic.SWITCH_ON -> if (sdk >= 34) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.CONTEXT_CLICK
            Haptic.SWITCH_OFF -> if (sdk >= 34) HapticFeedbackConstants.TOGGLE_OFF else HapticFeedbackConstants.CLOCK_TICK
            Haptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
            Haptic.TAP, Haptic.PULL -> HapticFeedbackConstants.CONTEXT_CLICK
            Haptic.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
            Haptic.DONE -> if (sdk >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK
            Haptic.FAILED -> if (sdk >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        }
    }

    private companion object {
        /** One UI's lookup from its own numbers to vibrations. Null on any other phone. */
        val lookup by lazy {
            val name = if (Build.VERSION.SDK_INT >= 29) "hidden_semGetVibrationIndex" else "semGetVibrationIndex"
            runCatching {
                HapticFeedbackConstants::class.java.getDeclaredMethod(name, Int::class.javaPrimitiveType)
                    .apply { isAccessible = true }
            }.getOrNull()
        }

        fun samsungConstant(number: Int): Int? =
            runCatching { lookup?.invoke(null, number) as? Int }.getOrNull()?.takeIf { it >= 0 }
    }
}

val LocalHaptics = staticCompositionLocalOf { Haptics(null, false) }

@Composable
fun ProvideHaptics(enabled: Boolean, content: @Composable () -> Unit) {
    val view = LocalView.current
    val haptics = remember(view, enabled) { Haptics(view, enabled) }
    CompositionLocalProvider(LocalHaptics provides haptics, content = content)
}
