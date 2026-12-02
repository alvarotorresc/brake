package com.alvarotc.brake.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.Busy
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.Pending
import com.alvarotc.brake.R
import com.alvarotc.brake.UiState
import com.alvarotc.brake.core.LockState
import com.alvarotc.brake.core.StatsFormat
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.BrakeMotion
import com.alvarotc.brake.ui.components.LockHero
import com.alvarotc.brake.ui.components.Ph
import com.alvarotc.brake.ui.components.formatElapsed
import com.alvarotc.brake.ui.components.heroLocked
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Marigold

/** What the text under the hero says. The hero itself only shows open or shut; this carries the detail. */
enum class CaptionKind { Ready, NoCard, NfcOff, NoNfc, Busy, Paused, Timed, Ending, Locked }

/** Pure choice of caption. [msLeft] is the time left of a timed lock, null when the lock has no end. */
fun captionKind(
    state: LockState, busy: Busy, nfcAvailable: Boolean, nfcEnabled: Boolean, hasCard: Boolean, paused: Boolean, msLeft: Long?,
): CaptionKind = when {
    busy != Busy.NONE -> CaptionKind.Busy
    state == LockState.UNLOCKED -> when {
        !nfcAvailable -> CaptionKind.NoNfc
        !nfcEnabled -> CaptionKind.NfcOff
        !hasCard -> CaptionKind.NoCard
        else -> CaptionKind.Ready
    }
    paused -> CaptionKind.Paused
    msLeft == null -> CaptionKind.Locked
    msLeft > 0 -> CaptionKind.Timed
    else -> CaptionKind.Ending
}

/** The hero and its text. The pair and NFC dead ends get a button here instead of a hint to go elsewhere. */
@Composable
fun HomeHero(
    state: UiState,
    vm: MainViewModel,
    elapsed: Long?,
    pausedUntil: Long?,
    nowMs: Long,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = Brake.colors
    val snap = state.snapshot
    val ls = snap.state
    val zone = remember { java.time.ZoneId.systemDefault() }
    val context = LocalContext.current
    val locked = heroLocked(ls, paused = pausedUntil != null)
    val canTap = state.nfcAvailable && state.nfcEnabled && snap.card != null
    val endsAt = snap.lockEndsAtMillis.takeIf { ls != LockState.UNLOCKED }
    val msLeft = endsAt?.let { it - nowMs }
    val kind = captionKind(ls, state.busy, state.nfcAvailable, state.nfcEnabled, snap.card != null, pausedUntil != null, msLeft)
    val rise = with(LocalDensity.current) { 6.dp.roundToPx() }
    val reduce = Brake.reduceMotion

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        LockHero(
            locked = locked,
            canTap = canTap,
            // Cobalt on paper, lighter cobalt on graphite, white on the flood: the accent role already does that.
            bodyColor = colors.accent,
            shackleColor = Marigold,
            description = stringResource(
                when {
                    pausedUntil != null -> R.string.home_hero_paused_desc
                    ls == LockState.UNLOCKED -> R.string.home_hero_unlocked_desc
                    ls == LockState.LOCKED_APP -> R.string.home_hero_locked_app_desc
                    else -> R.string.home_hero_locked_key_desc
                },
            ),
            size = size,
        )
        AnimatedContent(
            kind,
            Modifier.padding(top = 14.dp),
            transitionSpec = {
                // New text rises 6 px as it fades in (240 ms); with reduced motion it only fades (200 ms).
                val enter = if (reduce) fadeIn(tween(BrakeMotion.CROSSFADE)) else
                    fadeIn(tween(240, easing = BrakeMotion.EaseOut)) + slideInVertically(tween(240, easing = BrakeMotion.EaseOut)) { rise }
                ContentTransform(enter, fadeOut(tween(100)))
            },
            label = "heroCaption",
        ) { k ->
            Column(
                Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                when (k) {
                    CaptionKind.Ready -> Text(stringResource(R.string.home_tap_to_lock), color = colors.text, style = BrakeType.row)
                    CaptionKind.NoNfc -> Caption(R.string.home_no_nfc, R.string.home_no_nfc_sub)
                    CaptionKind.NfcOff -> {
                        Caption(R.string.home_nfc_off, R.string.home_nfc_off_sub)
                        BrakeButton(stringResource(R.string.home_open_nfc_settings), { openNfcSettings(context) }, Modifier.padding(top = 8.dp), icon = Ph.Contactless)
                    }
                    CaptionKind.NoCard -> {
                        Caption(R.string.home_no_key, R.string.home_no_key_sub)
                        BrakeButton(stringResource(R.string.home_pair_key), { vm.setPending(Pending.PAIR) }, Modifier.padding(top = 8.dp), icon = Ph.Key)
                    }
                    CaptionKind.Busy -> Caption(if (state.busy == Busy.LOCKING) R.string.home_locking else R.string.home_unlocking, R.string.home_one_moment)
                    CaptionKind.Paused -> if (pausedUntil != null) {
                        Text(StatsFormat.remaining(pausedUntil - nowMs), color = colors.text, style = BrakeType.timer)
                        Text(stringResource(R.string.home_paused_back, StatsFormat.clock(pausedUntil, zone)), color = colors.muted, style = BrakeType.label)
                    }
                    CaptionKind.Timed -> if (endsAt != null && msLeft != null) {
                        Text(StatsFormat.remaining(msLeft), color = colors.text, style = BrakeType.timer)
                        Text(stringResource(R.string.home_timed_left, StatsFormat.clock(endsAt, zone)), color = colors.muted, style = BrakeType.label)
                    }
                    CaptionKind.Ending -> Caption(R.string.home_ending, R.string.home_one_moment)
                    CaptionKind.Locked -> {
                        val sinceClock = snap.lockedAtMillis?.let { StatsFormat.clock(it, zone) }
                        Text(stringResource(R.string.home_locked), color = colors.text, style = BrakeType.ringTitle)
                        if (sinceClock != null) {
                            Text(
                                if (elapsed != null) stringResource(R.string.home_since_elapsed, sinceClock, formatElapsed(elapsed))
                                else stringResource(R.string.home_since, sinceClock),
                                color = colors.muted, style = BrakeType.label, textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Caption(@StringRes title: Int, @StringRes sub: Int) {
    val c = Brake.colors
    Text(stringResource(title), color = c.text, style = BrakeType.ringTitle)
    Text(stringResource(sub), Modifier.widthIn(max = 240.dp), color = c.muted, style = BrakeType.label, textAlign = TextAlign.Center)
}

/** Opens the system NFC page; a phone without that screen gets the wireless settings instead. */
private fun openNfcSettings(context: Context) {
    val screens = listOf(Settings.ACTION_NFC_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS)
    for (action in screens) {
        try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
            // Try the next screen; with none left the text above still says what to do.
        }
    }
}
