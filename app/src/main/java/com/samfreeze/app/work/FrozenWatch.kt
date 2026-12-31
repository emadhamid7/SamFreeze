package com.samfreeze.app.work

import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.model.AppState
import com.samfreeze.app.model.HistoryAction
import kotlinx.coroutines.flow.first

/**
 * Notices when an app that was frozen here runs again without being unfrozen
 * here, which a system update or a new ROM can cause.
 */
object FrozenWatch {

    /** The first time, works out what was frozen before this list was kept. */
    suspend fun prepare(app: SamFreezeApp) {
        if (app.preferences.keepFrozenNow() != null) return
        val frozen = app.packages.disabledByUser().toMutableSet()
        app.preferences.history.first().asReversed().forEach { entry ->
            when (entry.action) {
                HistoryAction.FREEZE -> frozen += entry.packages
                HistoryAction.UNFREEZE, HistoryAction.UNINSTALL -> frozen -= entry.packages.toSet()
                else -> Unit
            }
        }
        app.preferences.startKeepFrozen(frozen)
    }

    /** Needs no root. While the app is on screen it shows this itself. */
    suspend fun check(app: SamFreezeApp) {
        prepare(app)
        val back = app.preferences.keepFrozenNow().orEmpty().filter { app.packages.resolveState(it) == AppState.ACTIVE }
        if (back.isEmpty()) Notifier.clearCameBack(app)
        // One that was frozen again may be told about again.
        val keys = back.map { "back:$it" }.toSet()
        app.preferences.changeNotified { told -> told.filter { !it.startsWith("back:") || it in keys }.toSet() }
        if (isOnScreen() || app.preferences.notifiedNow().containsAll(keys)) return
        if (Notifier.cameBack(app, back.map { app.packages.labelOf(it) }.sorted())) app.preferences.changeNotified { it + keys }
    }
}
