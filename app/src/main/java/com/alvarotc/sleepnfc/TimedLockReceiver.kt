package com.alvarotc.sleepnfc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The timed-lock alarm, and the clock changes that make its time wrong (time set, time zone). */
class TimedLockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        val app = context.applicationContext as SleepApp
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.lockAlarms.tickAndRearm()
            } catch (_: Exception) {
                // The app runs the same tick when it opens.
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_TICK = "com.alvarotc.sleepnfc.action.TICK"
        private val ACTIONS = setOf(ACTION_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)
    }
}
