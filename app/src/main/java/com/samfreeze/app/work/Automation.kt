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
import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.quickstop.QuickStop
import java.util.concurrent.TimeUnit

/** Clears every app's cache. Without root it does nothing: a background job cannot ask for it. */
class CacheClearWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SamFreezeApp
        if (app.rootShell.checkRoot(8_000)) app.packages.clearAllCaches()
        return Result.success()
    }
}

class QuickStopWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        QuickStop.run(applicationContext as SamFreezeApp)
        return Result.success()
    }
}

/** Installs a new version, if there is one. Waits for another day while the app is on screen. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SamFreezeApp
        val release = app.updater.findUpdate().getOrNull() ?: return Result.success()
        if (!app.rootShell.checkRoot(8_000)) return Result.success()
        val apk = app.updater.download(release) {}.getOrNull() ?: return Result.success()
        if (!isOnScreen()) app.updater.install(apk, reopen = false)
        return Result.success()
    }

    private fun isOnScreen(): Boolean {
        val process = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(process)
        return process.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
    }
}

/** Turns the scheduled jobs on and off. */
object Automation {

    /** 0 minutes switches the schedule off. */
    fun scheduleCacheClear(context: Context, minutes: Int) =
        schedule(context, "samfreeze_auto_clear_cache", CacheClearWorker::class.java, minutes)

    fun scheduleQuickStop(context: Context, minutes: Int) =
        schedule(context, "samfreeze_auto_quick_stop", QuickStopWorker::class.java, minutes)

    /** Once a day, over Wi-Fi only. */
    fun scheduleUpdates(context: Context, on: Boolean) = schedule(
        context, "samfreeze_auto_update", UpdateWorker::class.java, if (on) 24 * 60 else 0,
        Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()
    )

    private fun schedule(
        context: Context, name: String, worker: Class<out CoroutineWorker>, minutes: Int,
        constraints: Constraints = Constraints.NONE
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
        manager.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }
}
