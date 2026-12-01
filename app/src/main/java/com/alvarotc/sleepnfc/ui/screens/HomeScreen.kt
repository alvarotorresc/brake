package com.alvarotc.sleepnfc.ui.screens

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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.MainViewModel
import com.alvarotc.sleepnfc.UiState
import com.alvarotc.sleepnfc.core.LockState
import com.alvarotc.sleepnfc.core.isLocked
import com.alvarotc.sleepnfc.ui.components.ButtonKind
import com.alvarotc.sleepnfc.ui.components.AppTile
import com.alvarotc.sleepnfc.ui.components.CodeField
import com.alvarotc.sleepnfc.ui.components.CountTile
import com.alvarotc.sleepnfc.ui.components.ErrorBlock
import com.alvarotc.sleepnfc.ui.components.Glyph
import com.alvarotc.sleepnfc.ui.components.GlyphIcon
import com.alvarotc.sleepnfc.ui.components.LockRing
import com.alvarotc.sleepnfc.ui.components.LogoMark
import com.alvarotc.sleepnfc.ui.components.PillKind
import com.alvarotc.sleepnfc.ui.components.RingContent
import com.alvarotc.sleepnfc.ui.components.SettingRow
import com.alvarotc.sleepnfc.ui.components.SleepButton
import com.alvarotc.sleepnfc.ui.components.SleepGroup
import com.alvarotc.sleepnfc.ui.components.SleepMotion
import com.alvarotc.sleepnfc.ui.components.StatusPill
import com.alvarotc.sleepnfc.ui.components.lockVisual
import com.alvarotc.sleepnfc.ui.theme.OnFlood
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType
import com.alvarotc.sleepnfc.ui.theme.Volt
import com.alvarotc.sleepnfc.ui.theme.White

@Composable
fun AppBar(title: String, modifier: Modifier = Modifier, page: Boolean = false, mark: @Composable (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().height(56.dp).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        mark?.invoke()
        Text(title, color = Sleep.colors.text, style = if (page) SleepType.page else SleepType.brand)
    }
}

