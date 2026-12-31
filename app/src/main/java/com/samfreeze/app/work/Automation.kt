package com.samfreeze.app.work

import android.app.ActivityManager
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.samfreeze.app.R
import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.quickstop.QuickStop
import java.util.concurrent.TimeUnit

/** Clears every app's cache. Without root it does nothing: a background job cannot ask for it. */
class CacheClearWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SamFreezeApp
        if (app.rootShell.checkRoot(8_000)) {
            app.packages.clearAllCaches()
            Notifier.rootWorks(app)
        } else Notifier.rootMissing(app, app.getString(R.string.auto_clean))
        return Result.success()
    }
}

class QuickStopWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SamFreezeApp
        when (QuickStop.run(app)) {
            is QuickStop.Outcome.NoRoot -> Notifier.rootMissing(app, app.getString(R.string.auto_quick_stop))
            is QuickStop.Outcome.Stopped -> Notifier.rootWorks(app)
            is QuickStop.Outcome.EmptyList -> Unit
        }
        return Result.success()
    }
}

/** Installs a new version, if there is one. Waits for another day while the app is on screen. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SamFreezeApp
        val release = app.updater.findUpdate().getOrNull() ?: return Result.success()
        if (!app.rootShell.checkRoot(8_000)) {
            Notifier.updateFailed(app, release.version)
            return Result.success()
        }
        val apk = app.updater.download(release) {}.getOrNull() ?: return Result.success()
        if (isOnScreen()) return Result.success()
        app.preferences.setUpdatingTo(release.version)
        app.updater.install(apk, reopen = false)
        // Still running, so it didn't work.
        app.preferences.setUpdatingTo("")
        Notifier.updateFailed(app, release.version)
        return Result.success()
    }
}

/** Looks once a day for frozen apps that run again. */
class FrozenWatchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        FrozenWatch.check(applicationContext as SamFreezeApp)
        return Result.success()
    }
}

internal fun isOnScreen(): Boolean {
    val process = ActivityManager.RunningAppProcessInfo()
    ActivityManager.getMyMemoryState(process)
    return process.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
}

/** Turns the scheduled jobs on and off. */
object Automation {

    /** 0 minutes switches the schedule off. */
    fun scheduleCacheClear(context: Context, minutes: Int) =
        schedule(context, "samfreeze_auto_clear_cache", CacheClearWorker::class.java, minutes)

    fun scheduleQuickStop(context: Context, minutes: Int) =
        schedule(context, "samfreeze_auto_quick_stop", QuickStopWorker::class.java, minutes)

    /** Always on. Asking again leaves the schedule as it is. */
    fun scheduleFrozenWatch(context: Context) =
        schedule(context, "samfreeze_frozen_watch", FrozenWatchWorker::class.java, 24 * 60, keep = true)

    /** Once a day, over Wi-Fi only. */
    fun scheduleUpdates(context: Context, on: Boolean) = schedule(
        context, "samfreeze_auto_update", UpdateWorker::class.java, if (on) 24 * 60 else 0,
        Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()
    )

    private fun schedule(
        context: Context, name: String, worker: Class<out CoroutineWorker>, minutes: Int,
        constraints: Constraints = Constraints.NONE, keep: Boolean = false
    ) {
        val manager = WorkManager.getInstance(context)
        if (minutes <= 0) {
            manager.cancelUniqueWork(name)
            return
        }
        val every = minutes.toLong()
        // The initial delay stops a new schedule from running the moment it is set.
        val request = PeriodicWorkRequest.Builder(worker, every, TimeUnit.MINUTES)
            .setInitialDelay(every, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        val existing = if (keep) ExistingPeriodicWorkPolicy.KEEP else ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
        manager.enqueueUniquePeriodicWork(name, existing, request)
    }
}
