package com.alvarotc.brake.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.alvarotc.brake.ui.theme.FloodApp
import com.alvarotc.brake.ui.theme.FloodBrakeColors
import com.alvarotc.brake.ui.theme.FloodCard
import com.alvarotc.brake.ui.theme.Marigold
import com.alvarotc.brake.ui.theme.OnMarigold
import com.alvarotc.brake.ui.theme.White
import org.junit.Assert.assertTrue
import org.junit.Test

class FloodContrastTest {
    private fun lin(v: Float) = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    private fun lum(c: Color) = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    private fun ratio(fg: Color, bg: Color): Float {
        val a = lum(fg.compositeOver(bg)); val b = lum(bg)
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    private val f = FloodBrakeColors

    /** Every surface a flooded screen puts text on: the flood, a row, a raised row. */
    private fun surfaces(flood: Color) = listOf(flood, f.surface.compositeOver(flood), f.surfaceHigh.compositeOver(flood))

    private fun assertAa(name: String, fg: Color, minRatio: Float = 4.5f) {
        listOf(FloodApp, FloodCard).forEach { flood ->
            surfaces(flood).forEach { bg ->
                val r = ratio(fg, bg)
                assertTrue("$name on $bg: $r", r >= minRatio)
            }
        }
    }

    @Test fun primaryTextOnFlood() = assertAa("text", f.text)
    @Test fun secondaryTextOnFlood() = assertAa("muted", f.muted)
    @Test fun dangerTextOnFlood() = assertAa("danger", f.danger)
    /** The code field paints the flood colour itself, in both tones of the flood. */
    @Test fun placeholderInTheField() {
        listOf(FloodApp, FloodCard).forEach { flood ->
            val r = ratio(f.placeholder, flood)
            assertTrue("placeholder on $flood: $r", r >= 4.5f)
        }
    }

    /** Marigold stays out of the app roles on the flood too: only the key's bars and the warning use it. */
    @Test fun marigoldOnTheFloodIsOnlyTheKeyAndTheWarning() {
        val roles = listOf(f.accent, f.accentText, f.accentSoft, f.mark, f.tideAlt, f.text, f.muted)
        assertTrue(roles.none { it == Marigold })
    }

    @Test fun accentFillCarriesItsLabel() {
        assertTrue(ratio(f.onAccent, f.accent) >= 4.5f)
        assertTrue(ratio(OnMarigold, Marigold) >= 4.5f)
        assertTrue(ratio(FloodApp, White) >= 4.5f)
    }

    /** Control borders and the switch off track are graphics: 3:1 against the flood and its surfaces. */
    @Test fun outlineOnFlood() {
        listOf(FloodApp, FloodCard).forEach { flood ->
            surfaces(flood).forEach { bg ->
                val r = ratio(f.outline, bg)
                assertTrue("outline on $bg: $r", r >= 3f)
            }
        }
    }

    @Test fun workingPillOnFlood() {
        listOf(FloodApp, FloodCard).forEach { flood ->
            val bg = f.accentSoft.compositeOver(flood)
            assertTrue("working pill on $flood", ratio(f.onAccentSoft, bg) >= 4.5f)
        }
    }
}