@Composable
fun HomeScreen(state: UiState, vm: MainViewModel, onOpenApps: () -> Unit, modifier: Modifier = Modifier) {
    val snap = state.snapshot
    val ls = snap.state
    val locked = ls.isLocked
    val visual = lockVisual(ls)
    val colors = Sleep.colors
    val spec = tween<Color>(400)
    val textNow by animateColorAsState(if (locked) White else colors.text, spec, label = "text")
    val mutedNow by animateColorAsState(if (locked) OnFlood else colors.muted, spec, label = "muted")
    val markNow by animateColorAsState(if (locked) Volt else colors.mark, spec, label = "mark")

    Column(modifier.fillMaxSize()) {
        // The title line is one row in every state; only the mark changes.
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LogoMark(visual.ring, 28.dp, markNow)
            Text("SleepNFC", color = textNow, style = SleepType.brand)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val ringSize = minOf(212.dp, (maxHeight - 430.dp).coerceAtLeast(150.dp))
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
                            when (s) {
                                LockState.UNLOCKED -> "Unlocked"
                                LockState.LOCKED_APP -> "Locked from app"
                                LockState.LOCKED_NFC -> "Locked by card"
                            },
                        )
                        Text(
                            when (s) {
                                LockState.UNLOCKED -> "Ready when you are."
                                LockState.LOCKED_APP -> "The phone can wait."
                                LockState.LOCKED_NFC -> "Your card has the key."
                            },
                            color = textNow, style = SleepType.display,
                        )
                        Text(
                            when (s) {
                                LockState.UNLOCKED -> "Tap your card, or lock from here."
                                LockState.LOCKED_APP -> "${snap.blocked.size} ${apps(snap.blocked.size)} paused."
                                LockState.LOCKED_NFC -> "Only your card can unlock this."
                            },
                            Modifier.widthIn(max = 280.dp), color = mutedNow, style = SleepType.body,
                        )
                    }
                }

                Column(Modifier.fillMaxWidth().padding(vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    LockRing(
                        visual.ring, ringSize,
                        when (ls) {
                            LockState.UNLOCKED -> "Unlocked, waiting for a card"
                            LockState.LOCKED_APP -> "Locked from the app"
                            LockState.LOCKED_NFC -> "Locked by card, sealed"
                        },
                    ) {
                        RingContent(ls) { s -> RingCenter(s, state, textNow, mutedNow) }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    if (snap.failedPackages.isNotEmpty()) {
                        ErrorBlock("Could not (un)suspend these packages:") {
                            snap.failedPackages.forEach { Text(it, color = colors.text, style = SleepType.code) }
                        }
                    }
                    val nfcNote = when {
                        !state.nfcAvailable -> "This device has no NFC."
                        !state.nfcEnabled -> "NFC is turned off in system settings."
                        else -> null
                    }
                    if (nfcNote != null) Text(nfcNote, color = if (locked) White else colors.danger, style = SleepType.bodySmall)
                    AnimatedContent(ls, transitionSpec = fadeSwap(), label = "low") { s ->
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            when (s) {
                                LockState.UNLOCKED -> UnlockedLow(state, vm, onOpenApps)
                                LockState.LOCKED_APP -> LockedAppLow(state, vm)
                                LockState.LOCKED_NFC -> LockedCardLow(state, vm)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun <S> fadeSwap(): androidx.compose.animation.AnimatedContentTransitionScope<S>.() -> androidx.compose.animation.ContentTransform = {
    (fadeIn(tween(SleepMotion.CROSSFADE, delayMillis = 60)) togetherWith fadeOut(tween(120))) using SizeTransform(clip = false)
}

private fun apps(n: Int) = if (n == 1) "app" else "apps"

@Composable
private fun RingCenter(s: LockState, state: UiState, textNow: Color, mutedNow: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when (s) {
            LockState.UNLOCKED -> {
                val (title, sub) = when {
                    !state.nfcAvailable -> "No NFC" to "on this phone"
                    !state.nfcEnabled -> "NFC is off" to "turn it on to lock"
                    state.snapshot.card == null -> "No card yet" to "pair one in Settings"
                    else -> "Tap your card" to "to lock"
                }
                Text(title, color = Sleep.colors.text, style = SleepType.ringTitle)
                Text(sub, color = Sleep.colors.muted, style = SleepType.label)
            }
            LockState.LOCKED_APP -> {
                GlyphIcon(Glyph.Phone, Volt, 34.dp)
                Text("Locked", color = White, style = SleepType.ringTitle)
                Text("from the app", color = OnFlood, style = SleepType.label)
            }
            LockState.LOCKED_NFC -> {
                GlyphIcon(Glyph.Card, Volt, 34.dp)
                Text("Locked", color = White, style = SleepType.ringTitle)
                Text("by your card", color = OnFlood, style = SleepType.label)
            }
        }
    }
}

@Composable
private fun UnlockedLow(state: UiState, vm: MainViewModel, onOpenApps: () -> Unit) {
    val c = Sleep.colors
    val n = state.snapshot.blocked.size
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Profile", color = c.muted, style = SleepType.label)
        Text(if (state.snapshot.card != null) "Card locks Default" else "Lock from here", color = c.muted, style = SleepType.label)
    }
    SleepGroup {
        SettingRow(
            "Default", onClick = onOpenApps,
            value = if (n == 0) "No apps yet" else "$n ${apps(n)}", chevron = true,
        )
    }
    androidx.compose.foundation.layout.Spacer(Modifier.height(4.dp))
    SleepButton("Lock now", vm::lockFromApp, big = true, block = true, glyph = Glyph.Lock)
}

@Composable
private fun PausedSummary(state: UiState) {
    val blocked = state.apps.filter { it.packageName in state.snapshot.blocked }
    val total = state.snapshot.blocked.size
    val tileBg = Color.White.copy(alpha = 0.18f)
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text("$total ${apps(total)} paused", color = OnFlood, style = SleepType.label)
    }
    val shown = if (blocked.size <= 7) blocked else blocked.take(6)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { AppTile(it.packageName, background = tileBg) }
        if (blocked.size > shown.size) CountTile("+${blocked.size - shown.size}", background = tileBg, color = OnFlood)
    }
}

@Composable
private fun LockedAppLow(state: UiState, vm: MainViewModel) {
    PausedSummary(state)
    SleepButton("Unlock", vm::unlockFromApp, kind = ButtonKind.OnFlood, big = true, block = true, glyph = Glyph.Unlock)
    if (state.snapshot.card != null) {
        Text("Or tap your card. Either one opens this lock.", Modifier.fillMaxWidth(), color = OnFlood, style = SleepType.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun LockedCardLow(state: UiState, vm: MainViewModel) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    PausedSummary(state)
    Row(
        Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.22f), com.alvarotc.sleepnfc.ui.components.RowShape).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(Glyph.Card, Volt, 34.dp)
        Column {
            Text("Only your card can unlock", color = White, style = SleepType.value.copy(fontSize = androidx.compose.ui.unit.TextUnit(17f, androidx.compose.ui.unit.TextUnitType.Sp)))
            Text("Tap it to the back of the phone. The app can't open this.", color = OnFlood, style = SleepType.bodySmall)
        }
    }
    AnimatedVisibility(
        expanded,
        enter = fadeIn(tween(SleepMotion.CROSSFADE)) + expandVertically(tween(SleepMotion.CROSSFADE, easing = SleepMotion.EaseOut)),
        exit = fadeOut(tween(120)) + shrinkVertically(tween(SleepMotion.CROSSFADE, easing = SleepMotion.EaseOut)),
    ) {
        Column(
            Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.28f), com.alvarotc.sleepnfc.ui.components.RowShape).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Emergency code", color = White, style = SleepType.chip)
            CodeField(code, { code = it }, "XXXX-XXXX-XXXX")
            SleepButton(
                "Unlock with code", { vm.unlockWithCode(code); code = "" },
                kind = ButtonKind.OnFloodDeep, enabled = code.isNotBlank(), block = true,
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        SleepButton(
            if (expanded) "Hide emergency code" else "Use an emergency code",
            { expanded = !expanded }, kind = ButtonKind.QuietOnFlood,
        )
    }
}
