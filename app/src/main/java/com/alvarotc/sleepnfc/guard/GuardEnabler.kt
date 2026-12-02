package com.alvarotc.sleepnfc.guard

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.util.Log
import com.alvarotc.sleepnfc.DataStoreStateStore
import com.alvarotc.sleepnfc.core.AccessibilityList
import com.alvarotc.sleepnfc.core.GuardRules

/** Turns the accessibility service on through WRITE_SECURE_SETTINGS, when there is something for it to block. */
object GuardEnabler {
    private const val TAG = "GuardEnabler"

    /** True when the service is enabled afterwards. False when not needed or when the permission is missing; never throws. */
    suspend fun ensure(context: Context): Boolean = try {
        val app = context.applicationContext
        if (GuardRules.couldBeActive(DataStoreStateStore(app).load())) enable(app) else false
    } catch (e: Exception) {
        Log.w(TAG, "Could not enable the guard service", e)
        false
    }

    /** Turns the service on whether or not there is anything to block yet. False when the permission is missing. */
    fun turnOn(context: Context): Boolean = try {
        enable(context.applicationContext)
    } catch (e: Exception) {
        Log.w(TAG, "Could not turn on the guard service", e)
        false
    }

    fun isEnabled(context: Context): Boolean = AccessibilityList.contains(
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
        ComponentName(context, GuardService::class.java).flattenToString(),
    )

    private fun enable(context: Context): Boolean {
        val resolver = context.contentResolver
        val component = ComponentName(context, GuardService::class.java).flattenToString()
        val updated = AccessibilityList.withService(Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), component)
        if (updated != null) Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, updated)
        if (Settings.Secure.getInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) != 1) {
            Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        }
        return true
    }
}
