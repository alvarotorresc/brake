package com.alvarotc.brake.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.Busy
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.R
import com.alvarotc.brake.UiState
import com.alvarotc.brake.core.ErrorScope
import com.alvarotc.brake.core.LockOrigin
import com.alvarotc.brake.core.LockState
import com.alvarotc.brake.core.PauseRules
import com.alvarotc.brake.core.Reason
import com.alvarotc.brake.core.StatsFormat
import com.alvarotc.brake.core.isLocked
import com.alvarotc.brake.help.Concept
import com.alvarotc.brake.help.InfoButton
import com.alvarotc.brake.i18n.asString
import com.alvarotc.brake.ui.components.AppTile
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.BrakeChip
import com.alvarotc.brake.ui.components.BrakeMotion
import com.alvarotc.brake.ui.components.BrakePanel
import com.alvarotc.brake.ui.components.ButtonKind
import com.alvarotc.brake.ui.components.CodeField
import com.alvarotc.brake.ui.components.CountTile
import com.alvarotc.brake.ui.components.ErrorBlock
import com.alvarotc.brake.ui.components.LogoMark
import com.alvarotc.brake.ui.components.Ph
import com.alvarotc.brake.ui.components.PhIcon
import com.alvarotc.brake.ui.components.PillKind
import com.alvarotc.brake.ui.components.StatusPill
import com.alvarotc.brake.ui.components.heroLocked
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Marigold
import com.alvarotc.brake.ui.theme.Space
import kotlinx.coroutines.delay

@Composable
fun AppBar(title: String, modifier: Modifier = Modifier, page: Boolean = false, mark: @Composable (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().height(56.dp).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        mark?.invoke()
        Text(title, color = Brake.colors.text, style = if (page) BrakeType.page else BrakeType.brand)
    }
}

