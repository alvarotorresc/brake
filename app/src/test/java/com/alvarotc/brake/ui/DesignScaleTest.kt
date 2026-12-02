package com.alvarotc.brake.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Radius
import com.alvarotc.brake.ui.theme.Space
import com.alvarotc.brake.ui.theme.Touch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Type scale, spacing and touch targets of design B. */
class DesignScaleTest {
    @Test fun typeScaleHasEightSizesFrom13To32() {
        assertEquals(listOf(13f, 14f, 16f, 18f, 20f, 24f, 28f, 32f), BrakeType.scale)
    }

    @Test fun everyStyleUsesAScaleSize() {
        BrakeType.all.forEach {
            assertTrue("off-scale size ${it.fontSize.value}", it.fontSize.value in BrakeType.scale)
        }
    }

    @Test fun nothingBelow13sp() {
        assertTrue(BrakeType.all.all { it.fontSize.value >= 13f })
    }

    @Test fun lineHeightFollowsTheSize() {
        BrakeType.all.forEach {
            val ratio = it.lineHeight.value / it.fontSize.value
            assertTrue("line height ratio $ratio at ${it.fontSize.value}sp", ratio in 1.1f..1.55f)
        }
        // Reading text gets 1.5.
        assertEquals(1.5f, BrakeType.body.lineHeight.value / BrakeType.body.fontSize.value, 0.001f)
    }

    private fun onGrid(d: Dp) = d.value % 4f == 0f

    @Test fun spacingSitsOnTheGrid() {
        // 20 is the one screen margin the design keeps; everything else is a multiple of 4.
        Space.all.filter { it != Space.screen }.forEach { assertTrue("${it.value} off grid", onGrid(it)) }
        assertEquals(20.dp, Space.screen)
    }

    @Test fun radiiAreTheFourNamedOnes() {
        assertEquals(listOf(12.dp, 20.dp, 24.dp, 28.dp), listOf(Radius.tile, Radius.panel, Radius.scene, Radius.sheet))
    }

    @Test fun everythingTappableReaches48() {
        listOf(Touch.button, Touch.buttonBig, Touch.row, Touch.navItem, Touch.minTouch).forEach {
            assertTrue("${it.value} dp is under 48", it >= 48.dp)
        }
        // Chips, the switch and quiet buttons look smaller than 48 but their hit area is not.
        listOf(Touch.chip, Touch.chipSmall, Touch.switchHeight, Touch.pill).forEach {
            if (it < 48.dp) assertEquals(48.dp, Touch.hit(it))
        }
        assertEquals(56.dp, Touch.hit(56.dp))
    }

    @Test fun primaryLipSinksAlmostItsWholeHeight() {
        assertEquals(4.dp, Touch.buttonLip)
        assertEquals(3.dp, Touch.buttonSink)
        assertTrue(Touch.buttonSink < Touch.buttonLip)
    }
}
