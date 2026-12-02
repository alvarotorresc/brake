package com.alvarotc.brake.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Marigold
import com.alvarotc.brake.ui.theme.OnMarigold
import com.alvarotc.brake.ui.theme.Touch

/**
 * Unlocked, LockedCard (the key, marigold), LockedApp, Ok (done, with a check), Off (quiet outline: not on, not wrong),
 * Working (something is in progress: soft accent with a pulsing dot) and Error. Red is for failures only.
 */
enum class PillKind { Unlocked, LockedCard, LockedApp, Ok, Off, Working, Error }

/** A real status, never decoration: lock state or connection. */
@Composable
fun StatusPill(kind: PillKind, text: String, modifier: Modifier = Modifier) {
    val c = Brake.colors
    val bg: Color
    val fg: Color
    var outline: Color? = null
    var outlineWidth = 2.dp
    when (kind) {
        PillKind.Unlocked -> { bg = Color.Transparent; fg = c.text; outline = c.text }
        PillKind.LockedCard -> { bg = Marigold; fg = OnMarigold }
        PillKind.LockedApp -> { bg = c.accent; fg = c.onAccent }
        PillKind.Ok -> { bg = c.surfaceHigh; fg = c.text }
        PillKind.Off -> { bg = Color.Transparent; fg = c.muted; outline = c.outline; outlineWidth = 1.5.dp }
        PillKind.Working -> { bg = c.accentSoft; fg = c.onAccentSoft }
        PillKind.Error -> { bg = Color.Transparent; fg = c.danger; outline = c.danger }
    }
    Row(
        modifier
            .defaultMinSize(minHeight = Touch.pill)
            .background(bg, CircleShape)
            .then(if (outline != null) Modifier.border(outlineWidth, outline, CircleShape) else Modifier)
            .padding(start = 12.dp, end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (kind) {
            PillKind.Ok -> PhIcon(Ph.Check, fg, 16.dp)
            PillKind.Working -> WorkingDot(fg)
            PillKind.LockedCard -> PhIcon(Ph.Key, fg, 16.dp)
            PillKind.LockedApp -> PhIcon(Ph.Lock, fg, 16.dp)
            PillKind.Error -> PhIcon(Ph.Warning, fg, 16.dp)
            else -> Unit
        }
        Text(text, color = fg, style = BrakeType.pill, maxLines = 1)
    }
}

/** 8 dp dot that breathes while something is in progress. Static with reduced motion. */
@Composable
private fun WorkingDot(color: Color) {
    val reduce = Brake.reduceMotion
    val alpha by rememberInfiniteTransition(label = "working").animateFloat(
        initialValue = 1f, targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Reverse), label = "workingAlpha",
    )
    Box(Modifier.size(8.dp).graphicsLayer { this.alpha = if (reduce) 1f else alpha }.background(color, CircleShape))
}
