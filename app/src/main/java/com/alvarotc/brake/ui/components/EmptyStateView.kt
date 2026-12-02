package com.alvarotc.brake.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R
import com.alvarotc.brake.core.EmptyState
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Radius

/**
 * A screen with nothing in it yet: the picture floats very slowly, one line says what is missing and why,
 * and [action] (optional) is the one thing to do about it.
 */
@Composable
fun EmptyStateView(
    state: EmptyState,
    modifier: Modifier = Modifier,
    illustrationWidth: Dp = 220.dp,
    action: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val c = Brake.colors
    Column(
        modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IllustrationView(state.illustration, maxWidth = illustrationWidth, idle = IdleMotion.FLOAT)
        Text(stringResource(state.title), Modifier.padding(top = 8.dp), color = c.text, style = BrakeType.subtitle, textAlign = TextAlign.Center)
        Text(stringResource(state.body), Modifier.widthIn(max = 300.dp), color = c.muted, style = BrakeType.body, textAlign = TextAlign.Center)
        if (action != null) Column(Modifier.padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, content = action)
    }
}

/**
 * Placeholder rows while the app list is being read: grey shapes whose opacity breathes between .5 and 1 over 1.2 s.
 * No shimmer. Reduced motion holds them at .75.
 */
@Composable
fun GhostAppRows(modifier: Modifier = Modifier, rows: Int = 7) {
    val reduce = Brake.reduceMotion
    val loading = stringResource(R.string.a11y_loading_apps)
    val pulse = if (reduce) null else rememberInfiniteTransition(label = "ghost").animateFloat(
        0.5f, 1f,
        infiniteRepeatable(tween(1200, easing = BrakeMotion.EaseInOut), RepeatMode.Reverse),
        label = "ghostPulse",
    )
    Column(modifier.semantics { contentDescription = loading; liveRegion = LiveRegionMode.Polite }) {
        repeat(rows) { i ->
            Column(Modifier.fillMaxWidth().panelSlice(first = i == 0, last = i == rows - 1)) {
                if (i > 0) BrakeDivider()
                Row(
                    Modifier.fillMaxWidth().graphicsLayer { alpha = pulse?.value ?: 0.75f }.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GhostBlock(36.dp, 36.dp, Radius.tile)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GhostBlock(widthFor(i).dp, 14.dp, 7.dp)
                        GhostBlock((widthFor(i + 3) * 0.7f).dp, 10.dp, 5.dp)
                    }
                }
            }
        }
    }
}

/** Width of a ghost text line, 120 to 200 dp, varied so the rows do not look stamped. */
private fun widthFor(i: Int): Float = 120f + (i * 37 % 5) * 20f

@Composable
private fun GhostBlock(width: Dp, height: Dp, radius: Dp) {
    Box(Modifier.size(width, height).background(Brake.colors.surfaceHigh, RoundedCornerShape(radius)))
}
