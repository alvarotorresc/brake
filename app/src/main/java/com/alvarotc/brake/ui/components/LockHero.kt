package com.alvarotc.brake.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R
import com.alvarotc.brake.core.LockState
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.Marigold
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Timings and sizes of the padlock hero, from the logo sheet ("Animacion de bloqueo"). Milliseconds unless noted. */
object HeroMotion {
    const val LOCK_MS = 640
    const val UNLOCK_MS = 320
    const val EYE_CLOSE_DELAY = 280
    const val EYE_CLOSE_MS = 220
    const val EYE_OPEN_MS = 220
    const val SETTLE_DELAY = 300
    const val SETTLE_MS = 250
    /** Body squash on contact, as a fraction of its height. */
    const val SETTLE_SQUASH = 0.035f
    /** The shackle travels this far in logo units between open and closed. */
    const val SHACKLE_TRAVEL = 9f
    const val BLINK_PERIOD = 6000
    const val BLINK_FIRST = 2600
    const val BLINK_CLOSE = 210
    const val BLINK_OPEN = 270
    /** The blink stops just short of the lid, so it never reads as locked. */
    const val BLINK_DEPTH = 0.92f
    const val NFC_CYCLE = 2800
    const val NFC_STAGGER = 220
    const val NFC_FADE = 150
    /** Reduced motion: the eye and the whole mark fade instead of moving. */
    const val REDUCED_FADE = 200
}

/** Whether the padlock is shut: locked, and not in the five-minute pause (which opens it). */
fun heroLocked(state: LockState, paused: Boolean): Boolean = state != LockState.UNLOCKED && !paused

/** Waiting for a tap: unlocked, motion allowed, and a key that can actually be tapped. */
fun heroShowsHint(locked: Boolean, canTap: Boolean, reduceMotion: Boolean): Boolean = !locked && canTap && !reduceMotion

// Shackle fall: contact at 275 ms (0.987), rebound up to 0.856 at 390 ms, seated at 1.0. 29 samples over 0..1.
private val ShackleDropTable = floatArrayOf(
    0.000f, 0.007f, 0.029f, 0.065f, 0.116f, 0.181f, 0.260f, 0.354f, 0.463f, 0.586f,
    0.723f, 0.875f, 0.987f, 0.937f, 0.900f, 0.873f, 0.859f, 0.856f, 0.872f, 0.905f,
    0.943f, 0.977f, 0.998f, 0.994f, 0.988f, 0.985f, 0.988f, 0.996f, 1.000f,
)

/** Pure curve of the fall: it needs to weigh something, so it speeds up, hits, and bounces a little. */
fun shackleDrop(x: Float): Float {
    val p = x.coerceIn(0f, 1f) * (ShackleDropTable.size - 1)
    val i = p.toInt().coerceAtMost(ShackleDropTable.size - 2)
    return ShackleDropTable[i] + (ShackleDropTable[i + 1] - ShackleDropTable[i]) * (p - i)
}

val ShackleDrop = Easing { shackleDrop(it) }

/** How the eye is drawn at [eyeClosed] 0 (open) to 1 (lid): lens height, lens and pupil opacity, lid opacity. */
data class EyeShape(val lensScaleY: Float, val openAlpha: Float, val lidAlpha: Float)

fun eyeShape(eyeClosed: Float): EyeShape {
    val c = eyeClosed.coerceIn(0f, 1f)
    val open = 1f - c
    return EyeShape(lensScaleY = 0.15f + 0.85f * open, openAlpha = open, lidAlpha = c)
}

/** One arc of the "tap your key" pulse: opacity multiplier and a small slide in from the left, in logo units. */
data class NfcFrame(val alpha: Float, val dx: Float)

/** Keyframes 0% hidden and 3 u left, 22% in place, held to 68%, 100% gone. [phase] is 0..1 of the cycle. */
fun nfcFrame(phase: Float): NfcFrame {
    val x = phase - kotlin.math.floor(phase)
    return when {
        x < 0.22f -> {
            val e = BrakeMotion.EaseOut.transform(x / 0.22f)
            NfcFrame(e, -3f * (1f - e))
        }
        x < 0.68f -> NfcFrame(1f, 0f)
        else -> NfcFrame(1f - (x - 0.68f) / 0.32f, 0f)
    }
}

