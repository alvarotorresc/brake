package com.alvarotc.brake.core

import com.alvarotc.brake.R

enum class Mode(val ready: Boolean) {
    DEVICE_OWNER(true),
    OWN_ADB(true),
    SHIZUKU(true),
    SHIZUKU_NEEDS_PERMISSION(false),
    SHIZUKU_NOT_RUNNING(false),
    SHIZUKU_NOT_INSTALLED(false),
}

open class EnforcerUnavailableException(val text: UiText) : IllegalStateException() {
    constructor(message: String) : this(UiText.Raw(message))

    override val message: String get() = (text as? UiText.Raw)?.value ?: "unavailable"
}

/** Pure enforcer selection: device owner, then own ADB (paired), else Shizuku if installed, running and granted. */
fun selectMode(
    isDeviceOwner: Boolean,
    shizukuInstalled: Boolean,
    shizukuRunning: Boolean,
    shizukuGranted: Boolean,
    ownAdbPaired: Boolean = false,
): Mode = when {
    isDeviceOwner -> Mode.DEVICE_OWNER
    ownAdbPaired -> Mode.OWN_ADB
    !shizukuRunning && !shizukuInstalled -> Mode.SHIZUKU_NOT_INSTALLED
    !shizukuRunning -> Mode.SHIZUKU_NOT_RUNNING
    !shizukuGranted -> Mode.SHIZUKU_NEEDS_PERMISSION
    else -> Mode.SHIZUKU
}

/** Routes each call to the enforcer of the current mode; throws if none is usable (state stays untouched). */
class ModeEnforcer(
    private val mode: () -> Mode,
    private val deviceOwner: Enforcer,
    private val shizuku: Enforcer,
    private val ownAdb: Enforcer = shizuku,
) : Enforcer {
    private fun current(): Enforcer = when (val m = mode()) {
        Mode.DEVICE_OWNER -> deviceOwner
        Mode.OWN_ADB -> ownAdb
        Mode.SHIZUKU -> shizuku
        else -> throw EnforcerUnavailableException(
            when (m) {
                Mode.SHIZUKU_NOT_RUNNING -> uiText(R.string.mode_shizuku_not_running)
                Mode.SHIZUKU_NEEDS_PERMISSION -> uiText(R.string.mode_shizuku_no_permission)
                else -> uiText(R.string.mode_none_available)
            },
        )
    }

    override fun setLocked(locked: Boolean, packages: Set<String>) = current().setLocked(locked, packages)
    override fun setHardening(enabled: Boolean) = current().setHardening(enabled)
    override fun release() = current().release()
}

/** Interprets the output of `pm suspend|unsuspend`. */
object PmOutput {
    private val errorMarkers = listOf("failure", "exception", "error", "unknown package", "not installed")
    private val state = Regex("suspended state:\\s*(true|false)")

    private val enabledState = Regex("new state:\\s*([a-z-]+)")

    /** `pm disable-user` prints "new state: disabled-user", `pm enable` prints "new state: enabled". */
    fun enabledSucceeded(exitCode: Int, output: String, enabled: Boolean): Boolean {
        if (exitCode != 0) return false
        val text = output.lowercase()
        if (errorMarkers.any { it in text }) return false
        val reported = enabledState.find(text)?.groupValues?.get(1) ?: return true
        return reported == if (enabled) "enabled" else "disabled-user"
    }

    fun succeeded(exitCode: Int, output: String, suspended: Boolean): Boolean {
        if (exitCode != 0) return false
        val text = output.lowercase()
        if (errorMarkers.any { it in text }) return false
        val reported = state.find(text)?.groupValues?.get(1) ?: return true
        return reported == suspended.toString()
    }
}
