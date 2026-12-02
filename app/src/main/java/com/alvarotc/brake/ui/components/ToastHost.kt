package com.alvarotc.brake.ui.components

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R
import com.alvarotc.brake.core.MessageAction
import com.alvarotc.brake.core.QueuedToast
import com.alvarotc.brake.core.ToastQueue
import com.alvarotc.brake.core.UiMessage
import com.alvarotc.brake.core.swipeDismisses
import com.alvarotc.brake.core.toastDurationMillis
import com.alvarotc.brake.i18n.asString
import com.alvarotc.brake.ui.theme.AccentLight
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Marigold
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Holds the [ToastQueue] for the host. Messages arrive from the view model; the host shows them one by one. */
@Stable
class ToastHostState {
    var queue by mutableStateOf(ToastQueue())
        private set
    private var nextId = 0L

    fun show(message: UiMessage) {
        queue = queue.offer(nextId++, message)
    }

    fun dismiss(id: Long) {
        queue = queue.dismiss(id)
    }

    fun advance() {
        queue = queue.advance()
    }
}

private const val ENTER_MS = 220
private const val EXIT_MS = 160
private const val REDUCED_IN_MS = 150
private const val REDUCED_OUT_MS = 120
private const val FLY_MS = 180

/**
 * Floating message at the bottom, over the content (it does not push it). One at a time, enters sliding up and
 * fading in, leaves by itself after 4 s (6 s with an action or an error), or by swiping or tapping it.
 * The timer waits while a finger is on it. Place it in a Box that covers the screen, aligned to the bottom, with the
 * bottom padding of the navigation bar. Reduced motion: fade only.
 */
@Composable
fun BrakeToastHost(
    host: ToastHostState, onAction: (MessageAction) -> Unit, onGone: (UiMessage) -> Unit, modifier: Modifier = Modifier,
) {
    val queue = host.queue
    val current = queue.current
    val reduce = Brake.reduceMotion
    val density = LocalDensity.current
    // The last toast stays composed while it leaves, so the exit has something to animate.
    var shown by remember { mutableStateOf(current) }
    if (current != null && current != shown) shown = current

    // The next one waits until the previous has gone, so two never overlap.
    LaunchedEffect(current == null, queue.pending.isNotEmpty()) {
        if (current == null && queue.pending.isNotEmpty()) {
            delay((if (reduce) REDUCED_OUT_MS else EXIT_MS) + 40L)
            host.advance()
        }
    }

    val slideIn = with(density) { 16.dp.roundToPx() }
    val slideOut = with(density) { 8.dp.roundToPx() }
    AnimatedVisibility(
        visible = current != null,
        modifier = modifier,
        enter = if (reduce) fadeIn(tween(REDUCED_IN_MS))
        else fadeIn(tween(ENTER_MS, easing = BrakeMotion.EaseOut)) + slideInVertically(tween(ENTER_MS, easing = BrakeMotion.EaseOut)) { slideIn },
        exit = if (reduce) fadeOut(tween(REDUCED_OUT_MS))
        else fadeOut(tween(EXIT_MS)) + slideOutVertically(tween(EXIT_MS)) { slideOut },
    ) {
        shown?.let { toast ->
            BrakeToast(toast, onDismiss = { host.dismiss(toast.id); onGone(toast.message) }, onAction = onAction)
        }
    }
}

