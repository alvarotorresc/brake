package com.alvarotc.brake.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.alvarotc.brake.Busy
import com.alvarotc.brake.ui.components.LocalRingClock
import com.alvarotc.brake.ui.components.drawGlyph
import com.alvarotc.brake.ui.components.formatElapsed
import com.alvarotc.brake.ui.components.tapPhase
import com.alvarotc.brake.ui.theme.Ink
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.UiState
import com.alvarotc.brake.core.LockState
import com.alvarotc.brake.core.isLocked
import com.alvarotc.brake.core.LockOrigin
import com.alvarotc.brake.core.PauseRules
import com.alvarotc.brake.core.Reason
import com.alvarotc.brake.core.StatsFormat
import com.alvarotc.brake.ui.components.ButtonKind
import com.alvarotc.brake.ui.components.BrakeChip
import com.alvarotc.brake.ui.components.AppTile
import com.alvarotc.brake.ui.components.CodeField
import com.alvarotc.brake.ui.components.CountTile
import com.alvarotc.brake.core.ErrorScope
import com.alvarotc.brake.ui.components.ErrorBlock
import com.alvarotc.brake.ui.components.Glyph
import com.alvarotc.brake.ui.components.GlyphIcon
import com.alvarotc.brake.ui.components.LockRing
import com.alvarotc.brake.ui.components.LogoMark
import com.alvarotc.brake.ui.components.PillKind
import com.alvarotc.brake.ui.components.RingContent
import com.alvarotc.brake.ui.components.SettingRow
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.BrakeGroup
import com.alvarotc.brake.ui.components.BrakeMotion
import com.alvarotc.brake.ui.components.StatusPill
import com.alvarotc.brake.ui.components.lockVisual
import com.alvarotc.brake.ui.theme.OnFlood
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Volt
import com.alvarotc.brake.ui.theme.White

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
    val visual = lockVisual(ls, paused = pausedUntil != null)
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
            LogoMark(visual.ring, 28.dp)
            Text("Brake", color = colors.text, style = BrakeType.brand)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val ringSize = minOf(212.dp, (maxHeight - 520.dp).coerceAtLeast(150.dp))
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).defaultMinSize(minHeight = maxHeight).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                AnimatedContent(ls, transitionSpec = fadeSwap(), label = "head") { s ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.Start) {
                        StatusPill(
                            when (s) {
                                LockState.UNLOCKED -> PillKind.Unlocked
                                LockState.LOCKED_APP -> PillKind.LockedApp
                                LockState.LOCKED_NFC -> PillKind.LockedCard
                            },
                            if (pausedUntil != null) "Paused" else when (s) {
                                LockState.UNLOCKED -> "Unlocked"
                                LockState.LOCKED_APP -> when (snap.lockOrigin) {
                                    LockOrigin.SCHEDULE -> "Scheduled lock"
                                    LockOrigin.DURATION -> "Timed lock"
                                    LockOrigin.MANUAL -> "Locked from app"
                                }
                                LockState.LOCKED_NFC -> "Locked by card"
                            },
                        )
                        Text(
                            if (pausedUntil != null) "Back in a moment." else when (s) {
                                LockState.UNLOCKED -> "Ready when you are."
                                LockState.LOCKED_APP -> "The phone can wait."
                                LockState.LOCKED_NFC -> "Your card has the key."
                            },
                            color = colors.text, style = BrakeType.display,
                        )
                        Text(
                            if (pausedUntil != null) "Your apps are open until ${StatsFormat.clock(pausedUntil, zone)}, then they lock again." else when (s) {
                                LockState.UNLOCKED -> "Tap your card, or lock from here."
                                LockState.LOCKED_APP -> "${snap.activeProfile.name} profile, ${snap.blocked.size} ${apps(snap.blocked.size)} paused${endsAt?.let { ", until ${StatsFormat.clock(it, zone)}" } ?: ""}."
                                LockState.LOCKED_NFC -> "Only your card can unlock this."
                            },
                            Modifier.widthIn(max = 280.dp), color = colors.muted, style = BrakeType.body,
                        )
                    }
                }

                Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    LockRing(
                        visual.ring, ringSize,
                        when (ls) {
                            LockState.UNLOCKED -> "Unlocked, waiting for a card"
                            LockState.LOCKED_APP -> "Locked from the app"
                            LockState.LOCKED_NFC -> "Locked by card, sealed"
                        },
                    ) {
                        RingContent(ls to state.busy) { (s, busy) -> RingCenter(s, busy, state, elapsed, zone, pausedUntil, nowMs) }
                    }
                    // The caption sits outside the ring so the card illustration stays wordless.
                    if (ls == LockState.UNLOCKED && cardHintShown(state)) {
                        Text("Tap your card to lock", Modifier.padding(top = 14.dp), color = colors.text, style = BrakeType.row)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    state.blockingError?.takeIf { it.scope == ErrorScope.HOME }?.let { error ->
                        ErrorBlock(error.title) {
                            Text(error.body, color = colors.text, style = BrakeType.bodySmall)
                            if (error.retry) {
                                BrakeButton("Try again", vm::retry, kind = ButtonKind.Secondary, modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                    }
                    if (snap.failedPackages.isNotEmpty()) {
                        ErrorBlock("Could not (un)suspend these packages:") {
                            snap.failedPackages.forEach { Text(it, color = colors.text, style = BrakeType.code) }
                        }
                    }
                    val nfcNote = when {
                        !state.nfcAvailable -> "This device has no NFC."
                        !state.nfcEnabled -> "NFC is turned off in system settings."
                        else -> null
                    }
                    if (nfcNote != null) Text(nfcNote, color = colors.danger, style = BrakeType.bodySmall)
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

private fun apps(n: Int) = if (n == 1) "app" else "apps"

/** The card illustration needs a paired card and a working NFC chip, otherwise it would promise something that can't happen. */
private fun cardHintShown(state: UiState) = state.nfcAvailable && state.nfcEnabled && state.snapshot.card != null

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
private fun RingCenter(s: LockState, busy: Busy, state: UiState, elapsed: Long?, zone: java.time.ZoneId, pausedUntil: Long?, nowMs: Long) {
    val c = Brake.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (busy != Busy.NONE) {
            Text(if (busy == Busy.LOCKING) "Locking" else "Unlocking", color = c.text, style = BrakeType.ringTitle)
            Text("one moment", color = c.muted, style = BrakeType.label)
            return@Column
        }
        when (s) {
            LockState.UNLOCKED -> {
                if (cardHintShown(state)) {
                    CardHint()
                } else {
                    val (title, sub) = when {
                        !state.nfcAvailable -> "No NFC" to "on this phone"
                        !state.nfcEnabled -> "NFC is off" to "turn it on to lock"
                        else -> "No card yet" to "pair one in Settings"
                    }
                    Text(title, color = c.text, style = BrakeType.ringTitle)
                    Text(sub, color = c.muted, style = BrakeType.label)
                }
            }
            LockState.LOCKED_APP, LockState.LOCKED_NFC -> if (pausedUntil != null) {
                GlyphIcon(Glyph.Unlock, Volt, 26.dp)
                Text(StatsFormat.remaining(pausedUntil - nowMs), color = White, style = BrakeType.timer)
                Text("paused, back at ${StatsFormat.clock(pausedUntil, zone)}", color = OnFlood, style = BrakeType.label)
            } else {
                GlyphIcon(if (s == LockState.LOCKED_APP) Glyph.Phone else Glyph.Card, Volt, if (elapsed != null) 26.dp else 34.dp)
                val snap = state.snapshot
                val endsAt = snap.lockEndsAtMillis
                val lockedAt = snap.lockedAtMillis
                if (endsAt != null && elapsed != null && lockedAt != null) {
                    // A timed lock shows what is left, not what has passed.
                    val left = endsAt - (lockedAt + elapsed)
                    if (left > 0) {
                        Text(StatsFormat.remaining(left), color = White, style = BrakeType.timer)
                        Text("left, until ${StatsFormat.clock(endsAt, zone)}", color = OnFlood, style = BrakeType.label)
                    } else {
                        Text("Ending", color = White, style = BrakeType.ringTitle)
                        Text("one moment", color = OnFlood, style = BrakeType.label)
                    }
                } else {
                    if (elapsed != null) Text(formatElapsed(elapsed), color = White, style = BrakeType.timer)
                    else Text("Locked", color = White, style = BrakeType.ringTitle)
                    Text(if (s == LockState.LOCKED_APP) "from the app" else "by your card", color = OnFlood, style = BrakeType.label)
                }
            }
        }
    }
}

/** A card floats in, taps the NFC mark (the ring pulses at the same moment) and drifts back. Held still when motion is reduced. */
@Composable
private fun CardHint() {
    val c = Brake.colors
    val clock = LocalRingClock.current
    val card = androidx.compose.ui.unit.DpSize(64.dp, 40.dp)
    Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(120.dp)) {
            val frame = tapPhase(if (clock == null) 0.55f else (clock.value % BrakeMotion.HINT_LOOP) / BrakeMotion.HINT_LOOP)
            val center = Offset(size.width / 2f, size.height / 2f)
            // the mark the card lands on
            translate(center.x - 14.dp.toPx(), center.y - 14.dp.toPx()) {
                drawGlyph(Glyph.Nfc, c.muted, 2.2f, side = 28.dp.toPx())
            }
            if (clock != null && frame.ping >= 0f) {
                val e = BrakeMotion.EaseOut.transform(frame.ping)
                drawCircle(c.mark.copy(alpha = 0.7f * (1f - e)), (26.dp.toPx() + 30.dp.toPx() * e), center, style = Stroke(2.dp.toPx()))
            }
        }
        Box(
            Modifier.size(card.width, card.height)
                .graphicsLayer {
                    val f = tapPhase(if (clock == null) 0.55f else (clock.value % BrakeMotion.HINT_LOOP) / BrakeMotion.HINT_LOOP)
                    val d = if (clock == null) 0f else f.distance
                    translationX = d * 26.dp.toPx()
                    translationY = d * 20.dp.toPx() - 6.dp.toPx()
                    rotationZ = d * 12f
                    scaleX = f.scale
                    scaleY = f.scale
                }
                .background(Volt, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(Glyph.CardSolid, Ink, 22.dp) }
    }
}

@Composable
private fun UnlockedLow(state: UiState, vm: MainViewModel, onCustomDuration: () -> Unit) {
    val c = Brake.colors
    val snap = state.snapshot
    val selected = state.selectedProfile
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Profile", color = c.muted, style = BrakeType.label)
        Text(if (snap.card != null) "Card locks ${snap.defaultProfile.name}" else "Lock from here", color = c.muted, style = BrakeType.label)
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        snap.profiles.forEach { p -> BrakeChip(p.name, selected = p.id == selected.id, onClick = { vm.selectProfile(p.id) }) }
    }
    Text(
        if (selected.apps.isEmpty()) "${selected.name} has no apps yet. Add some in Settings."
        else "${selected.name} pauses ${selected.apps.size} ${apps(selected.apps.size)}",
        Modifier.padding(horizontal = 4.dp), color = c.muted, style = BrakeType.label,
    )
    Text("Lock for", Modifier.padding(horizontal = 4.dp), color = c.muted, style = BrakeType.label)
    val picked = state.selectedDurationMillis
    val custom = picked != null && picked !in DurationChoices.map { it.second }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BrakeChip("Until I unlock", selected = picked == null, onClick = { vm.selectDuration(null) })
        DurationChoices.forEach { (label, ms) -> BrakeChip(label, selected = picked == ms, onClick = { vm.selectDuration(ms) }) }
        BrakeChip(if (custom) StatsFormat.compact(picked!!) else "Custom", selected = custom, onClick = onCustomDuration)
    }
    androidx.compose.foundation.layout.Spacer(Modifier.height(4.dp))
    BrakeButton(if (picked == null) "Lock now" else "Lock for ${StatsFormat.compact(picked)}", vm::lockFromApp, big = true, block = true, glyph = Glyph.Lock, enabled = state.busy == Busy.NONE)
}

