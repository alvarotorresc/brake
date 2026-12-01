package com.alvarotc.sleepnfc.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.ui.components.SleepMotion
import com.alvarotc.sleepnfc.ui.components.tideFill
import com.alvarotc.sleepnfc.ui.theme.Cobalt
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType

private val barHeights = listOf(0.38f, 0.62f, 0.46f, 0.80f, 0.54f, 0.30f, 0.68f)
private val days = listOf("M", "T", "W", "T", "F", "S", "S")

/**
 * Tracking is not built, so this says so. The ghost bars are an outline of what will live here, with a cobalt
 * tide rising and draining through them. No numbers: nothing is recorded.
 */
@Composable
fun ActivityScreen(modifier: Modifier = Modifier) {
    val c = Sleep.colors
    Column(modifier.fillMaxSize()) {
        AppBar("Activity", page = true)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Column(Modifier.padding(top = 26.dp)) {
                Text("Working on it", color = c.text, style = SleepType.section)
                Text(
                    "Focus time, streaks and sessions will show up here. Tracking isn't built yet, so nothing is recorded.",
                    Modifier.padding(top = 8.dp).widthIn(max = 320.dp), color = c.muted, style = SleepType.body,
                )
            }
            Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TideChart(Modifier.fillMaxWidth().height(150.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    days.forEach { Text(it, Modifier.weight(1f), color = c.muted, style = SleepType.nav.copy(fontSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp)), textAlign = TextAlign.Center) }
                }
            }
            Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Today", "This week", "Streak").forEach { StatBox(it, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, modifier: Modifier) {
    val c = Sleep.colors
    Column(
        modifier.drawBehind {
            val r = 20.dp.toPx()
            drawRoundRect(
                c.line, cornerRadius = CornerRadius(r), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()), size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
            )
        }.padding(12.dp),
    ) {
        Text(label, color = c.muted, style = SleepType.nav.copy(fontSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp)))
        Text("--", color = c.muted, style = SleepType.code.copy(fontSize = androidx.compose.ui.unit.TextUnit(22f, androidx.compose.ui.unit.TextUnitType.Sp)))
    }
}

@Composable
private fun TideChart(modifier: Modifier) {
    val c = Sleep.colors
    val reduce = Sleep.reduceMotion
    val clock = if (reduce) null else rememberInfiniteTransition(label = "tide").animateFloat(
        0f, SleepMotion.TIDE.toFloat(),
        infiniteRepeatable(tween(SleepMotion.TIDE, easing = LinearEasing), RepeatMode.Restart),
        label = "tideClock",
    )
    Canvas(modifier) {
        val gap = 10.dp.toPx()
        val n = barHeights.size
        val barW = (size.width - gap * (n - 1) - 8.dp.toPx()) / n
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
        val radius = CornerRadius(14.dp.toPx())
        val stroke = Stroke(2.dp.toPx(), pathEffect = dash)
        drawLine(c.line, Offset(0f, size.height - 1.dp.toPx()), Offset(size.width, size.height - 1.dp.toPx()), 2.dp.toPx(), pathEffect = dash)
        barHeights.forEachIndexed { i, frac ->
            val h = size.height * frac
            val left = 4.dp.toPx() + i * (barW + gap)
            val top = size.height - h
            val shape = Path().apply {
                addRoundRect(RoundRect(left, top, left + barW, size.height, radius, radius, CornerRadius.Zero, CornerRadius.Zero))
            }
            val fill = if (clock == null) 0.4f else {
                val t = clock.value
                val period = SleepMotion.TIDE
                val local = (((t - SleepMotion.TIDE_STAGGER * i) % period + period) % period) / period
                tideFill(local)
            }
            clipPath(shape) {
                val fh = h * fill
                drawRect(
                    Brush.verticalGradient(
                        listOf(Cobalt.copy(alpha = 0.28f), Cobalt.copy(alpha = 0.85f)), startY = top, endY = size.height,
                    ),
                    topLeft = Offset(left, size.height - fh), size = Size(barW, fh),
                    alpha = if (clock == null) 0.5f else 1f,
                )
            }
            drawPath(shape, c.line, style = stroke)
        }
    }
}