@Composable
fun HomeScreen(state: UiState, vm: MainViewModel, modifier: Modifier = Modifier, onCustomDuration: () -> Unit = {}) {
    val snap = state.snapshot
    val ls = snap.state
    val locked = ls.isLocked
    val colors = Brake.colors
    val elapsed by rememberElapsed(snap.lockedAtMillis)
    val zone = remember { java.time.ZoneId.systemDefault() }
    val nowMs = clockNow(snap.lockedAtMillis, elapsed)
    val pausedUntil = snap.pauseUntilMillis?.takeIf { snap.isPaused(nowMs) }
    val endsAt = snap.lockEndsAtMillis.takeIf { locked }
    // The countdown reached zero with the app open: end the lock now instead of waiting for the alarm.
    val countdownDone = endsAt != null && elapsed != null && snap.lockedAtMillis!! + elapsed!! >= endsAt
    LaunchedEffect(countdownDone) { if (countdownDone) vm.onTimerElapsed() }
    // Same for the pause: the apps lock again now, not at the next alarm.
    val pauseDone = locked && snap.pauseUntilMillis != null && pausedUntil == null
    LaunchedEffect(pauseDone) { if (pauseDone) vm.onTimerElapsed() }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LogoMark(heroLocked(ls, paused = pausedUntil != null), 28.dp)
            Text(stringResource(R.string.app_name), color = colors.text, style = BrakeType.brand)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val heroSize = minOf(170.dp, (maxHeight - 500.dp).coerceAtLeast(120.dp))
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).defaultMinSize(minHeight = maxHeight).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                AnimatedContent(ls, transitionSpec = fadeSwap(), label = "head") { s ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.Start) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                when (s) {
                                    LockState.UNLOCKED -> PillKind.Unlocked
                                    LockState.LOCKED_APP -> PillKind.LockedApp
                                    LockState.LOCKED_NFC -> PillKind.LockedCard
                                },
                                stringResource(
                                    if (pausedUntil != null) R.string.home_pill_paused else when (s) {
                                        LockState.UNLOCKED -> R.string.home_pill_unlocked
                                        LockState.LOCKED_APP -> when (snap.lockOrigin) {
                                            LockOrigin.SCHEDULE -> R.string.home_pill_scheduled
                                            LockOrigin.DURATION -> R.string.home_pill_timed
                                            LockOrigin.MANUAL -> R.string.home_pill_locked_app
                                        }
                                        LockState.LOCKED_NFC -> R.string.home_pill_locked_key
                                    },
                                ),
                            )
                            if (s != LockState.UNLOCKED) InfoButton(Concept.LOCK_TYPES, Modifier.padding(start = 4.dp).offset(y = (-2).dp), height = 32.dp)
                        }
                        Text(
                            stringResource(
                                if (pausedUntil != null) R.string.home_head_paused else when (s) {
                                    LockState.UNLOCKED -> R.string.home_head_unlocked
                                    LockState.LOCKED_APP -> R.string.home_head_locked_app
                                    LockState.LOCKED_NFC -> R.string.home_head_locked_key
                                },
                            ),
                            color = colors.text, style = BrakeType.display,
                        )
                        Text(
                            if (pausedUntil != null) stringResource(R.string.home_body_paused, StatsFormat.clock(pausedUntil, zone)) else when (s) {
                                LockState.UNLOCKED -> stringResource(R.string.home_body_unlocked)
                                LockState.LOCKED_APP ->
                                    if (endsAt != null) {
                                        pluralStringResource(
                                            R.plurals.home_body_locked_app_until, snap.blocked.size,
                                            snap.activeProfile.name, snap.blocked.size, StatsFormat.clock(endsAt, zone),
                                        )
                                    } else {
                                        pluralStringResource(R.plurals.home_body_locked_app, snap.blocked.size, snap.activeProfile.name, snap.blocked.size)
                                    }
                                LockState.LOCKED_NFC -> stringResource(R.string.home_body_locked_key)
                            },
                            Modifier.widthIn(max = 280.dp), color = colors.muted, style = BrakeType.body,
                        )
                    }
                }

                HomeHero(state, vm, elapsed, pausedUntil, nowMs, heroSize, Modifier.padding(vertical = 18.dp))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    state.blockingError?.takeIf { it.scope == ErrorScope.HOME }?.let { error ->
                        ErrorBlock(error.title.asString()) {
                            Text(error.body.asString(), color = colors.text, style = BrakeType.bodySmall)
                            if (error.retry) {
                                BrakeButton(stringResource(R.string.msg_action_try_again), vm::retry, kind = ButtonKind.Secondary, modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                    }
                    if (snap.failedPackages.isNotEmpty()) {
                        ErrorBlock(stringResource(R.string.home_failed_packages)) {
                            snap.failedPackages.forEach { Text(it, color = colors.text, style = BrakeType.code) }
                        }
                    }
                    AnimatedContent(ls, transitionSpec = fadeSwap(), label = "low") { s ->
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            when (s) {
                                LockState.UNLOCKED -> UnlockedLow(state, vm, onCustomDuration)
                                LockState.LOCKED_APP -> LockedAppLow(state, vm, nowMs)
                                LockState.LOCKED_NFC -> LockedCardLow(state, vm, nowMs)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun <S> fadeSwap(): androidx.compose.animation.AnimatedContentTransitionScope<S>.() -> androidx.compose.animation.ContentTransform = {
    (fadeIn(tween(BrakeMotion.CROSSFADE, delayMillis = 60)) togetherWith fadeOut(tween(120))) using SizeTransform(clip = false)
}

private val DurationChoices = listOf(
    "30m" to 30 * 60_000L, "1h" to 3_600_000L, "2h" to 2 * 3_600_000L, "4h" to 4 * 3_600_000L, "8h" to 8 * 3_600_000L,
)

/** The wall clock, kept in step with the once-a-second [elapsed] tick that already runs while locked. */
private fun clockNow(lockedAt: Long?, elapsed: Long?): Long =
    if (lockedAt != null && elapsed != null) lockedAt + elapsed else System.currentTimeMillis()

/** Seconds-aligned live elapsed time, or null when the lock has no recorded start. */
@Composable
private fun rememberElapsed(lockedAt: Long?): androidx.compose.runtime.State<Long?> =
    produceState<Long?>(null, lockedAt) {
        if (lockedAt == null) {
            value = null
        } else {
            while (true) {
                val ms = (System.currentTimeMillis() - lockedAt).coerceAtLeast(0L)
                value = ms
                delay(1000L - ms % 1000L)
            }
        }
    }

@Composable
private fun UnlockedLow(state: UiState, vm: MainViewModel, onCustomDuration: () -> Unit) {
    val c = Brake.colors
    val snap = state.snapshot
    val selected = state.selectedProfile
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.home_profile), color = c.muted, style = BrakeType.label)
        Text(if (snap.card != null) stringResource(R.string.home_key_locks, snap.defaultProfile.name) else stringResource(R.string.home_lock_from_here), color = c.muted, style = BrakeType.label)
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        snap.profiles.forEach { p -> BrakeChip(p.name, selected = p.id == selected.id, onClick = { vm.selectProfile(p.id) }) }
    }
    Text(
        if (selected.apps.isEmpty()) stringResource(R.string.home_no_apps_yet, selected.name)
        else pluralStringResource(R.plurals.home_pauses_apps, selected.apps.size, selected.name, selected.apps.size),
        Modifier.padding(horizontal = 4.dp), color = c.muted, style = BrakeType.label,
    )
    Text(stringResource(R.string.home_lock_for), Modifier.padding(horizontal = 4.dp), color = c.muted, style = BrakeType.label)
    val picked = state.selectedDurationMillis
    val custom = picked != null && picked !in DurationChoices.map { it.second }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BrakeChip(stringResource(R.string.home_until_unlock), selected = picked == null, onClick = { vm.selectDuration(null) })
        DurationChoices.forEach { (label, ms) -> BrakeChip(label, selected = picked == ms, onClick = { vm.selectDuration(ms) }) }
        BrakeChip(if (custom) StatsFormat.compact(picked!!) else stringResource(R.string.home_custom), selected = custom, onClick = onCustomDuration)
    }
    androidx.compose.foundation.layout.Spacer(Modifier.height(4.dp))
    BrakeButton(if (picked == null) stringResource(R.string.home_lock_now) else stringResource(R.string.home_lock_for_duration, StatsFormat.compact(picked)), vm::lockFromApp, big = true, block = true, icon = Ph.Lock, enabled = state.busy == Busy.NONE)
}

@Composable
private fun PausedSummary(state: UiState) {
    val c = Brake.colors
    val profile = state.snapshot.activeProfile
    val blocked = state.apps.filter { it.packageName in state.snapshot.blocked }
    val total = state.snapshot.blocked.size
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(pluralStringResource(R.plurals.home_summary_paused, total, profile.name, total), color = c.muted, style = BrakeType.label)
    }
    val shown = if (blocked.size <= 7) blocked else blocked.take(6)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { AppTile(it.packageName, background = c.surfaceHigh) }
        if (blocked.size > shown.size) CountTile("+${blocked.size - shown.size}")
    }
}

