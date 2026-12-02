package com.alvarotc.sleepnfc.core

/**
 * Lets one action per key through every [cooldownMillis], so one page does not trigger a burst of back presses.
 * Refused calls do not restart the window. Not thread-safe: call it from one thread (the accessibility callbacks).
 */
class BackCooldown(private val cooldownMillis: Long, private val clock: () -> Long) {
    private val lastAt = mutableMapOf<String, Long>()

    /** True when the action for [key] may run now; records the time when it may. */
    fun tryAcquire(key: String): Boolean {
        val now = clock()
        val last = lastAt[key]
        if (last != null && now - last < cooldownMillis) return false
        lastAt[key] = now
        return true
    }
}
