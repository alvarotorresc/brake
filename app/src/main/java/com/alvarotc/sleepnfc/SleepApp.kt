package com.alvarotc.sleepnfc

import android.app.Application
import rikka.shizuku.Shizuku
import com.alvarotc.sleepnfc.adb.AdbEnforcer
import com.alvarotc.sleepnfc.adb.OwnAdb
import com.alvarotc.sleepnfc.core.LockController
import com.alvarotc.sleepnfc.core.Mode
import com.alvarotc.sleepnfc.core.ModeEnforcer
import com.alvarotc.sleepnfc.core.selectMode

class SleepApp : Application() {
    val deviceOwner by lazy { DpmEnforcer(this) }
    val shizuku by lazy { ShizukuEnforcer(this) }
    val ownAdb by lazy { OwnAdb(this) }
    val enforcer by lazy { ModeEnforcer(::currentMode, deviceOwner, shizuku, AdbEnforcer(this, ownAdb)) }
    val effects by lazy { SystemEffects(this) }
    val controller by lazy {
        LockController(EffectsStateStore(DataStoreStateStore(this), effects), enforcer, protectedPackages = setOf(packageName))
    }

    val lockAlarms by lazy { LockAlarms(this) { controller } }

    override fun onCreate() {
        super.onCreate()
        // Bind the shell service as soon as Shizuku answers, so a card tap on a cold process finds it ready.
        runCatching { Shizuku.addBinderReceivedListenerSticky { shizuku.warmUp() } }
    }

    fun currentMode(): Mode = selectMode(
        isDeviceOwner = deviceOwner.isDeviceOwner(),
        ownAdbPaired = ownAdb.isPaired(),
        shizukuInstalled = shizuku.installed(),
        shizukuRunning = shizuku.running(),
        shizukuGranted = shizuku.granted(),
    )
}
