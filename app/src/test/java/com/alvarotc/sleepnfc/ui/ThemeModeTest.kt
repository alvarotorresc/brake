package com.alvarotc.sleepnfc.ui

import com.alvarotc.sleepnfc.ui.theme.ThemeMode
import com.alvarotc.sleepnfc.ui.theme.animationsOff
import com.alvarotc.sleepnfc.ui.theme.resolveDark
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class ThemeModeTest {
    @Test fun systemFollowsDevice() {
        assertTrue(resolveDark(ThemeMode.SYSTEM, systemDark = true))
        assertFalse(resolveDark(ThemeMode.SYSTEM, systemDark = false))
    }

    @Test fun explicitChoiceWinsOverDevice() {
        assertFalse(resolveDark(ThemeMode.LIGHT, systemDark = true))
        assertTrue(resolveDark(ThemeMode.DARK, systemDark = false))
    }

    @Test fun animationsOffOnlyAtZeroScale() {
        assertTrue(animationsOff(0f))
        assertFalse(animationsOff(1f))
        assertFalse(animationsOff(0.5f))
    }

    @Test fun defaultModeIsSystem() { assertEquals(ThemeMode.SYSTEM, ThemeMode.entries.first()) }
}