@Composable
private fun BrakeToast(toast: QueuedToast, onDismiss: () -> Unit, onAction: (MessageAction) -> Unit) {
    val c = Brake.colors
    val message = toast.message
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(20.dp)
    // Inverted surface (B2): ink in light, paper in dark; the flood does not tint it. The action is marigold on the
    // dark toast and cobalt on the light one, both over 4.5:1.
    val bg = c.text
    val fg = c.background
    val actionColor = if (c.dark) AccentLight else Marigold

    var pressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val left = remember(toast.id) { mutableFloatStateOf(1f) }
    val dx = remember(toast.id) { Animatable(0f) }
    val dy = remember(toast.id) { Animatable(0f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val dismiss by androidx.compose.runtime.rememberUpdatedState(onDismiss)
    val dismissLabel = stringResource(R.string.a11y_dismiss)

    // Timer. Frames drive it so it holds still while a finger is down and never runs while the app is away.
    LaunchedEffect(toast.id) {
        val total = toastDurationMillis(message) { recommendedTimeout(context, it) }
        var remaining = total.toFloat()
        var last = withFrameMillis { it }
        while (remaining > 0f) {
            val now = withFrameMillis { it }
            if (!pressed && !dragging) remaining -= (now - last)
            last = now
            left.floatValue = (remaining / total).coerceIn(0f, 1f)
        }
        dismiss()
    }

    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .onSizeChanged { size = it }
            .graphicsLayer {
                translationX = dx.value
                translationY = dy.value
                val travel = maxOf(abs(dx.value) / (size.width.coerceAtLeast(1)), dy.value / (size.height.coerceAtLeast(1) * 2f))
                alpha = (1f - travel).coerceIn(0f, 1f)
            }
            .shadow(6.dp, shape)
            .clip(shape)
            .background(bg)
            .pointerInput(toast.id) {
                detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false }, onTap = { dismiss() })
            }
            .pointerInput(toast.id) {
                var startedAt = 0L
                detectDragGestures(
                    onDragStart = { dragging = true; startedAt = System.currentTimeMillis() },
                    onDrag = { change, amount ->
                        change.consume()
                        scope.launch {
                            dx.snapTo(dx.value + amount.x)
                            // Down follows the finger; up gives way with friction, so it never hits a wall.
                            dy.snapTo(dy.value + if (dy.value + amount.y < 0f || amount.y < 0f) amount.y * 0.25f else amount.y)
                            if (dy.value < 0f) dy.snapTo(0f)
                        }
                    },
                    onDragEnd = {
                        scope.launch {
                            val elapsed = System.currentTimeMillis() - startedAt
                            val horizontal = abs(dx.value) >= abs(dy.value)
                            val distance = if (horizontal) dx.value else dy.value
                            val extent = if (horizontal) size.width.toFloat() else size.height.toFloat()
                            if (swipeDismisses(distance, extent, elapsed)) {
                                // Leaves the way it was pushed, then the queue moves on.
                                if (horizontal) dx.animateTo(if (dx.value > 0) size.width * 1.2f else -size.width * 1.2f, tween(FLY_MS, easing = BrakeMotion.EaseOut))
                                else dy.animateTo(size.height * 2f, tween(FLY_MS, easing = BrakeMotion.EaseOut))
                                dragging = false
                                dismiss()
                            } else {
                                launch { dx.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 400f)) }
                                dy.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 400f))
                                dragging = false
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            launch { dx.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 400f)) }
                            dy.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 400f))
                            dragging = false
                        }
                    },
                )
            }
            .semantics { customActions = listOf(CustomAccessibilityAction(dismissLabel) { dismiss(); true }) },
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = if (message.action == null) 16.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                message.text.asString(),
                Modifier.weight(1f).padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = fg, style = BrakeType.bodySmall,
            )
            message.action?.let { action ->
                Box(
                    Modifier
                        .heightIn(min = 48.dp).widthIn(min = 48.dp)
                        .brakeClickable(onClick = { onAction(action); dismiss() }, shape = RoundedCornerShape(16.dp), focusColor = actionColor)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(action.label), color = actionColor, style = BrakeType.chip)
                }
            }
        }
        if (message.action != null) {
            // Time left, only where there is an action to decide about.
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp)
                    .graphicsLayer { scaleX = left.floatValue; transformOrigin = TransformOrigin(0f, 0.5f) }
                    .background(actionColor.copy(alpha = 0.75f)),
            )
        }
    }
}

/** The system may ask for more time (users of TalkBack, switch access, a long timeout setting). Never less than [base]. */
private fun recommendedTimeout(context: Context, base: Int): Int {
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return base
    return am.getRecommendedTimeoutMillis(
        base,
        AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS,
    )
}
