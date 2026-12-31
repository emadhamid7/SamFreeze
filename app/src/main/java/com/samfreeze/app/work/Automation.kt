package com.samfreeze.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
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

/** Turns the two scheduled jobs on and off. */
object Automation {

    /** 0 minutes switches the schedule off. */
    fun scheduleCacheClear(context: Context, minutes: Int) =
        schedule(context, "samfreeze_auto_clear_cache", CacheClearWorker::class.java, minutes)

    fun scheduleQuickStop(context: Context, minutes: Int) =
        schedule(context, "samfreeze_auto_quick_stop", QuickStopWorker::class.java, minutes)

    private fun schedule(context: Context, name: String, worker: Class<out CoroutineWorker>, minutes: Int) {
        val manager = WorkManager.getInstance(context)
        if (minutes <= 0) {
            manager.cancelUniqueWork(name)
            return
        }
        val every = minutes.toLong()
        // The initial delay stops a new schedule from running the moment it is set.
        val request = PeriodicWorkRequest.Builder(worker, every, TimeUnit.MINUTES)
            .setInitialDelay(every, TimeUnit.MINUTES)
            .build()
        manager.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }
}
