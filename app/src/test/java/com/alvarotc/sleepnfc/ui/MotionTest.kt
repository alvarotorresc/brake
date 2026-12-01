package com.alvarotc.sleepnfc.ui

import com.alvarotc.sleepnfc.ui.components.cardLanding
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
