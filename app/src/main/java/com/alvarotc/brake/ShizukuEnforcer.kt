package com.alvarotc.brake

import android.content.ComponentName
import android.content.Context
import android.os.IBinder
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.RemoteException
import com.alvarotc.brake.core.Enforcer
import com.alvarotc.brake.R
import com.alvarotc.brake.core.EnforcerUnavailableException
import com.alvarotc.brake.core.uiText
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Shizuku mode: suspends via `pm suspend` in a shell-uid user service. Blocking: call off the main thread.
 * Weaker than device owner (bypassable via adb); no hardening, no install restriction (Play Store is suspended instead).
 */
class ShizukuEnforcer(private val context: Context) : Enforcer {
    @Volatile private var service: IUserService? = null
    @Volatile private var latch: CountDownLatch? = null

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(context.packageName, ShellService::class.java.name))
            .processNameSuffix("shell")
            .daemon(false)
            .version(1)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            service = IUserService.Stub.asInterface(binder)
            latch?.countDown()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
        }
    }

    fun installed(): Boolean = try {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    private fun playStoreInstalled(): Boolean = try {
        context.packageManager.getPackageInfo(PLAY_STORE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    fun running(): Boolean = try {
        Shizuku.pingBinder()
    } catch (e: Exception) {
        false
    }

    fun granted(): Boolean = try {
        running() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (e: Exception) {
        false
    }

    /** Starts binding the user service without waiting. No-op unless Shizuku is running and granted. */
    @Synchronized
    fun warmUp() {
        if (service != null || !granted()) return
        runCatching { Shizuku.bindUserService(args, connection) }
    }

    @Synchronized
    private fun connect(): IUserService {
        service?.takeIf { it.asBinder().pingBinder() }?.let { return it }
        service = null
        val l = CountDownLatch(1)
        latch = l
        try {
            Shizuku.bindUserService(args, connection)
        } catch (e: Exception) {
            throw EnforcerUnavailableException(uiText(R.string.shizuku_cannot_reach, e.message.orEmpty()))
        }
        if (!l.await(CONNECT_TIMEOUT_S, TimeUnit.SECONDS)) {
            throw EnforcerUnavailableException(uiText(R.string.shizuku_start_timeout))
        }
        return service ?: throw EnforcerUnavailableException(uiText(R.string.shizuku_disconnected))
    }

    override fun setLocked(locked: Boolean, packages: Set<String>): List<String> {
        return try {
            val svc = connect()
            val failed = svc.setSuspended(packages.toTypedArray(), locked).toList().toMutableList()
            // D19 substitute: disable the Play Store while locked (suspend is refused on Android 17).
            if (playStoreInstalled()) failed += svc.setEnabled(arrayOf(PLAY_STORE), !locked)
            failed.sorted()
        } catch (e: RemoteException) {
            service = null
            throw EnforcerUnavailableException(uiText(R.string.shizuku_connection_lost, e.message.orEmpty()))
        }
    }

    override fun setHardening(enabled: Boolean) = Unit

    override fun release() = Unit

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val PLAY_STORE = "com.android.vending"
        private const val CONNECT_TIMEOUT_S = 8L
    }
}
