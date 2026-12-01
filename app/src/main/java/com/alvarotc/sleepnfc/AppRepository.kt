package com.alvarotc.sleepnfc

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.provider.Settings
import android.telecom.TelecomManager

data class AppEntry(val packageName: String, val label: String)

/** Launchable, user-installed apps only. Excludes system apps, the dialer, Settings and this app (D18). */
object AppRepository {
    fun blockableApps(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val excluded = buildSet {
            add(context.packageName)
            context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let(::add)
            pm.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)?.activityInfo?.packageName?.let(::add)
        }
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 && it.packageName !in excluded }
            .map { AppEntry(it.packageName, it.loadLabel(pm).toString()) }
            .sortedBy { it.label.lowercase() }
    }
}
