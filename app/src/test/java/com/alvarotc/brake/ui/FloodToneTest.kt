package com.alvarotc.brake.ui

import com.alvarotc.brake.core.LockState
import com.alvarotc.brake.ui.components.FloodTone
import com.alvarotc.brake.ui.components.lockVisual
import org.junit.Assert.assertEquals
import org.junit.Test

class FloodToneTest {
    @Test fun floodDependsOnlyOnLockState() {
        assertEquals(FloodTone.None, lockVisual(LockState.UNLOCKED).flood)
        assertEquals(FloodTone.Cobalt, lockVisual(LockState.LOCKED_APP).flood)
        assertEquals(FloodTone.Deep, lockVisual(LockState.LOCKED_NFC).flood)
    }
}
