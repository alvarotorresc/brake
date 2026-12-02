package com.alvarotc.brake.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Radius
import com.alvarotc.brake.ui.theme.Touch

/**
 * Click target with the design's press feedback (scale .97, 120 ms ease-out) and a visible focus ring for keyboards.
 * Reduced motion drops the scale. Pass [source] to read the pressed state from outside.
 */
@Composable
fun Modifier.brakeClickable(
    onClick: () -> Unit,
    enabled: Boolean = true,
    role: Role = Role.Button,
    shape: Shape = Radius.Stadium,
    pressScale: Float = 0.97f,
    focusColor: Color = Brake.colors.mark,
    source: MutableInteractionSource? = null,
): Modifier {
    val own = remember { MutableInteractionSource() }
    val interaction = source ?: own
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val reduce = Brake.reduceMotion
    val scale by animateFloatAsState(
        if (pressed && enabled && !reduce) pressScale else 1f,
        tween(BrakeMotion.PRESS, easing = BrakeMotion.EaseOut),
        label = "press",
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (focused) Modifier.border(3.dp, focusColor, shape) else Modifier)
        .clip(shape)
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = role, onClick = onClick)
}

/**
 * Primary and Danger have the 4 dp lip. Secondary has a 2 dp outline. Quiet is plain ink with an underline.
 * The OnFlood kinds are legacy: the flood palette already turns Primary white, so they behave as Primary and Quiet.
 */
enum class ButtonKind {
    Danger, Primary, Secondary, Quiet,

    @Deprecated("The flood palette already turns Primary white", ReplaceWith("Primary"))
    OnFlood,

    @Deprecated("The flood palette already turns Primary white", ReplaceWith("Primary"))
    OnFloodDeep,

    @Deprecated("Quiet follows the flood palette", ReplaceWith("Quiet"))
    QuietOnFlood,
}

@Suppress("DEPRECATION")
private fun ButtonKind.isQuiet() = this == ButtonKind.Quiet || this == ButtonKind.QuietOnFlood
@Suppress("DEPRECATION")
private fun ButtonKind.isLipped() = this == ButtonKind.Primary || this == ButtonKind.Danger ||
    this == ButtonKind.OnFlood || this == ButtonKind.OnFloodDeep

@Composable
fun BrakeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
    big: Boolean = false,
    icon: Int? = null,
    block: Boolean = false,
) {
    val c = Brake.colors
    val quiet = kind.isQuiet()
    val lipped = kind.isLipped()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduce = Brake.reduceMotion
    val dangerous = kind == ButtonKind.Danger
    val bg: Color
    val fg: Color
    var outline: Color? = null
    var lip: Color? = null
    if (!enabled && !quiet) {
        bg = if (kind == ButtonKind.Secondary) Color.Transparent else c.surfaceHigh
        fg = c.muted
        if (kind == ButtonKind.Secondary) outline = c.line
    } else when {
        dangerous -> { bg = c.danger; fg = c.onDanger; lip = Color(0x47000000) }
        lipped -> { bg = c.accent; fg = c.onAccent; lip = c.accentLip }
        kind == ButtonKind.Secondary -> { bg = Color.Transparent; fg = c.text; outline = c.text }
        else -> { bg = Color.Transparent; fg = c.text }
    }
    val height = when {
        quiet -> Touch.minTouch
        big -> Touch.buttonBig
        else -> Touch.button
    }
    // The face sinks onto the lip on press (fast), then springs back with a small overshoot.
    val sink by animateFloatAsState(
        if (pressed && enabled) 1f else 0f,
        if (pressed || reduce) tween(80, easing = BrakeMotion.EaseOut)
        else spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "sink",
    )
    val tint by animateColorAsState(
        if (pressed && enabled && (quiet || !lipped)) c.surfaceHigh else Color.Transparent,
        tween(100, easing = BrakeMotion.EaseOut), label = "pressTint",
    )
    val lipSpace = if (lipped) Touch.buttonLip else 0.dp
    val sinkDp = if (lipped) Touch.buttonSink else 1.dp
    Box(
        modifier
            .then(if (block) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = height + lipSpace)
            .brakeClickable(onClick, enabled, pressScale = 1f, source = source)
            .drawBehind {
                if (lip != null && enabled) {
                    val h = size.height - Touch.buttonLip.toPx()
                    drawRoundRect(lip, Offset(0f, Touch.buttonLip.toPx()), Size(size.width, h), CornerRadius(h / 2))
                }
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            Modifier
                .then(if (block) Modifier.fillMaxWidth() else Modifier)
                .heightIn(min = height)
                .graphicsLayer { translationY = sink * sinkDp.toPx() }
                .background(bg, Radius.Stadium)
                .background(tint, Radius.Stadium)
                .then(if (outline != null) Modifier.border(2.dp, outline, Radius.Stadium) else Modifier)
                .padding(horizontal = if (quiet) 16.dp else 28.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) PhIcon(icon, fg, 20.dp)
            Text(
                text, color = fg, textAlign = TextAlign.Center,
                style = when {
                    quiet -> BrakeType.buttonQuiet
                    big -> BrakeType.buttonXl
                    else -> BrakeType.button
                },
                textDecoration = if (quiet) TextDecoration.Underline else null,
            )
        }
    }
}

/** Filter chip: 44 dp to look at (40 small), 48 dp to touch. Off state has a 1.5 dp outline at 3:1 or better. */
@Composable
fun BrakeChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, small: Boolean = false) {
    val c = Brake.colors
    val bg by animateColorAsState(if (selected) c.accent else c.surface, tween(BrakeMotion.CHIP, easing = BrakeMotion.EaseOut), label = "chipBg")
    val fg by animateColorAsState(if (selected) c.onAccent else c.text, tween(BrakeMotion.CHIP, easing = BrakeMotion.EaseOut), label = "chipFg")
    val edge by animateColorAsState(if (selected) c.accent else c.outline, tween(BrakeMotion.CHIP, easing = BrakeMotion.EaseOut), label = "chipEdge")
    val visible = if (small) Touch.chipSmall else Touch.chip
    Box(
        modifier
            .heightIn(min = Touch.hit(visible))
            .brakeClickable(onClick, role = Role.RadioButton, pressScale = 0.97f),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .defaultMinSize(minHeight = visible)
                .drawBehind {
                    if (selected) {
                        val lipPx = 2.dp.toPx()
                        drawRoundRect(c.accentLip, Offset(0f, lipPx), size, CornerRadius(size.height / 2))
                    }
                }
                .background(bg, Radius.Stadium)
                .border(1.5.dp, edge, Radius.Stadium)
                .padding(horizontal = if (small) 16.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, color = fg, style = if (small) BrakeType.chipSmall else BrakeType.chip)
        }
    }
}
