package com.alvarotc.brake.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.Pending
import com.alvarotc.brake.R
import com.alvarotc.brake.core.Illustration
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.BrakeMotion
import com.alvarotc.brake.ui.components.ButtonKind
import com.alvarotc.brake.ui.components.IdleMotion
import com.alvarotc.brake.ui.components.IllustrationView
import com.alvarotc.brake.ui.components.Ph
import com.alvarotc.brake.ui.components.PhIcon
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType

/**
 * Sheet body for every flow that waits for a key tap. While waiting it shows the waiting illustration; when [done]
 * (a key was just paired) the picture and text cross-fade to the success moment, and the view model closes the sheet
 * about 450 ms later.
 */
@Composable
fun ColumnScope.PairCardSheetContent(pending: Pending, done: Boolean, onCancel: () -> Unit) {
    val reduce = Brake.reduceMotion
    AnimatedContent(
        targetState = done,
        transitionSpec = { fadeIn(tween(CONTENT_FADE_MILLIS)) togetherWith fadeOut(tween(CONTENT_FADE_MILLIS)) },
        label = "pairContent",
    ) { paired ->
        Column {
            if (paired) PairSuccess(reduce) else PairWaiting(pending, onCancel)
        }
    }
}

@Composable
private fun ColumnScope.PairWaiting(pending: Pending, onCancel: () -> Unit) {
    val c = Brake.colors
    val (title, sub) = when (pending) {
        Pending.PAIR -> R.string.pair_title to R.string.pair_body
        Pending.REGENERATE -> R.string.settings_new_codes to R.string.pair_regenerate_body
        Pending.REMOVE_OWNER -> R.string.settings_remove_owner to R.string.pair_remove_owner_body
        Pending.AUTHORIZE_REPAIR -> R.string.pair_replace_title to R.string.pair_replace_body
        Pending.NONE -> null to null
    }
    Text(title?.let { stringResource(it) }.orEmpty(), color = c.text, style = BrakeType.title)
    Text(sub?.let { stringResource(it) }.orEmpty(), Modifier.padding(top = 4.dp), color = c.muted, style = BrakeType.body)
    IllustrationView(
        Illustration.PAIR_WAITING, Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp, bottom = 8.dp),
        maxWidth = 220.dp, idle = IdleMotion.FLOAT,
    )
    Listening(Modifier.padding(bottom = 14.dp))
    if (pending == Pending.PAIR) KeyTypes(Modifier.padding(bottom = 18.dp))
    BrakeButton(stringResource(R.string.pair_cancel), onCancel, kind = ButtonKind.Secondary, block = true)
}

/** Which things can be a key, so nobody goes looking for a special card. */
@Composable
private fun KeyTypes(modifier: Modifier = Modifier) {
    val c = Brake.colors
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        IllustrationView(Illustration.PAIR_KEY_TYPES, Modifier.size(88.dp), maxWidth = 88.dp)
        Text(stringResource(R.string.pair_key_types), Modifier.weight(1f), color = c.muted, style = BrakeType.bodySmall)
    }
}

/** The key landed: the illustration settles and a check springs in from .6 (damping .5, medium-low stiffness). */
@Composable
private fun ColumnScope.PairSuccess(reduce: Boolean) {
    val c = Brake.colors
    val pairedLabel = stringResource(R.string.pair_done_title)
    val check = remember { Animatable(if (reduce) 1f else 0.6f) }
    LaunchedEffect(Unit) {
        if (!reduce) check.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
    }
    Text(pairedLabel, color = c.text, style = BrakeType.title)
    Text(stringResource(R.string.pair_done_body), Modifier.padding(top = 4.dp), color = c.muted, style = BrakeType.body)
    Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp, bottom = 8.dp)) {
        IllustrationView(Illustration.PAIR_SUCCESS, maxWidth = 220.dp)
        Box(
            Modifier.align(Alignment.BottomEnd).padding(12.dp).size(52.dp)
                .graphicsLayer { scaleX = check.value; scaleY = check.value; alpha = ((check.value - 0.6f) / 0.4f).coerceIn(0f, 1f) }
                .background(c.accent, CircleShape)
                .semantics { contentDescription = pairedLabel },
            contentAlignment = Alignment.Center,
        ) { PhIcon(Ph.Check, c.onAccent, 28.dp) }
    }
}

private const val CONTENT_FADE_MILLIS = 150

@Composable
private fun Listening(modifier: Modifier = Modifier) {
    val c = Brake.colors
    val reduce = Brake.reduceMotion
    val blink = if (reduce) null else rememberInfiniteTransition(label = "listen").animateFloat(
        1f, 0.25f,
        infiniteRepeatable(tween(800, easing = BrakeMotion.EaseInOut), RepeatMode.Reverse),
        label = "blink",
    )
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).graphicsLayer { alpha = blink?.value ?: 1f }.background(c.mark, CircleShape))
        Text(stringResource(R.string.pair_listening), color = c.text, style = BrakeType.row)
    }
}
