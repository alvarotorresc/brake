package com.alvarotc.sleepnfc

import android.app.Application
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

    fun currentMode(): Mode = selectMode(
        isDeviceOwner = deviceOwner.isDeviceOwner(),
        shizukuInstalled = shizuku.installed(),
        shizukuRunning = shizuku.running(),
        shizukuGranted = shizuku.granted(),
    )
}
