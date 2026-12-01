package com.alvarotc.sleepnfc.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.ui.theme.Cobalt
import com.alvarotc.sleepnfc.ui.theme.DeepCobalt
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType
import com.alvarotc.sleepnfc.ui.theme.Volt
import com.alvarotc.sleepnfc.ui.theme.White

/**
 * Click target with the design's press feedback (scale .97, 120 ms ease-out) and a visible focus ring for keyboards.
 * Reduced motion drops the scale.
 */
@Composable
fun Modifier.sleepClickable(
    onClick: () -> Unit,
    enabled: Boolean = true,
    role: Role = Role.Button,
    shape: Shape = CircleShape,
    pressScale: Float = 0.97f,
    focusColor: Color = Sleep.colors.mark,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val reduce = Sleep.reduceMotion
    val scale by animateFloatAsState(
        if (pressed && enabled && !reduce) pressScale else 1f,
        tween(SleepMotion.PRESS, easing = SleepMotion.EaseOut),
        label = "press",
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (focused) Modifier.border(3.dp, focusColor, shape) else Modifier)
        .clip(shape)
        .clickable(interactionSource = source, indication = null, enabled = enabled, role = role, onClick = onClick)
}

enum class ButtonKind { Danger, Primary, Secondary, OnFlood, OnFloodDeep, Quiet, QuietOnFlood }

@Composable
fun SleepButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
    big: Boolean = false,
    glyph: Glyph? = null,
    block: Boolean = false,
) {
    val colors = Sleep.colors
    val flood = kind == ButtonKind.OnFlood || kind == ButtonKind.OnFloodDeep || kind == ButtonKind.QuietOnFlood
    val quiet = kind == ButtonKind.Quiet || kind == ButtonKind.QuietOnFlood
    val bg: Color
    val fg: Color
    var border: BorderStroke? = null
    if (!enabled && !quiet) {
        bg = Color.Transparent
        fg = if (flood) White.copy(alpha = 0.7f) else colors.muted
        border = BorderStroke(2.dp, if (flood) White.copy(alpha = 0.3f) else colors.line)
    } else when (kind) {
        ButtonKind.Primary -> { bg = Cobalt; fg = White }
        ButtonKind.Danger -> { bg = colors.danger; fg = colors.onDanger }
        ButtonKind.Secondary -> { bg = Color.Transparent; fg = colors.text; border = BorderStroke(2.5.dp, colors.text) }
        ButtonKind.OnFlood -> { bg = White; fg = Cobalt }
        ButtonKind.OnFloodDeep -> { bg = White; fg = DeepCobalt }
        ButtonKind.Quiet -> { bg = Color.Transparent; fg = colors.danger }
        ButtonKind.QuietOnFlood -> { bg = Color.Transparent; fg = White }
    }
    val height = when {
        quiet -> 44.dp
        big -> 68.dp
        else -> 56.dp
    }
    Row(
        modifier
            .then(if (block) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = height)
            .sleepClickable(onClick, enabled, focusColor = if (flood) Volt else colors.mark)
            .background(bg, CircleShape)
            .then(if (border != null) Modifier.border(border, CircleShape) else Modifier)
            .padding(horizontal = if (quiet) 16.dp else 28.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) GlyphIcon(glyph, fg, 22.dp)
        Text(
            text, color = fg, textAlign = TextAlign.Center,
            style = when {
                quiet -> SleepType.buttonQuiet
                big -> SleepType.buttonXl
                else -> SleepType.button
            },
            textDecoration = if (kind == ButtonKind.QuietOnFlood) TextDecoration.Underline else null,
        )
    }
}

@Composable
fun SleepChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, small: Boolean = false) {
    val colors = Sleep.colors
    val bg = androidx.compose.animation.animateColorAsState(
        if (selected) colors.accent else Color.Transparent, tween(SleepMotion.CHIP, easing = SleepMotion.EaseOut), label = "chipBg",
    ).value
    val fg = androidx.compose.animation.animateColorAsState(
        if (selected) colors.onAccent else colors.text, tween(SleepMotion.CHIP, easing = SleepMotion.EaseOut), label = "chipFg",
    ).value
    Row(
        modifier
            .defaultMinSize(minHeight = if (small) 36.dp else 44.dp)
            .sleepClickable(onClick, role = Role.RadioButton, pressScale = 0.95f)
            .background(bg, CircleShape)
            .then(if (selected) Modifier else Modifier.border(2.dp, colors.line, CircleShape))
            .padding(horizontal = if (small) 12.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = fg, style = if (small) SleepType.chipSmall else SleepType.chip)
    }
}
