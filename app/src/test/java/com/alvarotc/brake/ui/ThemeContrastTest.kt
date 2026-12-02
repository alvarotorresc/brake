package com.alvarotc.brake.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.alvarotc.brake.ui.theme.BrakeColors
import com.alvarotc.brake.ui.theme.DarkBrakeColors
import com.alvarotc.brake.ui.theme.LightBrakeColors
import com.alvarotc.brake.ui.theme.Marigold
import com.alvarotc.brake.ui.theme.OnMarigold
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG AA for design B: 4.5:1 for text pairs, 3:1 for everything you have to see to use (outlines, off track, fills). */
class ThemeContrastTest {
    private fun lin(v: Float) = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    private fun lum(c: Color) = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    private fun ratio(fg: Color, bg: Color): Float {
        val a = lum(fg.compositeOver(bg)); val b = lum(bg)
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    private fun text(name: String, fg: Color, bg: Color) {
        val r = ratio(fg, bg)
        assertTrue("$name: $r < 4.5", r >= 4.5f)
    }

    private fun graphic(name: String, fg: Color, bg: Color) {
        val r = ratio(fg, bg)
        assertTrue("$name: $r < 3", r >= 3f)
    }

    private fun theme(n: String, c: BrakeColors) {
        val grounds = listOf(c.background, c.surface, c.surfaceHigh)
        grounds.forEach { g ->
            text("$n text on $g", c.text, g)
            text("$n muted on $g", c.muted, g)
            text("$n danger on $g", c.danger, g)
            text("$n accentText on $g", c.accentText, g)
        }
        text("$n onAccent on accent", c.onAccent, c.accent)
        text("$n onDanger on danger", c.onDanger, c.danger)
        text("$n onAccentSoft on accentSoft", c.onAccentSoft, c.accentSoft)
        // The code field paints paper, in both themes.
        text("$n placeholder on field", c.placeholder, c.background)
        text("$n ink on marigold", OnMarigold, Marigold)
        // Controls: chip and field border, switch off track and empty check, on paper and on a card.
        graphic("$n outline on paper", c.outline, c.background)
        graphic("$n outline on card", c.outline, c.surface)
        graphic("$n switch on track on card", c.accent, c.surface)
        // The switch thumb has to stand out from both tracks.
        graphic("$n thumb off on track", c.surface, c.outline)
        graphic("$n focus ring on paper", c.accentText, c.background)
    }

    @Test fun light() = theme("light", LightBrakeColors)
    @Test fun dark() = theme("dark", DarkBrakeColors)

    @Test fun hairlineStaysDecorative() {
        // The hairline is not a control cue, so the outline must be clearly stronger than it.
        listOf(LightBrakeColors, DarkBrakeColors).forEach {
            assertTrue(ratio(it.outline, it.background) > ratio(it.line, it.background) + 1f)
        }
    }

    @Test fun marigoldBelongsToTheKey() {
        // No role of the app palette reuses marigold: it only appears on the physical key.
        listOf(LightBrakeColors, DarkBrakeColors).forEach { c ->
            val roles = listOf(c.accent, c.accentText, c.accentSoft, c.mark, c.tide, c.tideAlt, c.danger)
            assertTrue(roles.none { it == Marigold })
        }
    }
}
