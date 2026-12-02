package com.alvarotc.sleepnfc.core

/**
 * Decides whether a card tap is processed. The same physical tap can arrive twice (the launching NDEF intent and the
 * in-app reader mode), which would lock and immediately unlock. A tap is rejected while another is being processed and
 * for [windowMs] after the previous one finished.
 */
class TapGate(private val now: () -> Long, private val windowMs: Long = 3_000L) {
    private var busy = false
    private var finishedAt: Long? = null

    /** True if the tap must be processed; the caller then has to call [finish] when done. */
    @Synchronized fun tryStart(): Boolean {
        if (busy) return false
        val last = finishedAt
        if (last != null && now() - last < windowMs) return false
        busy = true
        return true
    }

    @Synchronized fun finish() {
        busy = false
        finishedAt = now()
    }
}
