package com.alvarotc.sleepnfc.ui

import com.alvarotc.sleepnfc.core.LockState
import com.alvarotc.sleepnfc.ui.components.FloodTone
import com.alvarotc.sleepnfc.ui.components.RingStyle
import com.alvarotc.sleepnfc.ui.components.lockVisual
import org.junit.Test
import org.junit.Assert.assertEquals

class RingVisualTest {
    @Test fun unlockedWaitsWithoutFlood() {
        val v = lockVisual(LockState.UNLOCKED)
        assertEquals(RingStyle.Waiting, v.ring)
        assertEquals(FloodTone.None, v.flood)
    }

    @Test fun lockedFromAppClosesOnCobalt() {
        val v = lockVisual(LockState.LOCKED_APP)
        assertEquals(RingStyle.Closed, v.ring)
        assertEquals(FloodTone.Cobalt, v.flood)
    }

    @Test fun lockedByCardSealsOnDeepCobalt() {
        val v = lockVisual(LockState.LOCKED_NFC)
        assertEquals(RingStyle.Sealed, v.ring)
        assertEquals(FloodTone.Deep, v.flood)
    }

    @Test fun floodDependsOnlyOnLockState() {
        assertEquals(FloodTone.None, lockVisual(LockState.UNLOCKED).flood)
        assertEquals(FloodTone.Cobalt, lockVisual(LockState.LOCKED_APP).flood)
    }

    @Test fun aPauseOpensTheRingButKeepsTheFlood() {
        val v = lockVisual(LockState.LOCKED_NFC, paused = true)
        assertEquals(RingStyle.Waiting, v.ring)
        assertEquals(FloodTone.Deep, v.flood)
    }
}
