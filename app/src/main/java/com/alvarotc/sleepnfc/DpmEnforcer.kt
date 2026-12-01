package com.alvarotc.sleepnfc

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.UserManager
import com.alvarotc.sleepnfc.core.Enforcer

/** Device Owner enforcement. Every call requires this app to be the device owner. */
class DpmEnforcer(context: Context) : Enforcer {
    private val appContext = context.applicationContext
    private val dpm = appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val admin = ComponentName(appContext, AdminReceiver::class.java)
    private val self = appContext.packageName

    fun isDeviceOwner(): Boolean = dpm.isDeviceOwnerApp(self)

    /** D20: no "Clear storage" / "Force stop" for this app. Idempotent. */
    fun protectSelf() {
        dpm.setUserControlDisabledPackages(admin, listOf(self))
    }

    override fun setLocked(locked: Boolean, packages: Set<String>): List<String> {
        val failed = dpm.setPackagesSuspended(admin, packages.toTypedArray(), locked).toList()
        if (locked) {
            dpm.addUserRestriction(admin, UserManager.DISALLOW_INSTALL_APPS)
        } else {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_APPS)
        }
        return failed
    }

    override fun setHardening(enabled: Boolean) {
        dpm.setUninstallBlocked(admin, self, enabled)
        for (restriction in HARDENING_RESTRICTIONS) {
            if (enabled) dpm.addUserRestriction(admin, restriction) else dpm.clearUserRestriction(admin, restriction)
        }
    }

    override fun release() {
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_APPS)
        setHardening(false)
        dpm.setUserControlDisabledPackages(admin, emptyList())
        dpm.clearDeviceOwnerApp(self)
    }

    private companion object {
        val HARDENING_RESTRICTIONS = listOf(
            UserManager.DISALLOW_UNINSTALL_APPS,
            UserManager.DISALLOW_SAFE_BOOT,
            UserManager.DISALLOW_DEBUGGING_FEATURES,
            UserManager.DISALLOW_FACTORY_RESET,
        )
    }
}