/** "Pause 5 min" while locked, only for a profile that allows it; says why when it can't be used. Hidden during a pause. */
@Composable
private fun PauseControl(state: UiState, vm: MainViewModel, nowMs: Long) {
    val snap = state.snapshot
    if (!snap.activeProfile.pauseAllowed || snap.pauseUntilMillis != null) return
    val c = Brake.colors
    val denial = PauseRules.denial(snap, nowMs, java.time.ZoneId.systemDefault())?.first
    BrakeButton(
        stringResource(R.string.home_pause), vm::startPause, kind = ButtonKind.Secondary, block = true, icon = Ph.LockOpen,
        enabled = denial == null && state.busy == Busy.NONE,
    )
    val why = when (denial) {
        Reason.PAUSE_USED_TODAY -> stringResource(R.string.home_pause_used)
        Reason.STRICT_MODE -> stringResource(R.string.home_pause_strict)
        else -> null
    }
    if (why != null) Text(why, Modifier.fillMaxWidth(), color = c.muted, style = BrakeType.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

@Composable
private fun LockedAppLow(state: UiState, vm: MainViewModel, nowMs: Long) {
    val c = Brake.colors
    PausedSummary(state)
    PauseControl(state, vm, nowMs)
    val endsAt = state.snapshot.lockEndsAtMillis
    if (endsAt != null) {
        // A lock with an end ends on its own. The app has no button for it; the card can end it early.
        val scheduled = state.snapshot.lockOrigin == LockOrigin.SCHEDULE
        val hasCard = state.snapshot.card != null
        BrakePanel {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
                PhIcon(Ph.Lock, c.mark, 28.dp)
                Column {
                    val at = StatsFormat.clock(endsAt, java.time.ZoneId.systemDefault())
                    Text(stringResource(if (scheduled) R.string.home_scheduled_until else R.string.home_unlocks_itself, at), color = c.text, style = BrakeType.subtitle)
                    Text(
                        stringResource(if (hasCard) R.string.home_end_early_key else R.string.home_end_early_none),
                        color = c.muted, style = BrakeType.bodySmall,
                    )
                }
            }
        }
        return
    }
    BrakeButton(stringResource(R.string.quick_unlock), vm::unlockFromApp, kind = ButtonKind.Primary, big = true, block = true, icon = Ph.LockOpen, enabled = state.busy == Busy.NONE)
    if (state.snapshot.card != null) {
        Text(stringResource(R.string.home_or_tap_key), Modifier.fillMaxWidth(), color = c.muted, style = BrakeType.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun LockedCardLow(state: UiState, vm: MainViewModel, nowMs: Long) {
    val c = Brake.colors
    var expanded by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    PausedSummary(state)
    PauseControl(state, vm, nowMs)
    BrakePanel {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
            PhIcon(Ph.Key, Marigold, 32.dp)
            Column {
                Text(stringResource(R.string.home_only_key_title), color = c.text, style = BrakeType.subtitle)
                Text(stringResource(R.string.home_only_key_body), color = c.muted, style = BrakeType.bodySmall)
            }
        }
    }
    AnimatedVisibility(
        expanded,
        enter = fadeIn(tween(BrakeMotion.CROSSFADE)) + expandVertically(tween(BrakeMotion.CROSSFADE, easing = BrakeMotion.EaseOut)),
        exit = fadeOut(tween(120)) + shrinkVertically(tween(BrakeMotion.CROSSFADE, easing = BrakeMotion.EaseOut)),
    ) {
        BrakePanel(color = c.surfaceHigh, verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Text(stringResource(R.string.home_emergency_code), color = c.text, style = BrakeType.chip)
            CodeField(code, { code = it; vm.clearCodeError() }, "XXXX-XXXX-XXXX")
            FieldError(state.codeError)
            BrakeButton(
                stringResource(R.string.home_unlock_with_code), { vm.unlockWithCode(code) { accepted -> if (accepted) code = "" } },
                kind = ButtonKind.Primary, enabled = code.isNotBlank(), block = true,
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        BrakeButton(
            stringResource(if (expanded) R.string.home_hide_code else R.string.home_use_code),
            { expanded = !expanded; vm.clearCodeError() }, kind = ButtonKind.Quiet,
        )
    }
}
