package com.alvarotc.sleepnfc.ui.components

import com.alvarotc.sleepnfc.core.LockState

/** Waiting = dashed ring with pulses, Closed = solid single ring, Sealed = solid ring plus the seal ring. */
enum class RingStyle { Waiting, Closed, Sealed }

/** Which flood layer sits behind the screen. */
enum class FloodTone { None, Cobalt, Deep }

data class LockVisual(val ring: RingStyle, val flood: FloodTone)

/** Pure mapping from lock state to what is drawn. The flood covers every screen while locked; a pause opens the ring. */
fun lockVisual(state: LockState, paused: Boolean = false): LockVisual {
    val ring = if (paused && state != LockState.UNLOCKED) RingStyle.Waiting else when (state) {
        LockState.UNLOCKED -> RingStyle.Waiting
        LockState.LOCKED_APP -> RingStyle.Closed
        LockState.LOCKED_NFC -> RingStyle.Sealed
    }
    val flood = when {
        state == LockState.LOCKED_APP -> FloodTone.Cobalt
        state == LockState.LOCKED_NFC -> FloodTone.Deep
        else -> FloodTone.None
    }
    return LockVisual(ring, flood)
}
