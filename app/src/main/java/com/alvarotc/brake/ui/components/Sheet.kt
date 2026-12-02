package com.alvarotc.brake.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.Radius
import com.alvarotc.brake.ui.theme.Space

private val SheetShape = Radius.Sheet

/**
 * Bottom sheet host. [item] non-null shows the sheet (500 ms in, 300 ms out, drawer curve, scrim 400 ms).
 * The last item stays rendered while the sheet leaves. [onDismiss] null means the sheet cannot be dismissed
 * by tapping outside or Back. Reduced motion: fade only.
 */
@Composable
fun <T : Any> BrakeSheetHost(
    item: T?,
    onDismiss: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    val reduce = Brake.reduceMotion
    val c = Brake.colors
    var shown by remember { mutableStateOf<T?>(null) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(item) {
        if (item != null) {
            shown = item
            progress.animateTo(
                1f,
                if (reduce) tween(BrakeMotion.CROSSFADE, easing = LinearEasing) else tween(BrakeMotion.SHEET_IN, easing = BrakeMotion.Drawer),
            )
        } else if (shown != null) {
            progress.animateTo(
                0f,
                if (reduce) tween(BrakeMotion.CROSSFADE, easing = LinearEasing) else tween(BrakeMotion.SHEET_OUT, easing = BrakeMotion.Drawer),
            )
            shown = null
        }
    }
    val current = shown ?: return
    BackHandler(enabled = item != null) { onDismiss?.invoke() }
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .background(c.scrim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = onDismiss != null) { onDismiss?.invoke() },
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .graphicsLayer {
                    if (reduce) alpha = progress.value else translationY = (1f - progress.value) * size.height
                }
                .clip(SheetShape)
                .background(c.surface)
                .then(if (c.hairline) Modifier.border(1.dp, c.line, SheetShape) else Modifier)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = Space.screen, end = Space.screen, top = Space.section, bottom = Space.section),
        ) {
            // No drag handle: the sheet does not follow a finger, so a grabber would promise something it does not do.
            content(current)
        }
    }
}
