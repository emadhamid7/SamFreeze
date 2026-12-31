package com.samfreeze.app.work

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.samfreeze.app.R
import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.ui.MainActivity
import com.samfreeze.app.ui.TAB_APPS
import kotlinx.coroutines.flow.first

/** Tells about things that happened while nobody was looking. What went as planned is left to History. */
object Notifier {

    private const val TASKS = "tasks"
    private const val CAME_BACK = "came_back"

    private const val ID_ROOT = 1
    private const val ID_UPDATE = 2
    private const val ID_CAME_BACK = 3
    private const val ID_MODE = 4

    private const val ROOT_KEY = "root"

    fun isAllowed(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    /** Said once, not on every run, until root has worked again. */
    suspend fun rootMissing(app: SamFreezeApp, task: String) = once(app, ROOT_KEY) {
        show(app, ID_ROOT, TASKS, app.getString(R.string.notify_root_title), app.getString(R.string.notify_root_body, task))
    }

    suspend fun rootWorks(app: SamFreezeApp) {
        app.preferences.changeNotified { it - ROOT_KEY }
        cancel(app, ID_ROOT)
    }

    suspend fun modeFailed(app: SamFreezeApp, mode: String, failed: Int) {
        show(
            app, ID_MODE, TASKS, app.getString(R.string.notify_mode_title, mode),
            app.resources.getQuantityString(R.plurals.notify_mode_body, failed, failed)
        )
    }

    suspend fun updateInstalled(app: SamFreezeApp, version: String) {
        show(app, ID_UPDATE, TASKS, app.getString(R.string.notify_updated_title), app.getString(R.string.version_n, version))
    }

    suspend fun updateFailed(app: SamFreezeApp, version: String) = once(app, "update:$version") {
        show(
            app, ID_UPDATE, TASKS, app.getString(R.string.notify_update_failed_title, version),
            app.getString(R.string.notify_update_failed_body)
        )
    }

    /** Returns whether it was shown. */
    suspend fun cameBack(app: SamFreezeApp, labels: List<String>): Boolean = show(
        app, ID_CAME_BACK, CAME_BACK,
        app.resources.getQuantityString(R.plurals.came_back_title, labels.size, labels.size),
        labels.joinToString(", ")
    )

    fun clearCameBack(context: Context) = cancel(context, ID_CAME_BACK)

    private suspend fun once(app: SamFreezeApp, key: String, show: suspend () -> Boolean) {
        if (key in app.preferences.notifiedNow()) return
        if (show()) app.preferences.changeNotified { it + key }
    }

    private suspend fun show(app: SamFreezeApp, id: Int, channel: String, title: String, text: String): Boolean {
        if (!app.preferences.settings.first().notify || !isAllowed(app)) return false
        val manager = app.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                channel, app.getString(if (channel == TASKS) R.string.channel_tasks else R.string.channel_came_back),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        val open = PendingIntent.getActivity(
            app, id,
            Intent(app, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(MainActivity.EXTRA_TAB, TAB_APPS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return runCatching {
            manager.notify(
                id,
                Notification.Builder(app, channel)
                    .setSmallIcon(R.drawable.ic_tile_mode)
                    .setColor(0xFF387AFF.toInt())
                    .setContentTitle(title)
                    .setContentText(text)
                    .setStyle(Notification.BigTextStyle().bigText(text))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build()
            )
        }.isSuccess
    }

    private fun cancel(context: Context, id: Int) =
        context.getSystemService(NotificationManager::class.java).cancel(id)
}
