package com.alvarotc.sleepnfc.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The few icons the design uses, drawn on Canvas so the stroke weight matches the ring and nothing is a stock set. */
enum class Glyph(val box: Float) {
    Home(24f), Activity(24f), Settings(24f), Chevron(24f), Lock(24f), Unlock(24f),
    Card(34f), Phone(24f), Nfc(24f), CardSolid(24f), Alert(24f), Check(24f), Back(24f),
}

private fun path(d: String) = PathParser().parsePathString(d).toPath()

fun DrawScope.drawGlyph(glyph: Glyph, color: Color, strokeUnits: Float = 2f, side: Float = size.minDimension) {
    val s = side / glyph.box
    fun p(v: Float) = v * s
    val stroke = Stroke(width = p(strokeUnits), cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun line(d: String, st: Stroke = stroke) {
        val pa = path(d)
        pa.transform(Matrix().apply { scale(s, s) })
        drawPath(pa, color, style = st)
    }
    when (glyph) {
        Glyph.Home -> {
            // dashed ring with one gap, rotated like the logo, and the card dot
            drawArc(color, startAngle = -40f, sweepAngle = 329.4f, useCenter = false,
                topLeft = Offset(p(4f), p(4f)), size = Size(p(16f), p(16f)), style = stroke)
            drawCircle(color, radius = p(2.2f), center = Offset(p(12f), p(12f)), style = Fill)
        }
        Glyph.Activity -> line("M6 19v-6M12 19V5M18 19v-9")
        Glyph.Settings -> {
            line("M4 8h9M17 8h3M4 16h3M11 16h9")
            drawCircle(color, radius = p(2f), center = Offset(p(15f), p(8f)), style = stroke)
            drawCircle(color, radius = p(2f), center = Offset(p(9f), p(16f)), style = stroke)
        }
        Glyph.Chevron -> line("M9 6l6 6-6 6")
        Glyph.Back -> line("M15 6l-6 6 6 6")
        Glyph.Lock -> {
            drawRoundRect(color, Offset(p(5f), p(11f)), Size(p(14f), p(10f)), CornerRadius(p(3f)), style = Fill)
            line("M8 11V8a4 4 0 0 1 8 0v3")
        }
        Glyph.Unlock -> {
            drawRoundRect(color, Offset(p(5f), p(11f)), Size(p(14f), p(10f)), CornerRadius(p(3f)), style = Fill)
            line("M8 11V8a4 4 0 0 1 7.5-1.5")
        }
        Glyph.Card -> {
            drawRoundRect(color, Offset(p(3f), p(7f)), Size(p(28f), p(20f)), CornerRadius(p(4f)), style = stroke)
            drawRoundRect(color, Offset(p(8f), p(12f)), Size(p(7f), p(5f)), CornerRadius(p(1.2f)), style = stroke)
            line("M8 22h14")
        }
        Glyph.Phone -> {
            drawRoundRect(color, Offset(p(6f), p(2.5f)), Size(p(12f), p(19f)), CornerRadius(p(3f)), style = stroke)
            line("M10.5 18.5h3")
        }
        Glyph.Nfc -> {
            val st = Stroke(width = p(2.8f), cap = StrokeCap.Round)
            line("M6 8c2 2.6 2 5.4 0 8", st)
            line("M10.5 5.5c3.4 3.8 3.4 9.2 0 13", st)
            line("M15 3c4.8 5 4.8 13 0 18", st)
        }
        Glyph.CardSolid -> {
            drawRoundRect(color, Offset(p(2.5f), p(5f)), Size(p(19f), p(14f)), CornerRadius(p(4f)), style = Fill)
            drawRect(Color.White.copy(alpha = 0.55f), Offset(p(2.5f), p(9f)), Size(p(19f), p(3f)))
        }
        Glyph.Alert -> {
            drawCircle(color, radius = p(9f), center = Offset(p(12f), p(12f)), style = stroke)
            line("M12 7.5v5.5M12 16.5v.5")
        }
        Glyph.Check -> line("M5 12.5l4.5 4.5L19 7.5", Stroke(width = p(2.6f), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun GlyphIcon(glyph: Glyph, tint: Color, size: Dp = 24.dp, modifier: Modifier = Modifier, strokeUnits: Float = 2f) {
    Canvas(modifier.size(size)) { drawGlyph(glyph, tint, strokeUnits) }
}
