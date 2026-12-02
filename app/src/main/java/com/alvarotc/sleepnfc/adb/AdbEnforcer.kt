package com.alvarotc.sleepnfc.adb

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.alvarotc.sleepnfc.core.AdbOutcome
import com.alvarotc.sleepnfc.core.AdbUnavailableException
import com.alvarotc.sleepnfc.core.Enforcer
import com.alvarotc.sleepnfc.core.PmBatch
import com.alvarotc.sleepnfc.core.PmCommands
import com.alvarotc.sleepnfc.core.ShellResult
import java.io.IOException

/**
 * Own-connection mode: `pm suspend|unsuspend` and Play Store disable/enable over our TLS ADB connection (shell uid,
 * same effect as the Shizuku enforcer). Connects on demand before every call; a failed connection throws, so the
 * lock state stays untouched. Blocking: call off the main thread.
 */
class AdbEnforcer(private val context: Context, private val adb: OwnAdb) : Enforcer {
    override fun setLocked(locked: Boolean, packages: Set<String>): List<String> {
        Log.i(TAG, "setLocked($locked) for ${packages.size} packages")
        connect(unlocking = !locked)
        val failed = suspend(packages, locked).toMutableList()
        // Same install-block substitute as Shizuku mode: Play Store off while locked.
        if (playStoreInstalled()) failed += enable(PLAY_STORE, !locked)
        return failed.distinct().sorted().also { Log.i(TAG, "setLocked($locked) failed=${it.size}") }
    }

    override fun setHardening(enabled: Boolean) = Unit
    override fun release() = Unit

    private fun connect(unlocking: Boolean) {
        val outcome = adb.ensureConnected()
        if (outcome != AdbOutcome.Connected) throw AdbUnavailableException(outcome, unlocking)
    }

    /** Runs [command]; on a broken connection reconnects once and retries (pm calls are idempotent). */
    private fun run(command: String, unlocking: Boolean): ShellResult {
        try {
            return logged(ShellResult.parse(adb.exec(command)))
        } catch (e: IOException) {
            Log.w(TAG, "Shell call failed, reconnecting", e)
            adb.disconnect()
            connect(unlocking)
            return try {
                logged(ShellResult.parse(adb.exec(command)))
            } catch (e2: IOException) {
                Log.w(TAG, "Shell call failed after reconnecting", e2)
                throw AdbUnavailableException(AdbOutcome.Failed("connection lost"), unlocking)
            }
        }
    }

    /** pm output holds only package names and states, never secrets. */
    private fun logged(r: ShellResult): ShellResult {
        if (r.code != 0) Log.w(TAG, "pm exited ${r.code}: ${r.output.take(500)}")
        return r
    }

    private fun suspend(packages: Set<String>, suspended: Boolean): List<String> {
        val built = PmCommands.suspend(packages, suspended)
        val failed = built.rejected.toMutableList()
        val command = built.command ?: return failed
        val ok = PmBatch.suspendedOk(run(command, !suspended), built.packages, suspended)
        // Whatever the batch did not confirm is retried alone, so one bad package cannot hide the rest.
        for (pkg in built.packages - ok) {
            val single = PmCommands.suspend(listOf(pkg), suspended).command ?: continue
            if (pkg !in PmBatch.suspendedOk(run(single, !suspended), listOf(pkg), suspended)) failed += pkg
        }
        return failed
    }

    private fun enable(pkg: String, enabled: Boolean): List<String> {
        val command = PmCommands.enabled(listOf(pkg), enabled).command ?: return listOf(pkg)
        return if (pkg in PmBatch.enabledOk(run(command, enabled), listOf(pkg), enabled)) emptyList() else listOf(pkg)
    }

    private fun playStoreInstalled(): Boolean = try {
        context.packageManager.getPackageInfo(PLAY_STORE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    companion object {
        const val PLAY_STORE = "com.android.vending"
        private const val TAG = "SleepAdb"
    }
}