/** Phase of the second arc, a little behind the first. */
fun nfcPhase(clockMs: Float, arc: Int): Float = (clockMs - arc * HeroMotion.NFC_STAGGER) / HeroMotion.NFC_CYCLE

/** The three values that make the mark, as interruptible animations: a new target starts from where the last one is. */
class LockHeroState(locked: Boolean) {
    /** 0 open (shackle up), 1 seated. */
    val shackle = Animatable(if (locked) 1f else 0f)
    /** 0 eye open, 1 lid. */
    val eyeClosed = Animatable(if (locked) 1f else 0f)
    /** 1 at the moment of contact, back to 0. */
    val settle = Animatable(0f)
    /** Opacity of the "tap your key" arcs. */
    val nfc = Animatable(0f)

    suspend fun lock() = coroutineScope {
        launch { shackle.animateTo(1f, tween(HeroMotion.LOCK_MS, easing = ShackleDrop)) }
        launch { delay(HeroMotion.EYE_CLOSE_DELAY.toLong()); eyeClosed.animateTo(1f, tween(HeroMotion.EYE_CLOSE_MS, easing = BrakeMotion.EaseOut)) }
        launch {
            delay(HeroMotion.SETTLE_DELAY.toLong())
            settle.snapTo(1f)
            settle.animateTo(0f, tween(HeroMotion.SETTLE_MS, easing = BrakeMotion.EaseOut))
        }
    }

    suspend fun unlock() = coroutineScope {
        launch { shackle.animateTo(0f, tween(HeroMotion.UNLOCK_MS, easing = BrakeMotion.EaseOut)) }
        launch { eyeClosed.animateTo(0f, tween(HeroMotion.EYE_OPEN_MS, easing = BrakeMotion.EaseOut)) }
        launch { settle.snapTo(0f) }
    }

    /** Reduced motion: the shackle jumps, the eye fades. */
    suspend fun fadeTo(locked: Boolean) {
        shackle.snapTo(if (locked) 1f else 0f)
        settle.snapTo(0f)
        eyeClosed.animateTo(if (locked) 1f else 0f, tween(HeroMotion.REDUCED_FADE, easing = LinearEasing))
    }

    /** One blink of the idle eye, then the wait for the next. Meant to run in a loop. */
    suspend fun blink() {
        eyeClosed.animateTo(HeroMotion.BLINK_DEPTH, tween(HeroMotion.BLINK_CLOSE, easing = BrakeMotion.EaseOut))
        eyeClosed.animateTo(0f, tween(HeroMotion.BLINK_OPEN, easing = BrakeMotion.EaseOut))
    }
}

// Paths in the 108 u space of the logo sheet; the hero viewBox is 16 12 76 78.
private fun path(d: String): Path = PathParser().parsePathString(d).toPath()
private val BodyPath by lazy { path("M38 45H70A11 11 0 0 1 81 56V76A11 11 0 0 1 70 87H38A11 11 0 0 1 27 76V56A11 11 0 0 1 38 45Z") }
private val LensPath by lazy { path("M34.5 64A23.36 23.36 0 0 1 73.5 64A23.36 23.36 0 0 1 34.5 64Z") }
private val PupilPath by lazy { path("M47.8 64A6.2 6.2 0 1 0 60.2 64A6.2 6.2 0 1 0 47.8 64Z") }
private val LidPath by lazy { path("M33.25 64.12A48.31 48.31 0 0 0 74.75 64.12A2.9 2.9 0 0 0 72.25 58.88A42.51 42.51 0 0 1 35.75 58.88A2.9 2.9 0 0 0 33.25 64.12Z") }
private val LashPath by lazy {
    path(
        "M67.43 71.61L68.54 75.24A2.1 2.1 0 0 0 72.56 74.01L71.45 70.38A2.1 2.1 0 0 0 67.43 71.61Z" +
            "M51.9 73.3L51.9 77.1A2.1 2.1 0 0 0 56.1 77.1L56.1 73.3A2.1 2.1 0 0 0 51.9 73.3Z" +
            "M36.55 70.38L35.44 74.01A2.1 2.1 0 0 0 39.46 75.24L40.57 71.61A2.1 2.1 0 0 0 36.55 70.38Z",
    )
}
// The shackle in its seated (closed) position; open it by moving it up SHACKLE_TRAVEL.
private val ShacklePath by lazy { path("M40.5 50V41.5A13.5 13.5 0 0 1 67.5 41.5V50") }
private val NfcArcs by lazy { listOf(path("M79.89 23.21A9 9 0 0 1 79.89 34.79") to 0.95f, path("M84.49 19.36A15 15 0 0 1 84.49 38.64") to 0.55f) }

