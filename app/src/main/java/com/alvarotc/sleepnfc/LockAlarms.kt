package com.alvarotc.sleepnfc

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.alvarotc.sleepnfc.core.LockController
import com.alvarotc.sleepnfc.core.Outcome
import com.alvarotc.sleepnfc.core.Snapshot
import com.alvarotc.sleepnfc.core.Timeline
import com.alvarotc.sleepnfc.guard.GuardEnabler
import java.time.ZoneId

/**
 * One alarm for everything timed: the end of the lock that is on and the next schedule start.
 * It always lands in [TimedLockReceiver], which asks the controller what to do and arms the next one.
 *
 * Exact alarms use USE_EXACT_ALARM: for an app targeting 33+ that is granted at install and cannot be revoked,
 * which fits an app that is not on Play. If the platform ever says exact alarms are not allowed, an inexact
 * alarm keeps the feature working a little late, and opening the app runs the same tick.
 */
class LockAlarms(private val context: Context, private val controller: () -> LockController) {
    private val alarms get() = context.getSystemService(AlarmManager::class.java)

    private fun pending(): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, TimedLockReceiver::class.java).setAction(TimedLockReceiver.ACTION_TICK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Arms the next wake-up for [snapshot], never earlier than [notBefore] (epoch millis). Cancels it when nothing is pending. */
    fun rearm(snapshot: Snapshot, notBefore: Long = 0L) {
        val now = System.currentTimeMillis()
        val wake = Timeline.nextWake(snapshot, now, ZoneId.systemDefault())
        val pi = pending()
        if (wake == null) {
            alarms.cancel(pi)
            return
        }
        val at = maxOf(wake, notBefore, now + MIN_DELAY)
        if (alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    /**
     * Runs the controller's tick, then arms the next alarm. When enforcement is not available or the unlock changed
     * nothing, the lock stays and the next alarm comes in [RETRY] instead.
     */
    suspend fun tickAndRearm() {
        val failed = try {
            controller().tick() is Outcome.Denied
        } catch (_: Exception) {
            true
        }
        GuardEnabler.ensure(context)
        rearm(controller().snapshot(), notBefore = if (failed) System.currentTimeMillis() + RETRY else 0L)
    }

    private companion object {
        const val MIN_DELAY = 1_000L
        const val RETRY = 5 * 60_000L
    }
}
