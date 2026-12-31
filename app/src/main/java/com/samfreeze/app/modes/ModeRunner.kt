package com.samfreeze.app.modes

import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.data.PackageRepository.OpResult
import com.samfreeze.app.model.AppState
import com.samfreeze.app.model.HistoryAction
import com.samfreeze.app.model.Mode

/** Switches a mode from outside the app's own screens. Shared by the schedule and the quick panel button. */
object ModeRunner {

    data class Outcome(val changed: Int, val failed: Int)

    /** The state of each app in [mode] that is still installed. */
    private fun states(app: SamFreezeApp, mode: Mode): Map<String, AppState> =
        mode.packages.associateWith { app.packages.resolveState(it) }.filterValues { it != AppState.UNKNOWN }

    /** A mode counts as on while every app in it is frozen. */
    fun isOn(app: SamFreezeApp, mode: Mode): Boolean =
        states(app, mode).values.let { all -> all.isNotEmpty() && all.all { it == AppState.FROZEN } }

    /** Null when root isn't available. */
    suspend fun set(app: SamFreezeApp, mode: Mode, freeze: Boolean): Outcome? {
        val wanted = if (freeze) AppState.FROZEN else AppState.ACTIVE
        val targets = states(app, mode).filterValues { it != wanted }.keys
        if (targets.isEmpty()) return Outcome(0, 0)
        if (!app.rootShell.checkRoot(8_000)) return null
        val changed = targets.filter {
            (if (freeze) app.packages.freeze(it) else app.packages.unfreeze(it)) is OpResult.Success
        }
        app.preferences.addHistory(if (freeze) HistoryAction.FREEZE else HistoryAction.UNFREEZE, changed, mode.name)
        app.changedOutside.tryEmit(Unit)
        return Outcome(changed.size, targets.size - changed.size)
    }
}
