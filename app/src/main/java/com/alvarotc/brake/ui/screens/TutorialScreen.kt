package com.alvarotc.brake.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R
import com.alvarotc.brake.core.TutorialNav
import com.alvarotc.brake.i18n.asString
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.BrakeMotion
import com.alvarotc.brake.ui.components.IllustrationView
import com.alvarotc.brake.ui.components.PageMotion
import com.alvarotc.brake.ui.components.Ph
import com.alvarotc.brake.ui.components.PhIcon
import com.alvarotc.brake.ui.components.brakeClickable
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Touch
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * First run, six steps. The pager follows the finger; the buttons scroll it with the same curve. A new step comes in
 * a quarter of the width with a fade and the old one leaves a sixth the other way; with reduced motion they cross-fade
 * in place. Skip and the last button both hand off to what comes next (Setup).
 */
@Composable
fun TutorialScreen(connectionReady: Boolean, onFinish: () -> Unit, modifier: Modifier = Modifier) {
    val pager = rememberPagerState { TutorialNav.steps.size }
    val scope = rememberCoroutineScope()
    val reduce = Brake.reduceMotion
    val c = Brake.colors

    fun goTo(index: Int) {
        scope.launch {
            val spec = tween<Float>(if (reduce) PageMotion.FADE_IN else PageMotion.SLIDE, easing = BrakeMotion.Drawer)
            pager.animateScrollToPage(index, animationSpec = spec)
        }
    }
    // Back steps back through the tutorial, and leaves the app only from the first step.
    BackHandler(enabled = !TutorialNav.isFirst(pager.currentPage)) { TutorialNav.back(pager.currentPage)?.let(::goTo) }

    Column(modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding()) {
        TutorialBar(pager, onBack = { TutorialNav.back(pager.currentPage)?.let(::goTo) }, onSkip = onFinish)
        HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1) { page ->
            StepPage(page, pager, reduce)
        }
        BrakeButton(
            stringResource(TutorialNav.primaryLabel(pager.currentPage, connectionReady)),
            onClick = { TutorialNav.next(pager.currentPage)?.let(::goTo) ?: onFinish() },
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp, top = 8.dp),
            big = true, block = true,
        )
    }
}

/** Back (hidden on the first step but still taking its space), the stretching dots, and Skip. */
@Composable
private fun TutorialBar(pager: PagerState, onBack: () -> Unit, onSkip: () -> Unit) {
    val c = Brake.colors
    val first = TutorialNav.isFirst(pager.currentPage)
    val backLabel = stringResource(R.string.a11y_back)
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(Touch.minTouch).alpha(if (first) 0f else 1f)
                .then(if (first) Modifier.clearAndSetSemantics { } else Modifier.semantics { contentDescription = backLabel })
                .brakeClickable(onBack, enabled = !first),
            contentAlignment = Alignment.Center,
        ) { PhIcon(Ph.CaretLeft, c.text, 24.dp) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { StepDots(pager.currentPage) }
        Box(Modifier.height(Touch.minTouch).brakeClickable(onSkip).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.tut_skip), color = c.text, style = BrakeType.buttonQuiet, textDecoration = TextDecoration.Underline)
        }
    }
}

/** One dot per step. The current one stretches from 8 to 24 dp, the ones behind keep the accent, a little softer. */
@Composable
private fun StepDots(current: Int) {
    val c = Brake.colors
    val progress = TutorialNav.progressLabel(current).asString()
    val reduce = Brake.reduceMotion
    Row(
        Modifier.clearAndSetSemantics { contentDescription = progress; liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TutorialNav.steps.indices.forEach { i ->
            val width by animateDpAsState(
                if (i == current) 24.dp else 8.dp, tween(if (reduce) 0 else PageMotion.SLIDE, easing = BrakeMotion.Drawer), label = "dotWidth",
            )
            val color by animateColorAsState(
                when {
                    i == current -> c.accent
                    i < current -> c.accent.copy(alpha = 0.45f)
                    else -> c.outline
                },
                tween(PageMotion.FADE_IN, easing = BrakeMotion.EaseOut), label = "dotColor",
            )
            Box(Modifier.size(width, 8.dp).background(color, CircleShape))
        }
    }
}

@Composable
private fun StepPage(page: Int, pager: PagerState, reduce: Boolean) {
    val c = Brake.colors
    val step = TutorialNav.steps[page]
    // The entrance plays once, the first time the step is the current one.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage) { if (pager.currentPage == page) entered = true }
    // Distance of this page from the centre in pages: 0 centred, +1 one page to the left, -1 one to the right.
    fun offset() = (pager.currentPage - page) + pager.currentPageOffsetFraction
    Column(
        Modifier.fillMaxSize()
            .graphicsLayer {
                val o = offset()
                // The pager moves pages one full width. The design wants the incoming page to travel a quarter and the
                // outgoing one a sixth, so each page cancels the rest. Reduced motion cancels all of it: a plain fade.
                val natural = -o * size.width
                val wanted = when {
                    reduce -> 0f
                    o < 0f -> -o * size.width / 4f
                    else -> -o * size.width / 6f
                }
                translationX = wanted - natural
                alpha = (1f - abs(o)).coerceIn(0f, 1f)
            }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IllustrationView(step.illustration, enter = entered, maxWidth = 320.dp)
        Text(stringResource(step.title), Modifier.fillMaxWidth().padding(top = 24.dp), color = c.text, style = BrakeType.page)
        Text(stringResource(step.body), Modifier.fillMaxWidth().padding(top = 12.dp), color = c.muted, style = BrakeType.body)
    }
}
