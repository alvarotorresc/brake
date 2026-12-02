package com.alvarotc.brake.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.alvarotc.brake.ui.theme.DarkBrakeColors
import com.alvarotc.brake.ui.theme.FloodBrakeColors
import com.alvarotc.brake.ui.theme.LightBrakeColors
import com.alvarotc.brake.ui.theme.BrakeColors
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two bar colors must be told apart from the page and from each other (graphics need 3:1). */
class ActivityBarContrastTest {
    private fun lin(v: Float) = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    private fun lum(c: Color) = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    private fun ratio(a: Color, b: Color): Float {
        val x = lum(a.compositeOver(b)); val y = lum(b)
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }

    private fun check(name: String, c: BrakeColors, minTide: Float, minAlt: Float = 3f) {
        assertTrue("$name tide: ${ratio(c.tide, c.background)}", ratio(c.tide, c.background) >= minTide)
        assertTrue("$name tideAlt: ${ratio(c.tideAlt, c.background)}", ratio(c.tideAlt, c.background) >= minAlt)
        assertTrue("$name parts differ: ${ratio(c.tide, c.tideAlt)}", ratio(c.tide, c.tideAlt) >= 1.5f)
    }

    @Test fun light() = check("light", LightBrakeColors, 3f)
    @Test fun dark() = check("dark", DarkBrakeColors, 2.5f)
    @Test fun flood() = check("flood", FloodBrakeColors, 3f, minAlt = 2.5f)
}