@Composable
private fun PausedSummary(state: UiState) {
    val c = Brake.colors
    val profile = state.snapshot.activeProfile
    val blocked = state.apps.filter { it.packageName in state.snapshot.blocked }
    val total = state.snapshot.blocked.size
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text("${profile.name}, $total ${apps(total)} paused", color = c.muted, style = BrakeType.label)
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
        "Pause 5 min", vm::startPause, kind = ButtonKind.OnFloodDeep, block = true, glyph = Glyph.Unlock,
        enabled = denial == null && state.busy == Busy.NONE,
    )
    val why = when (denial) {
        Reason.PAUSE_USED_TODAY -> "Already used today. Available again after midnight."
        Reason.STRICT_MODE -> "Not available in strict mode."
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
        Row(
            Modifier.fillMaxWidth().background(c.surface, com.alvarotc.brake.ui.components.RowShape).padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphIcon(Glyph.Lock, Volt, 28.dp)
            Column {
                val at = StatsFormat.clock(endsAt, java.time.ZoneId.systemDefault())
                Text(if (scheduled) "Scheduled, until $at" else "Unlocks itself at $at", color = c.text, style = BrakeType.value.copy(fontSize = 17.sp))
                Text(
                    if (hasCard) "Tap your card to end it early. The app can't." else "The app can't end it early.",
                    color = c.muted, style = BrakeType.bodySmall,
                )
            }
        }
        return
    }
    BrakeButton("Unlock", vm::unlockFromApp, kind = ButtonKind.OnFlood, big = true, block = true, glyph = Glyph.Unlock, enabled = state.busy == Busy.NONE)
    if (state.snapshot.card != null) {
        Text("Or tap your card. Either one opens this lock.", Modifier.fillMaxWidth(), color = c.muted, style = BrakeType.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun LockedCardLow(state: UiState, vm: MainViewModel, nowMs: Long) {
    val c = Brake.colors
    var expanded by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    PausedSummary(state)
    PauseControl(state, vm, nowMs)
    Row(
        Modifier.fillMaxWidth().background(c.surface, com.alvarotc.brake.ui.components.RowShape).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(Glyph.Card, Volt, 34.dp)
        Column {
            Text("Only your card can unlock", color = c.text, style = BrakeType.value.copy(fontSize = 17.sp))
            Text("Tap it to the back of the phone. The app can't open this.", color = c.muted, style = BrakeType.bodySmall)
        }
    }
    AnimatedVisibility(
        expanded,
        enter = fadeIn(tween(BrakeMotion.CROSSFADE)) + expandVertically(tween(BrakeMotion.CROSSFADE, easing = BrakeMotion.EaseOut)),
        exit = fadeOut(tween(120)) + shrinkVertically(tween(BrakeMotion.CROSSFADE, easing = BrakeMotion.EaseOut)),
    ) {
        Column(
            Modifier.fillMaxWidth().background(c.surfaceHigh, com.alvarotc.brake.ui.components.RowShape).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Emergency code", color = c.text, style = BrakeType.chip)
            CodeField(code, { code = it; vm.clearCodeError() }, "XXXX-XXXX-XXXX")
            FieldError(state.codeError)
            BrakeButton(
                "Unlock with code", { vm.unlockWithCode(code) { accepted -> if (accepted) code = "" } },
                kind = ButtonKind.OnFloodDeep, enabled = code.isNotBlank(), block = true,
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        BrakeButton(
            if (expanded) "Hide emergency code" else "Use an emergency code",
            { expanded = !expanded; vm.clearCodeError() }, kind = ButtonKind.QuietOnFlood,
        )
    }
}
