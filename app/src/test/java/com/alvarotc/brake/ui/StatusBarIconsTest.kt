package com.alvarotc.brake.ui

import com.alvarotc.brake.ui.components.floodIconsLight
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusBarIconsTest {
    @Test fun statusIconsStayDarkAtFrameZeroOfTheRise() {
        assertFalse(floodIconsLight(0f, rising = true))
        assertFalse(floodIconsLight(0.45f, rising = true))
        assertTrue(floodIconsLight(0.46f, rising = true))
        assertTrue(floodIconsLight(1f, rising = true))
    }

    @Test fun statusIconsGoBackToDarkBelowFiftyFiveGoingDown() {
        assertTrue(floodIconsLight(1f, rising = false))
        assertTrue(floodIconsLight(0.55f, rising = false))
        assertFalse(floodIconsLight(0.54f, rising = false))
        assertFalse(floodIconsLight(0f, rising = false))
    }
}
