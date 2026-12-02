package com.alvarotc.brake.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.core.Illustration
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.PaperLight
import com.alvarotc.brake.ui.theme.Radius

/** How an illustration moves while it is on screen. Nothing bounces or spins: this is an app against distraction. */
enum class IdleMotion {
    /** Still. */
    NONE,

    /** A slow float and a hint of breathing: 5 s there and back, 3 dp, 1.2 % scale. */
    FLOAT,
}

/**
 * One of the bundled illustrations. The art has a paper background (#F2EEE8): in light it blends with the screen;
 * in dark it sits in a rounded print tile of paper colour instead of running full-bleed.
 * It is decoration, so it has no description: the text next to it says what it says.
 *
 * [enter] drives a gentle entrance (fade and a small scale up, 520 ms). Reduced motion shows it settled.
 */
@Composable
fun IllustrationView(
    illustration: Illustration,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 320.dp,
    idle: IdleMotion = IdleMotion.NONE,
    enter: Boolean = true,
) {
    val dark = Brake.colors.dark
    val reduce = Brake.reduceMotion
    val appear by animateFloatAsState(
        if (enter || reduce) 1f else 0f,
        tween(if (reduce) 0 else ENTRANCE_MILLIS, easing = BrakeMotion.EaseOut),
        label = "illustrationEnter",
    )
    val float = if (reduce || idle == IdleMotion.NONE) null else rememberInfiniteTransition(label = "illustrationIdle").animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(IDLE_MILLIS, easing = BrakeMotion.EaseInOut), RepeatMode.Reverse),
        label = "illustrationFloat",
    )
    Box(
        modifier.fillMaxWidth().widthIn(max = maxWidth).aspectRatio(1f)
            .graphicsLayer {
                val v = float?.value ?: 0.5f
                translationY = (v - 0.5f) * 2f * IDLE_RISE.toPx()
                val s = (ENTRANCE_FROM + (1f - ENTRANCE_FROM) * appear) * (1f + IDLE_SCALE * (v - 0.5f))
                scaleX = s
                scaleY = s
                alpha = appear
            }
            .clip(Radius.Scene)
            .then(if (dark) Modifier.background(PaperLight) else Modifier),
    ) {
        Image(painterResource(illustration.res), contentDescription = null, contentScale = ContentScale.Fit)
    }
}

private const val ENTRANCE_MILLIS = 520
private const val ENTRANCE_FROM = 0.94f
private const val IDLE_MILLIS = 5000
private val IDLE_RISE = 3.dp
private const val IDLE_SCALE = 0.012f
