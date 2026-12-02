package com.alvarotc.sleepnfc.ui

import com.alvarotc.sleepnfc.ui.screens.fittingValueSp
import org.junit.Assert.assertEquals
import org.junit.Test

class ActivityValueFitTest {

    /** Fake text: 5px per sp, so a 20sp value is 100px wide. */
    private val width: (Float) -> Float = { it * 5f }

    @Test
    fun `keeps the maximum size when the value already fits`() {
        assertEquals(20f, fittingValueSp(20f, 16f, 200f, width), 0f)
    }

    @Test
    fun `shrinks in half-sp steps until the value fits`() {
        // 20sp = 100px, 18sp = 90px: the first size that fits the 90px box.
        assertEquals(18f, fittingValueSp(20f, 16f, 90f, width), 0f)
    }

    @Test
    fun `never goes below the minimum size`() {
        assertEquals(16f, fittingValueSp(20f, 16f, 10f, width), 0f)
    }

    @Test
    fun `returns the maximum when the box is unbounded`() {
        assertEquals(20f, fittingValueSp(20f, 16f, Float.MAX_VALUE, width), 0f)
    }
}
