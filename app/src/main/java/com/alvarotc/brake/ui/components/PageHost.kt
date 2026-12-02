package com.alvarotc.brake.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.alvarotc.brake.core.NavDirection
import com.alvarotc.brake.ui.theme.Brake
import kotlin.coroutines.cancellation.CancellationException

/** Durations of a page change, from the Motion table. */
object PageMotion {
    const val SLIDE = 260
    const val FADE_IN = 200
    const val FADE_OUT = 120
}

/**
 * The transition between two pages. Forward: the new page slides in a quarter of the width with a fade while the old
 * one slides a sixth out the other way. Back is the exact mirror. NONE and reduced motion are fades only.
 * Interruptible: AnimatedContent retargets from wherever the animation is.
 */
fun pageTransition(direction: NavDirection, reduceMotion: Boolean): ContentTransform {
    val fadeIn = fadeIn(tween(PageMotion.FADE_IN, easing = BrakeMotion.EaseOut))
    val fadeOut = fadeOut(tween(PageMotion.FADE_OUT))
    if (reduceMotion || direction == NavDirection.NONE) return fadeIn togetherWith fadeOut
    val sign = if (direction == NavDirection.FORWARD) 1 else -1
    val spec = tween<androidx.compose.ui.unit.IntOffset>(PageMotion.SLIDE, easing = BrakeMotion.Drawer)
    return slideInHorizontally(spec) { sign * it / 4 } + fadeIn togetherWith
        slideOutHorizontally(spec) { -sign * it / 6 } + fadeOut
}

/**
 * Shows [page] and animates changes with [pageTransition]. The system back gesture drives the way out to [parentOf]
 * page: the progress scrubs the transition while the finger moves, and lets go with a spring to the end or back.
 * Pages without a parent leave Back to the system. Back buttons just call [onPop], which changes [page] and animates.
 */
@OptIn(ExperimentalTransitionApi::class)
@Composable
fun <T : Any> PageHost(
    page: T,
    parentOf: (T) -> T?,
    directionOf: (from: T, to: T) -> NavDirection,
    onPop: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val reduce = Brake.reduceMotion
    val seekable = remember { SeekableTransitionState(page) }
    val transition = rememberTransition(seekable, label = "pages")
    val parent = parentOf(page)
    val pop by rememberUpdatedState(onPop)

    // A change made by code (a button, a tab, a flag) animates to the new page. During a gesture the state is
    // already seeking towards the parent, and this resolves to the same target.
    LaunchedEffect(page) {
        if (seekable.targetState != page) seekable.animateTo(page)
    }

    PredictiveBackHandler(enabled = parent != null) { progress ->
        val target = parent ?: return@PredictiveBackHandler
        try {
            progress.collect { event -> seekable.seekTo(event.progress, target) }
            // Released past the threshold: spring the rest of the way, then make it true in the state.
            seekable.animateTo(target, spring(dampingRatio = 1f, stiffness = 400f))
            pop()
        } catch (_: CancellationException) {
            // Cancelled: the page springs back where it was.
            seekable.animateTo(page, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium))
        }
    }

    transition.AnimatedContent(
        modifier,
        transitionSpec = { pageTransition(directionOf(initialState, targetState), reduce) },
    ) { p -> Box { content(p) } }
}
