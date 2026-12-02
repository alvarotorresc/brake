package com.alvarotc.brake.ui.components

import androidx.compose.animation.core.CubicBezierEasing

/** Curves and durations from the Motion table of the design. */
object BrakeMotion {
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)
    val Drawer = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    const val FLOOD_RISE = 700
    const val FLOOD_RECEDE = 500
    const val PRESS = 120
    const val CHIP = 180
    const val SHEET_IN = 500
    const val SHEET_OUT = 300
    const val SCRIM = 400
    const val CROSSFADE = 200
    const val CARD_LOOP = 3000
    const val TIDE = 4200
    const val TIDE_STAGGER = 150
}

/** Activity ghost bar: how full the cobalt tide is (0 empty, 1 full) at loop position [t] in 0..1. Rises to ~76%, holds, drains. */
fun tideFill(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val low = 0.24f // remaining translate, so fill = 1 - low = 0.76
    val translate = when {
        x < 0.45f -> 1f + (low - 1f) * BrakeMotion.EaseInOut.transform(x / 0.45f)
        x < 0.70f -> low
        else -> low + (1f - low) * BrakeMotion.EaseInOut.transform((x - 0.70f) / 0.30f)
    }
    return 1f - translate
}

/** Pair sheet card: 0 = off to the lower right, 1 = flat on the NFC zone. Lands by 40%, holds to 70%, leaves. */
fun cardLanding(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return when {
        x < 0.40f -> BrakeMotion.EaseOut.transform(x / 0.40f)
        x < 0.70f -> 1f
        else -> 1f - BrakeMotion.EaseOut.transform((x - 0.70f) / 0.30f)
    }
}

/** One ping ring in the pair sheet at its own loop position. Scale .3 to 2.6, alpha peaks .9 at 45%. */
data class Ping(val scale: Float, val alpha: Float)

fun ping(t: Float): Ping {
    val x = t.coerceIn(0f, 1f)
    val scale = if (x < 0.38f) 0.3f else 0.3f + 2.3f * BrakeMotion.EaseOut.transform((x - 0.38f) / 0.62f)
    val alpha = when {
        x < 0.38f -> 0f
        x < 0.45f -> 0.9f * (x - 0.38f) / 0.07f
        else -> 0.9f * (1f - BrakeMotion.EaseOut.transform((x - 0.45f) / 0.55f))
    }
    return Ping(scale, alpha)
}

/** Elapsed lock time as h:mm:ss with at least two hour digits, e.g. 00:41:30. Negative clock skew reads as zero. */
fun formatElapsed(ms: Long): String {
    val total = (ms.coerceAtLeast(0L)) / 1000
    return "%02d:%02d:%02d".format(total / 3600, total / 60 % 60, total % 60)
}
