package com.alvarotc.brake.ui.components

import com.alvarotc.brake.core.LockState

/** Which flood layer sits behind the screen. */
enum class FloodTone { None, Cobalt, Deep }

data class LockVisual(val flood: FloodTone)

/** Pure mapping from lock state to the flood. It covers every screen while locked, a pause included. */
fun lockVisual(state: LockState): LockVisual = LockVisual(
    when (state) {
        LockState.UNLOCKED -> FloodTone.None
        LockState.LOCKED_APP -> FloodTone.Cobalt
        LockState.LOCKED_NFC -> FloodTone.Deep
    },
)
