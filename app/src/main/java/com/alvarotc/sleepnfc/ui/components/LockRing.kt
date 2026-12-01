package com.alvarotc.sleepnfc.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.Volt
import kotlin.math.PI

private fun mix(a: Float, b: Float, f: Float) = a + (b - a) * f

/**
 * The ring is the logo, the status indicator and the lock animation.
 * Waiting: dashed ring with pulses. Closed: dashes merge into one solid stroke. Sealed: closed plus a second ring.
 */
@Composable
fun LockRing(
    style: RingStyle,
    size: Dp,
    description: String,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = Sleep.colors
    val reduce = Sleep.reduceMotion
    val closedTarget = if (style == RingStyle.Waiting) 0f else 1f
    val closeSpec = if (reduce) tween<Float>(SleepMotion.CROSSFADE, easing = LinearEasing)
    else tween(if (closedTarget == 1f) SleepMotion.RING_CLOSE else SleepMotion.RING_OPEN, easing = SleepMotion.EaseOut)
    val closed by animateFloatAsState(closedTarget, closeSpec, label = "ringClosed")
    val sealed by animateFloatAsState(
        if (style == RingStyle.Sealed) 0.95f else 0f,
        if (reduce) tween(SleepMotion.CROSSFADE)
        else tween(SleepMotion.SEAL, delayMillis = if (style == RingStyle.Sealed) SleepMotion.SEAL_DELAY else 0),
        label = "ringSeal",
    )
    val coreApp by animateFloatAsState(if (style == RingStyle.Closed) 1f else 0f, tween(SleepMotion.SEAL), label = "coreApp")
    val coreCard by animateFloatAsState(if (style == RingStyle.Sealed) 1f else 0f, tween(SleepMotion.SEAL), label = "coreCard")
    val idleTrack = colors.line
    val idleArc = colors.muted

    Box(modifier.size(size).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        if (style == RingStyle.Waiting) {
            val clock = if (reduce) null else rememberInfiniteTransition(label = "ringClock").animateFloat(
                0f, SleepMotion.RING_CLOCK.toFloat(),
                infiniteRepeatable(tween(SleepMotion.RING_CLOCK, easing = LinearEasing), RepeatMode.Restart),
                label = "clock",
            )
            Pulses(size, colors.mark, clock)
            CompositionLocalProvider(LocalRingClock provides clock) { Box(Modifier.size(size), contentAlignment = Alignment.Center, content = content) }
        }
        Canvas(Modifier.size(size)) {
            val u = this.size.minDimension / 240f
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val closedNow = closed
            // field track
            drawCircle(lerp(idleTrack, Color.White.copy(alpha = 0.28f), closedNow), 100f * u, c, style = Stroke(1.5f * u))
            if (sealed > 0.001f) drawCircle(Volt.copy(alpha = sealed), 114f * u, c, style = Stroke(2f * u))
            if (coreCard > 0.001f) drawCircle(Volt.copy(alpha = 0.12f * coreCard), 84f * u, c, style = Fill)
            if (coreApp > 0.001f) {
                val circ = (2 * PI * 84f * u).toFloat()
                drawCircle(
                    Volt.copy(alpha = coreApp), 84f * u, c,
                    style = Stroke(1.5f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.005f * circ, 0.03f * circ))),
                )
            }
            drawMainArc(c, 100f * u, u, closedNow, lerp(idleArc, Volt, closedNow))
        }
        if (style != RingStyle.Waiting) content()
    }
}

private fun DrawScope.drawMainArc(c: Offset, r: Float, u: Float, closed: Float, color: Color) {
    val circ = (2 * PI * r).toFloat()
    val width = mix(3f, 10f, closed) * u
    val effect = if (closed >= 0.999f) null else PathEffect.dashPathEffect(
        floatArrayOf(mix(0.85f, 3.125f, closed) / 100f * circ, (mix(2.275f, 0f, closed) / 100f * circ).coerceAtLeast(0.01f)),
    )
    drawArc(
        color, startAngle = -90f, sweepAngle = 360f, useCenter = false,
        topLeft = Offset(c.x - r, c.y - r), size = androidx.compose.ui.geometry.Size(2 * r, 2 * r),
        style = Stroke(width, pathEffect = effect),
    )
}

/** Shared loop clock in ms (0..RING_CLOCK) while the ring waits, null when motion is reduced or not waiting. */
val LocalRingClock = compositionLocalOf<State<Float>?> { null }

@Composable
private fun Pulses(size: Dp, color: Color, clock: State<Float>?) {
    val stroke = 1.5.dp
    if (clock == null) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension * 0.4f
            drawCircle(color.copy(alpha = 0.2f), r * 1.12f, style = Stroke(stroke.toPx()))
            drawCircle(color.copy(alpha = 0.12f), r * 1.22f, style = Stroke(stroke.toPx()))
        }
        return
    }
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension * 0.4f
        for (i in 0..2) {
            val t = (((clock.value - SleepMotion.PULSE_OFFSET * i) % SleepMotion.PULSE + SleepMotion.PULSE) % SleepMotion.PULSE) / SleepMotion.PULSE
            val e = SleepMotion.EaseOut.transform(t)
            drawCircle(color.copy(alpha = 0.6f * (1f - e)), r * (1f + 0.3f * e), style = Stroke(stroke.toPx()))
        }
    }
}

/** Ring content that cross-fades with the state. */
@Composable
fun <T> RingContent(state: T, content: @Composable (T) -> Unit) {
    Crossfade(state, animationSpec = tween(SleepMotion.CROSSFADE), label = "ringContent") { content(it) }
}

/** The logo mark: open while waiting, closed when locked from the app, sealed when the card holds the key. */
@Composable
fun LogoMark(style: RingStyle, size: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 64f
        val c = Offset(32f * s, 32f * s)
        val sealed = style == RingStyle.Sealed
        drawCircle(color.copy(alpha = if (sealed) 1f else 0.4f), 30f * s, c, style = Stroke(if (sealed) 2.4f * s else 1.6f * s))
        val r = 21f * s
        drawArc(
            color, startAngle = -62f, sweepAngle = if (style == RingStyle.Waiting) 302.4f else 360f, useCenter = false,
            topLeft = Offset(c.x - r, c.y - r), size = androidx.compose.ui.geometry.Size(2 * r, 2 * r),
            style = Stroke(7f * s, cap = if (style == RingStyle.Waiting) StrokeCap.Round else StrokeCap.Butt),
        )
        drawCircle(color, 6f * s, c, style = Fill)
    }
}
