package com.alvarotc.sleepnfc.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.alvarotc.sleepnfc.MainViewModel
import com.alvarotc.sleepnfc.Pending
import com.alvarotc.sleepnfc.UiState
import com.alvarotc.sleepnfc.ui.components.BottomNav
import com.alvarotc.sleepnfc.ui.components.FloodBackground
import com.alvarotc.sleepnfc.ui.components.FloodTone
import com.alvarotc.sleepnfc.ui.components.MessageBanner
import com.alvarotc.sleepnfc.ui.components.SleepMotion
import com.alvarotc.sleepnfc.ui.components.SleepSheetHost
import com.alvarotc.sleepnfc.ui.components.Tab
import com.alvarotc.sleepnfc.ui.components.lockVisual
import com.alvarotc.sleepnfc.ui.components.rememberFloodProgress
import com.alvarotc.sleepnfc.ui.screens.ActivityScreen
import com.alvarotc.sleepnfc.ui.screens.AppPickerScreen
import com.alvarotc.sleepnfc.ui.screens.CodeEntrySheetContent
import com.alvarotc.sleepnfc.ui.screens.EmergencyCodesSheetContent
import com.alvarotc.sleepnfc.ui.screens.HomeScreen
import com.alvarotc.sleepnfc.ui.screens.PairCardSheetContent
import com.alvarotc.sleepnfc.ui.screens.SettingsScreen
import com.alvarotc.sleepnfc.ui.screens.SetupScreen
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.ThemeMode

private sealed interface SheetItem {
    data class Codes(val codes: List<String>) : SheetItem
    data class Waiting(val pending: Pending) : SheetItem
    data object CodeEntry : SheetItem
}

@Composable
fun MainScreen(state: UiState, vm: MainViewModel, themeMode: ThemeMode, onThemeMode: (ThemeMode) -> Unit) {
    val c = Sleep.colors
    Box(Modifier.fillMaxSize().background(c.background)) {
        when {
            !state.loaded -> SystemBars(lightIcons = c.dark)
            !state.mode.ready -> {
                SystemBars(lightIcons = c.dark)
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) { SetupScreen(state, vm) }
            }
            else -> ReadyScreen(state, vm, themeMode, onThemeMode)
        }
    }
}

/** Status and navigation bar icons: light on ink and on the flood, dark on the light unlocked screens. */
@Composable
private fun SystemBars(lightIcons: Boolean) {
    val activity = LocalContext.current as? ComponentActivity ?: return
    LaunchedEffect(lightIcons) {
        val style = if (lightIcons) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}

@Composable
private fun ReadyScreen(state: UiState, vm: MainViewModel, themeMode: ThemeMode, onThemeMode: (ThemeMode) -> Unit) {
    val c = Sleep.colors
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var picker by rememberSaveable { mutableStateOf(false) }
    var codeEntry by rememberSaveable { mutableStateOf(false) }

    val tone = lockVisual(state.snapshot.state, homeVisible = tab == Tab.Home).flood
    val flood = rememberFloodProgress(tone)
    SystemBars(lightIcons = c.dark || tone != FloodTone.None)

    val sheet: SheetItem? = state.newCodes?.let { SheetItem.Codes(it) }
        ?: state.pending.takeIf { it != Pending.NONE }?.let { SheetItem.Waiting(it) }
        ?: if (codeEntry) SheetItem.CodeEntry else null

    FloodBackground(tone, flood)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Box(Modifier.weight(1f)) {
            if (picker && tab == Tab.Settings) {
                AppPickerScreen(state, vm, onBack = { picker = false })
            } else {
                Crossfade(tab, animationSpec = tween(SleepMotion.CROSSFADE), label = "tab") { t ->
                    when (t) {
                        Tab.Home -> HomeScreen(state, vm, onOpenApps = { tab = Tab.Settings; picker = true })
                        Tab.Activity -> ActivityScreen()
                        Tab.Settings -> SettingsScreen(
                            state, vm, themeMode, onThemeMode,
                            onOpenApps = { picker = true },
                            onOpenCodeEntry = { codeEntry = true },
                        )
                    }
                }
            }
        }
        var last by remember { mutableStateOf("") }
        LaunchedEffect(state.message) { state.message?.let { last = it } }
        AnimatedVisibility(
            state.message != null,
            enter = fadeIn(tween(SleepMotion.CROSSFADE)) + expandVertically(tween(SleepMotion.CROSSFADE, easing = SleepMotion.EaseOut)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(SleepMotion.CROSSFADE, easing = SleepMotion.EaseOut)),
        ) {
            MessageBanner(state.message ?: last, vm::dismissMessage)
        }
        BottomNav(tab, { tab = it; picker = false }, flood, Modifier.navigationBarsPadding())
    }

    SleepSheetHost(
        sheet,
        onDismiss = when (sheet) {
            is SheetItem.Codes, null -> null
            is SheetItem.Waiting -> ({ vm.setPending(Pending.NONE) })
            SheetItem.CodeEntry -> ({ codeEntry = false })
        },
    ) { item ->
        when (item) {
            is SheetItem.Codes -> EmergencyCodesSheetContent(item.codes, vm::dismissCodes)
            is SheetItem.Waiting -> PairCardSheetContent(item.pending) { vm.setPending(Pending.NONE) }
            SheetItem.CodeEntry -> CodeEntrySheetContent { code ->
                vm.unlockWithCode(code)
                codeEntry = false
            }
        }
    }
}
