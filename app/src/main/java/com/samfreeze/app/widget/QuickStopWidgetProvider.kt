package com.samfreeze.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.samfreeze.app.R
import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.quickstop.QuickStop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** One-tap Quick stop on the home screen. */
class QuickStopWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val tap = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, QuickStopReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val views = RemoteViews(context.packageName, R.layout.widget_quick_stop)
        views.setOnClickPendingIntent(R.id.widget_root, tap)
        appWidgetManager.updateAppWidget(appWidgetIds, views)
    }
}

/**
 * Does the work for the widget. Kept apart from the provider because a
 * provider has to be exported, and other apps must not be able to trigger
 * a root command.
 */
class QuickStopReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as SamFreezeApp
        val pending = goAsync()
        val work = app.scope.launch { QuickStop.runWithToast(app) }
        app.scope.launch {
            // A broadcast has to be over within 10 seconds. A long list keeps
            // running in the app's own scope after that.
            withTimeoutOrNull(9_000) { work.join() }
            pending.finish()
        }
    }
}
