package com.alvarotc.sleepnfc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Suspension persists across reboot; re-applying the stored state is belt and braces. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as SleepApp
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app.enforcer.isDeviceOwner()) {
                    app.enforcer.protectSelf()
                    app.controller.reapply()
                }
            } catch (_: Exception) {
                // Nothing useful to do from a receiver; the app re-applies on next start.
            } finally {
                pending.finish()
            }
        }
    }
}
