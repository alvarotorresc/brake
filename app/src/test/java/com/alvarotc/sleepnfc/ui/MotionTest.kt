package com.alvarotc.sleepnfc.ui

import com.alvarotc.sleepnfc.ui.components.cardLanding
import com.alvarotc.sleepnfc.ui.components.formatElapsed
import com.alvarotc.sleepnfc.ui.components.ping
import com.alvarotc.sleepnfc.ui.components.tideFill
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class MotionTest {
    @Test fun tideStartsAndEndsEmptyAndHoldsNearThreeQuarters() {
        assertEquals(0f, tideFill(0f), 0.001f)
        assertEquals(0.76f, tideFill(0.5f), 0.001f)
        assertEquals(0.76f, tideFill(0.69f), 0.001f)
        assertEquals(0f, tideFill(1f), 0.001f)
    }

    @Test fun cardLandsByFortyPercentHoldsAndLeaves() {
        assertEquals(0f, cardLanding(0f), 0.001f)
        assertEquals(1f, cardLanding(0.4f), 0.001f)
        assertEquals(1f, cardLanding(0.6f), 0.001f)
        assertEquals(0f, cardLanding(1f), 0.001f)
    }

    @Test fun pingIsInvisibleBeforeItStartsAndFadesOut() {
        assertEquals(0f, ping(0.2f).alpha, 0.001f)
        assertEquals(0.9f, ping(0.45f).alpha, 0.001f)
        assertTrue(ping(1f).alpha < 0.01f)
        assertEquals(2.6f, ping(1f).scale, 0.001f)
    }
}

class TapPhaseTest {
    @Test fun loopsWithoutAJump() {
        val a = com.alvarotc.sleepnfc.ui.components.tapPhase(0f)
        val b = com.alvarotc.sleepnfc.ui.components.tapPhase(1f)
        assertEquals(a.distance, b.distance, 0.001f)
        assertEquals(1f, a.distance, 0.001f)
    }

    @Test fun tapsAtHalfLoopWhereAPulseStarts() {
        val tap = com.alvarotc.sleepnfc.ui.components.tapPhase(0.5f)
        assertEquals(0f, tap.distance, 0.001f)
        assertEquals(0f, tap.ping, 0.001f)
        assertTrue(com.alvarotc.sleepnfc.ui.components.tapPhase(0.56f).scale < 0.95f)
        assertEquals(-1f, com.alvarotc.sleepnfc.ui.components.tapPhase(0.2f).ping, 0f)
    }

    @Test fun hintLoopFitsTheSharedClockWithThePulses() {
        val c = com.alvarotc.sleepnfc.ui.components.SleepMotion
        assertEquals(0, c.RING_CLOCK % c.HINT_LOOP)
        assertEquals(0, c.RING_CLOCK % c.PULSE)
        assertEquals(0, c.HINT_LOOP % c.PULSE_OFFSET)
    }

    @Test fun elapsedFormat() {
        assertEquals("00:00:00", formatElapsed(0))
        assertEquals("00:41:30", formatElapsed(41 * 60_000L + 30_000L))
        assertEquals("02:14:09", formatElapsed((2 * 3600 + 14 * 60 + 9) * 1000L))
        assertEquals("00:00:00", formatElapsed(-5_000))
        assertEquals("100:00:00", formatElapsed(100 * 3600_000L))
    }

    @Test fun busyFollowsTheStateItStartsIn() {
        assertEquals(com.alvarotc.sleepnfc.Busy.LOCKING, com.alvarotc.sleepnfc.busyFor(false))
        assertEquals(com.alvarotc.sleepnfc.Busy.UNLOCKING, com.alvarotc.sleepnfc.busyFor(true))
    }
}
