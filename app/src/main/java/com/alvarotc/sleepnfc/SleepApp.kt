package com.alvarotc.sleepnfc

import android.app.Application
import rikka.shizuku.Shizuku
import com.alvarotc.sleepnfc.core.LockController
import com.alvarotc.sleepnfc.core.Mode
import com.alvarotc.sleepnfc.core.ModeEnforcer
import com.alvarotc.sleepnfc.core.selectMode

class SleepApp : Application() {
    val deviceOwner by lazy { DpmEnforcer(this) }
    val shizuku by lazy { ShizukuEnforcer(this) }
    val enforcer by lazy { ModeEnforcer(::currentMode, deviceOwner, shizuku) }
    val controller by lazy {
        LockController(DataStoreStateStore(this), enforcer, protectedPackages = setOf(packageName))
    }

    override fun onCreate() {
        super.onCreate()
        // Bind the shell service as soon as Shizuku answers, so a card tap on a cold process finds it ready.
        runCatching { Shizuku.addBinderReceivedListenerSticky { shizuku.warmUp() } }
    }

    fun currentMode(): Mode = selectMode(
        isDeviceOwner = deviceOwner.isDeviceOwner(),
        shizukuInstalled = shizuku.installed(),
        shizukuRunning = shizuku.running(),
        shizukuGranted = shizuku.granted(),
    )
}
