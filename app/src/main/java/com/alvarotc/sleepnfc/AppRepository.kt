package com.alvarotc.sleepnfc

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.telecom.TelecomManager
import com.alvarotc.sleepnfc.core.AppFilter

data class AppEntry(val packageName: String, val label: String)

/**
 * Every app with a launcher activity (system apps included), except SleepNFC, Settings,
 * the dialer and the default home app.
 */
object AppRepository {
    fun blockableApps(context: Context): List<AppEntry> {
        val pm = context.packageManager
        fun resolve(intent: Intent) = pm.resolveActivity(intent, 0)?.activityInfo?.packageName
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = pm.queryIntentActivities(launcher, 0).map { it.activityInfo.applicationInfo }.distinctBy { it.packageName }
        val labels = infos.associate { it.packageName to it.loadLabel(pm).toString() }
        return AppFilter.blockable(
            launcherPackages = infos.map { it.packageName },
            self = context.packageName,
            settings = resolve(Intent(Settings.ACTION_SETTINGS)),
            dialers = listOf(
                context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage,
                resolve(Intent(Intent.ACTION_DIAL)),
            ),
            homes = listOf(resolve(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))),
        ).map { AppEntry(it, labels.getValue(it)) }.sortedBy { it.label.lowercase() }
    }
}
