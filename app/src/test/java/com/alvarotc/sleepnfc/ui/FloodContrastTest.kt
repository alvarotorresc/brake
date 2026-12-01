package com.alvarotc.sleepnfc.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.alvarotc.sleepnfc.ui.theme.Cobalt
import com.alvarotc.sleepnfc.ui.theme.DeepCobalt
import com.alvarotc.sleepnfc.ui.theme.FloodSleepColors
import com.alvarotc.sleepnfc.ui.theme.Ink
import com.alvarotc.sleepnfc.ui.theme.Volt
import com.alvarotc.sleepnfc.ui.theme.White
import org.junit.Assert.assertTrue
import org.junit.Test

class FloodContrastTest {
    private fun lin(v: Float) = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    private fun lum(c: Color) = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    private fun ratio(fg: Color, bg: Color): Float {
        val a = lum(fg.compositeOver(bg)); val b = lum(bg)
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    private val f = FloodSleepColors

    /** Every surface a flooded screen puts text on: the flood, a row, a raised row. */
    private fun surfaces(flood: Color) = listOf(flood, f.surface.compositeOver(flood), f.surfaceHigh.compositeOver(flood))

    private fun assertAa(name: String, fg: Color, minRatio: Float = 4.5f) {
        listOf(Cobalt, DeepCobalt).forEach { flood ->
            surfaces(flood).forEach { bg ->
                val r = ratio(fg, bg)
                assertTrue("$name on $bg: $r", r >= minRatio)
            }
        }
    }

    @Test fun primaryTextOnFlood() = assertAa("text", f.text)
    @Test fun secondaryTextOnFlood() = assertAa("muted", f.muted)
    @Test fun dangerTextOnFlood() = assertAa("danger", f.danger)
    @Test fun accentFillCarriesItsLabel() {
        assertTrue(ratio(f.onAccent, f.accent) >= 4.5f)
        assertTrue(ratio(Ink, Volt) >= 4.5f)
        assertTrue(ratio(Cobalt, White) >= 4.5f)
    }
}
