package com.alvarotc.sleepnfc.ui.components

import androidx.compose.animation.core.CubicBezierEasing

/** Curves and durations from the Motion table of the design. */
object SleepMotion {
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)
    val Drawer = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    const val RING_CLOSE = 700
    const val RING_OPEN = 500
    const val SEAL_DELAY = 200
    const val SEAL = 500
    const val FLOOD_RISE = 700
    const val FLOOD_RECEDE = 500
    const val PRESS = 120
    const val CHIP = 180
    const val SHEET_IN = 500
    const val SHEET_OUT = 300
    const val SCRIM = 400
    const val CROSSFADE = 200
    const val PULSE = 3600
    const val PULSE_OFFSET = 1200
    const val CARD_LOOP = 3000
    /** Card hint in the ring. 2400 ms is two pulse starts (1200 ms apart), so the tap lands on a pulse. */
    const val HINT_LOOP = 2400
    /** One shared clock for pulses (3600) and the hint (2400): both divide it, so they stay locked together. */
    const val RING_CLOCK = 7200
    const val TIDE = 4200
    const val TIDE_STAGGER = 150
}

/** Activity ghost bar: how full the cobalt tide is (0 empty, 1 full) at loop position [t] in 0..1. Rises to ~76%, holds, drains. */
fun tideFill(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val low = 0.24f // remaining translate, so fill = 1 - low = 0.76
    val translate = when {
        x < 0.45f -> 1f + (low - 1f) * SleepMotion.EaseInOut.transform(x / 0.45f)
        x < 0.70f -> low
        else -> low + (1f - low) * SleepMotion.EaseInOut.transform((x - 0.70f) / 0.30f)
    }
    return 1f - translate
}

/** Pair sheet card: 0 = off to the lower right, 1 = flat on the NFC zone. Lands by 40%, holds to 70%, leaves. */
fun cardLanding(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return when {
        x < 0.40f -> SleepMotion.EaseOut.transform(x / 0.40f)
        x < 0.70f -> 1f
        else -> 1f - SleepMotion.EaseOut.transform((x - 0.70f) / 0.30f)
    }
}

/** One ping ring in the pair sheet at its own loop position. Scale .3 to 2.6, alpha peaks .9 at 45%. */
data class Ping(val scale: Float, val alpha: Float)

fun ping(t: Float): Ping {
    val x = t.coerceIn(0f, 1f)
    val scale = if (x < 0.38f) 0.3f else 0.3f + 2.3f * SleepMotion.EaseOut.transform((x - 0.38f) / 0.62f)
    val alpha = when {
        x < 0.38f -> 0f
        x < 0.45f -> 0.9f * (x - 0.38f) / 0.07f
        else -> 0.9f * (1f - SleepMotion.EaseOut.transform((x - 0.45f) / 0.55f))
    }
    return Ping(scale, alpha)
}

/** The card hint inside the waiting ring at loop position [t] in 0..1. */
data class TapFrame(
    /** 1 = far away, 0 = on the ring centre. */
    val distance: Float,
    /** Press: dips to .9 for a moment at the tap. */
    val scale: Float,
    /** 0..1 progress of the ping ring from the tap, or -1 when none is showing. */
    val ping: Float,
)

/** Floats in, taps at half the loop (where a ring pulse starts), floats back. Loops without a jump. */
fun tapPhase(t: Float): TapFrame {
    val x = t.coerceIn(0f, 1f)
    val distance = when {
        x < 0.50f -> 1f - SleepMotion.EaseInOut.transform(x / 0.50f)
        x < 0.62f -> 0f
        else -> SleepMotion.EaseInOut.transform((x - 0.62f) / 0.38f)
    }
    val scale = if (x in 0.50f..0.62f) 1f - 0.1f * kotlin.math.sin(Math.PI * (x - 0.50f) / 0.12).toFloat() else 1f
    val ping = if (x in 0.50f..0.85f) (x - 0.50f) / 0.35f else -1f
    return TapFrame(distance, scale, ping)
}

/** Elapsed lock time as h:mm:ss with at least two hour digits, e.g. 00:41:30. Negative clock skew reads as zero. */
fun formatElapsed(ms: Long): String {
    val total = (ms.coerceAtLeast(0L)) / 1000
    return "%02d:%02d:%02d".format(total / 3600, total / 60 % 60, total % 60)
}
