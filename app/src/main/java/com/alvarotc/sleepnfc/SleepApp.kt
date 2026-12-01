package com.alvarotc.sleepnfc

import android.app.Application
import com.alvarotc.sleepnfc.core.LockController

class SleepApp : Application() {
    val enforcer by lazy { DpmEnforcer(this) }
    val controller by lazy {
        LockController(DataStoreStateStore(this), enforcer, protectedPackages = setOf(packageName))
    }
}
