package com.samfreeze.app.modes

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.work.FrozenWatch
import com.samfreeze.app.work.Notifier
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps one alarm set for the next change that any mode's schedule makes.
 *
 * The time up to which changes have been carried out is remembered. Whatever
 * came due since then is caught up on, for example after the phone was off.
 */
object ModeScheduler {

    private val lock = Mutex()

    /** Carries out what is due, then sets the next alarm. Safe to call at any time. */
    suspend fun sync(app: SamFreezeApp) = lock.withLock {
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val since = app.preferences.modesCheckedAt()
            var done = true
            // After the clock was set back, or on the very first run, there is nothing to catch up on.
            if (since in 1 until now) for (mode in app.preferences.modesNow()) {
                val event = mode.schedule?.latestDue(local(since), local(now)) ?: continue
                val outcome = ModeRunner.set(app, mode, event.freeze)
                when {
                    outcome == null -> {
                        done = false
                        Notifier.rootMissing(app, mode.name)
                    }
                    outcome.failed > 0 -> Notifier.modeFailed(app, mode.name, outcome.failed)
                    outcome.changed > 0 -> Notifier.rootWorks(app)
                }
            }
            // Without root the changes stay due, for the next time this runs.
            if (done) app.preferences.setModesCheckedAt(now)
            setAlarm(app)
        }
    }

    /** After a mode was edited: only looks ahead, so a time that has passed today waits for its next turn. */
    suspend fun reschedule(app: SamFreezeApp) = lock.withLock {
        withContext(Dispatchers.IO) {
            app.preferences.setModesCheckedAt(System.currentTimeMillis())
            setAlarm(app)
        }
    }

    private fun local(millis: Long): LocalDateTime =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())

    private suspend fun setAlarm(app: SamFreezeApp) {
        val alarms = app.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            app, 0, Intent(app, ModeAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val now = LocalDateTime.now()
        val next = app.preferences.modesNow().mapNotNull { it.schedule?.next(now)?.time }.minOrNull()
        if (next == null) {
            alarms.cancel(intent)
            return
        }
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val exact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
        if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }
}

/** The alarm itself, and everything that makes Android forget it: a restart, an update, or a new time zone. */
class ModeAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as SamFreezeApp
        // The phone is likely asleep. This keeps it awake until the apps are done.
        val awake = app.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SamFreeze:modes")
        awake.acquire(3 * 60_000L)
        val pending = goAsync()
        val work = app.scope.launch {
            try {
                ModeScheduler.sync(app)
                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED -> FrozenWatch.check(app)
                    Intent.ACTION_MY_PACKAGE_REPLACED -> {
                        val version = app.preferences.updatingTo()
                        app.preferences.setUpdatingTo("")
                        if (version.isNotEmpty() && version == app.updater.currentVersion) Notifier.updateInstalled(app, version)
                    }
                }
            } finally {
                if (awake.isHeld) awake.release()
            }
        }
        app.scope.launch {
            withTimeoutOrNull(9_000) { work.join() }
            pending.finish()
        }
    }
}
