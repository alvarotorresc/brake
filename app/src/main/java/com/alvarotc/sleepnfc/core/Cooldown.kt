package com.alvarotc.sleepnfc.core

/** Lets an action through at most once per [intervalMillis] for each key. */
class Cooldown(private val intervalMillis: Long, private val clock: () -> Long = System::currentTimeMillis) {
    private val last = HashMap<String, Long>()

    /** True and starts the wait, or false while the key is still cooling down. */
    fun tryAcquire(key: String): Boolean {
        val now = clock()
        val before = last[key]
        if (before != null && now - before < intervalMillis) return false
        last[key] = now
        return true
    }
}
