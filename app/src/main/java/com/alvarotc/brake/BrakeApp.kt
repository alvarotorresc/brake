package com.alvarotc.brake

import android.app.Application
import rikka.shizuku.Shizuku
import com.alvarotc.brake.adb.AdbEnforcer
import com.alvarotc.brake.adb.OwnAdb
import com.alvarotc.brake.core.LockController
import com.alvarotc.brake.core.Mode
import com.alvarotc.brake.core.ModeEnforcer
import com.alvarotc.brake.core.selectMode

class BrakeApp : Application() {
    val deviceOwner by lazy { DpmEnforcer(this) }
    val shizuku by lazy { ShizukuEnforcer(this) }
    val ownAdb by lazy { OwnAdb(this) }
    val enforcer by lazy { ModeEnforcer(::currentMode, deviceOwner, shizuku, AdbEnforcer(this, ownAdb)) }
    val effects by lazy { SystemEffects(this) }
    val controller by lazy {
        LockController(EffectsStateStore(DataStoreStateStore(this), effects), enforcer, protectedPackages = setOf(packageName))
    }

    val lockAlarms by lazy { LockAlarms(this) { controller } }

    val visibility = AppVisibility()
    val tutorial by lazy { TutorialStore(brakeDataStore) }
    val feedback by lazy { Feedback(this, FeedbackSettingsStore(brakeDataStore), visibility) }

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(visibility)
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
