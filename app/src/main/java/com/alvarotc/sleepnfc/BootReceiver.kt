package com.alvarotc.sleepnfc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.alvarotc.sleepnfc.core.Mode
import com.alvarotc.sleepnfc.guard.GuardEnabler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Suspension persists across reboot; re-applying the stored state is belt and braces. Alarms do not, so they are armed again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as SleepApp
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Notifications do not survive a reboot: put the lock one back, whatever mode we are in.
                app.effects.sync(app.controller.snapshot())
                // No enforcer available (e.g. Shizuku not running after boot): leave persisted state untouched.
                val mode = app.currentMode()
                if (mode == Mode.OWN_ADB) {
                    // No connection at boot: it is made on demand. Only make sure wireless debugging is on.
                    app.ownAdb.enableWirelessDebuggingIfPermitted()
                } else if (mode.ready) {
                    if (mode == Mode.DEVICE_OWNER) app.deviceOwner.protectSelf()
                    app.controller.reapply()
                }
            } catch (_: Exception) {
                // Nothing useful to do from a receiver; the app re-applies on next start.
            }
            // Explicit here so a failure above cannot skip it; the alarm tick runs it again.
            GuardEnabler.ensure(context)
            try {
                // A timed lock whose end passed while the phone was off ends now; otherwise the alarm is armed again.
                app.lockAlarms.tickAndRearm()
            } catch (_: Exception) {
                // The app runs the same tick when it opens.
            } finally {
                pending.finish()
            }
        }
    }
}