/**
 * The Brake padlock-eye as the Home hero (also fine at smaller sizes): open and looking while unlocked, shut with the
 * eyelid down while locked. All motion is read in the draw phase, so a state change recomposes nothing.
 * [canTap] shows the marigold "tap your key" pulse next to the open shackle.
 */
@Composable
fun LockHero(
    locked: Boolean,
    canTap: Boolean,
    bodyColor: Color,
    shackleColor: Color,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 170.dp,
) {
    val reduce = Brake.reduceMotion
    val state = remember { LockHeroState(locked) }
    val hint = heroShowsHint(locked, canTap, reduce)

    LaunchedEffect(locked, reduce) {
        when {
            reduce -> state.fadeTo(locked)
            locked && !(state.shackle.targetValue == 1f && state.eyeClosed.targetValue == 1f) -> state.lock()
            !locked && !(state.shackle.targetValue == 0f && state.eyeClosed.targetValue == 0f) -> state.unlock()
        }
    }
    // The idle blink. It stops with the lock, and never runs when motion is reduced.
    LaunchedEffect(locked, reduce) {
        if (locked || reduce) return@LaunchedEffect
        delay(HeroMotion.BLINK_FIRST.toLong())
        while (true) {
            state.blink()
            delay((HeroMotion.BLINK_PERIOD - HeroMotion.BLINK_CLOSE - HeroMotion.BLINK_OPEN).toLong())
        }
    }
    LaunchedEffect(hint) { state.nfc.animateTo(if (hint) 1f else 0f, tween(HeroMotion.NFC_FADE, easing = LinearEasing)) }
    // The pulse clock runs only while the arcs are visible or fading.
    val pulse = if (hint || state.nfc.isRunning || state.nfc.value > 0f) {
        rememberInfiniteTransition(label = "heroPulse").animateFloat(
            0f, HeroMotion.NFC_CYCLE.toFloat(),
            infiniteRepeatable(tween(HeroMotion.NFC_CYCLE, easing = LinearEasing), RepeatMode.Restart),
            label = "pulse",
        )
    } else null

    Canvas(
        modifier.width(size).aspectRatio(76f / 78f)
            .semantics { contentDescription = description }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        val s = this.size.width / 76f
        withTransform({ scale(s, s, Offset.Zero); translate(-16f, -12f) }) {
            val eye = eyeShape(state.eyeClosed.value)
            withTransform({ scale(1f, 1f - HeroMotion.SETTLE_SQUASH * state.settle.value, Offset(54f, 87f)) }) {
                drawPath(BodyPath, bodyColor)
                withTransform({ scale(1f, eye.lensScaleY, Offset(54f, 64f)) }) {
                    drawPath(LensPath, Color.Black.copy(alpha = eye.openAlpha), blendMode = BlendMode.DstOut)
                    drawPath(PupilPath, bodyColor.copy(alpha = eye.openAlpha))
                }
                drawPath(LidPath, Color.Black.copy(alpha = eye.lidAlpha), blendMode = BlendMode.DstOut)
                drawPath(LashPath, Color.Black.copy(alpha = eye.lidAlpha), blendMode = BlendMode.DstOut)
            }
            translate(top = -HeroMotion.SHACKLE_TRAVEL * (1f - state.shackle.value)) {
                drawPath(ShacklePath, shackleColor, style = Stroke(7.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            val visible = state.nfc.value
            if (visible > 0.001f) {
                NfcArcs.forEachIndexed { i, (arc, base) ->
                    val f = if (pulse == null) NfcFrame(1f, 0f) else nfcFrame(nfcPhase(pulse.value, i))
                    translate(left = f.dx) {
                        drawPath(arc, Marigold.copy(alpha = base * f.alpha * visible), style = Stroke(2.8f, cap = StrokeCap.Round))
                    }
                }
            }
        }
    }
}

/** The small Brake mark (top bar): open padlock while unlocked, closed once locked. Two-colour, so it is never tinted. */
@Composable
fun LogoMark(locked: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val res = if (locked) R.drawable.ic_mark_small else R.drawable.ic_mark_small_open
    Image(painterResource(res), contentDescription = null, modifier = modifier.size(size))
}
