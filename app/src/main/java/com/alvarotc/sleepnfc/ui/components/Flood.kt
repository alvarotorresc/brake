package com.alvarotc.sleepnfc.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.State
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.ui.theme.Cobalt
import com.alvarotc.sleepnfc.ui.theme.DeepCobalt
import com.alvarotc.sleepnfc.ui.theme.Sleep

private const val WAVE = "M0 44V22C40 6 80 6 120 20s80 20 120 6 80-16 120-4v22z"

private class ToneHolder(var tone: FloodTone = FloodTone.Cobalt)

/** 0 = no flood, 1 = fully risen. Rises over 700 ms, recedes over 500 ms (shorter: the user already decided). Reduced motion: cross-fade. */
@Composable
fun rememberFloodProgress(tone: FloodTone): State<Float> {
    val target = if (tone == FloodTone.None) 0f else 1f
    val reduce = Sleep.reduceMotion
    return animateFloatAsState(
        target,
        if (reduce) tween(SleepMotion.CROSSFADE, easing = LinearEasing)
        else tween(if (target == 1f) SleepMotion.FLOOD_RISE else SleepMotion.FLOOD_RECEDE, easing = SleepMotion.Drawer),
        label = "flood",
    )
}

/** Cobalt layer that translates up from below the screen with a wavy top edge. Sits behind everything. */
@Composable
fun FloodBackground(tone: FloodTone, progress: State<Float>, modifier: Modifier = Modifier) {
    val holder = remember { ToneHolder() }
    if (tone != FloodTone.None) holder.tone = tone
    val color by animateColorAsState(if (holder.tone == FloodTone.Deep) DeepCobalt else Cobalt, tween(400), label = "floodColor")
    val reduce = Sleep.reduceMotion
    val wave = remember { PathParser().parsePathString(WAVE).toPath() }
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value
        if (p <= 0.001f) return@Canvas
        if (reduce) {
            drawRect(color.copy(alpha = p))
            return@Canvas
        }
        val waveH = 44.dp.toPx()
        val offset = (1f - p) * (size.height + waveH)
        translate(top = offset) {
            val path = Path().apply {
                addPath(wave)
                transform(Matrix().apply { scale(size.width / 360f, waveH / 44f) })
            }
            translate(top = -waveH + 1f) { drawPath(path, color) }
            drawRect(color, size = Size(size.width, size.height + waveH))
        }
    }
}
