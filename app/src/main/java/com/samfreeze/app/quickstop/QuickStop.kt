package com.samfreeze.app.quickstop

import android.content.Context
import android.widget.Toast
import com.samfreeze.app.R
import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.model.HistoryAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Stops everything on the Quick stop list. Shared by the widget, the tile and the schedule. */
object QuickStop {

    sealed class Outcome {
        object NoRoot : Outcome()
        object EmptyList : Outcome()
        data class Stopped(val count: Int) : Outcome()
    }

    suspend fun run(app: SamFreezeApp): Outcome {
        val targets = app.preferences.quickStopListNow()
        if (targets.isEmpty()) return Outcome.EmptyList
        if (!app.rootShell.checkRoot(8_000)) return Outcome.NoRoot
        val stopped = app.packages.forceStop(targets)
        app.preferences.addHistory(HistoryAction.FORCE_STOP, stopped, app.getString(R.string.quick_stop))
        return Outcome.Stopped(stopped.size)
    }

    fun message(context: Context, outcome: Outcome): String = when (outcome) {
        Outcome.NoRoot -> context.getString(R.string.no_root_short)
        Outcome.EmptyList -> context.getString(R.string.quick_stop_empty_toast)
        is Outcome.Stopped ->
            context.resources.getQuantityString(R.plurals.apps_stopped, outcome.count, outcome.count)
    }

    suspend fun runWithToast(app: SamFreezeApp) {
        val text = message(app, run(app))
        withContext(Dispatchers.Main) { Toast.makeText(app, text, Toast.LENGTH_SHORT).show() }
    }
}
