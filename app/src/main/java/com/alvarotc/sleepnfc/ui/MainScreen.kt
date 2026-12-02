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
import com.alvarotc.sleepnfc.ui.screens.AlwaysBlockedScreen
import com.alvarotc.sleepnfc.ui.screens.AppPickerScreen
import com.alvarotc.sleepnfc.ui.screens.CustomDurationSheetContent
import com.alvarotc.sleepnfc.ui.screens.DeleteProfileSheetContent
import com.alvarotc.sleepnfc.ui.screens.EarlyUnlockSheetContent
import com.alvarotc.sleepnfc.ui.screens.ScheduleSheetContent
import com.alvarotc.sleepnfc.ui.screens.StrictSheetContent
import com.alvarotc.sleepnfc.ui.screens.ProfileNameSheetContent
import com.alvarotc.sleepnfc.ui.screens.ProfilesScreen
import com.alvarotc.sleepnfc.ui.theme.FloodSleepColors
import com.alvarotc.sleepnfc.ui.theme.LocalSleepColors
import com.alvarotc.sleepnfc.ui.theme.lerpColors
import androidx.compose.runtime.CompositionLocalProvider
import com.alvarotc.sleepnfc.ui.screens.CodeEntrySheetContent
import com.alvarotc.sleepnfc.ui.screens.ConnectScreen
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
    /** [profileId] empty means a new profile. */
    data class ProfileName(val profileId: String) : SheetItem
    data class DeleteProfile(val profileId: String) : SheetItem
    data class EarlyUnlock(val plannedMillis: Long, val remainingMillis: Long) : SheetItem
    data object CustomDuration : SheetItem
    data object Strict : SheetItem
    data class Schedule(val profileId: String) : SheetItem
}

@Composable
fun MainScreen(state: UiState, vm: MainViewModel, themeMode: ThemeMode, onThemeMode: (ThemeMode) -> Unit) {
    val c = Sleep.colors
    var connecting by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(c.background)) {
        when {
            connecting -> {
                SystemBars(lightIcons = c.dark)
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    ConnectScreen(state, vm, onClose = { connecting = false })
                }
            }
            !state.loaded -> SystemBars(lightIcons = c.dark)
            !state.mode.ready -> {
                SystemBars(lightIcons = c.dark)
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) { SetupScreen(state, vm, onConnect = { connecting = true }) }
            }
            else -> ReadyScreen(state, vm, themeMode, onThemeMode, onConnect = { connecting = true })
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
private fun ReadyScreen(
    state: UiState, vm: MainViewModel, themeMode: ThemeMode, onThemeMode: (ThemeMode) -> Unit, onConnect: () -> Unit,
) {
    val base = Sleep.colors
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var profilesPage by rememberSaveable { mutableStateOf(false) }
    var alwaysPage by rememberSaveable { mutableStateOf(false) }
    var editingProfile by rememberSaveable { mutableStateOf<String?>(null) }
    var codeEntry by rememberSaveable { mutableStateOf(false) }
    var nameFor by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteFor by rememberSaveable { mutableStateOf<String?>(null) }
    var customDuration by rememberSaveable { mutableStateOf(false) }
    var strictSheet by rememberSaveable { mutableStateOf(false) }
    var scheduleFor by rememberSaveable { mutableStateOf<String?>(null) }

    val tone = lockVisual(state.snapshot.state).flood
    val flood = rememberFloodProgress(tone)
    SystemBars(lightIcons = base.dark || tone != FloodTone.None)

    val sheet: SheetItem? = state.newCodes?.let { SheetItem.Codes(it) }
        ?: state.earlyUnlock?.let { SheetItem.EarlyUnlock(it.plannedMillis, it.remainingMillis) }
        ?: state.pending.takeIf { it != Pending.NONE }?.let { SheetItem.Waiting(it) }
        ?: nameFor?.let { SheetItem.ProfileName(it) }
        ?: deleteFor?.let { SheetItem.DeleteProfile(it) }
        ?: scheduleFor?.let { SheetItem.Schedule(it) }
        ?: if (customDuration) SheetItem.CustomDuration else null
        ?: if (strictSheet) SheetItem.Strict else null
        ?: if (codeEntry) SheetItem.CodeEntry else null

    FloodBackground(tone, flood)

    // Roles move with the flood, so text and surfaces never sit in the wrong palette while it rises or recedes.
    val colors = lerpColors(base, FloodSleepColors, flood.value)
    CompositionLocalProvider(LocalSleepColors provides colors) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                val editing = editingProfile
                when {
                    tab == Tab.Settings && editing != null -> AppPickerScreen(
                        state, vm, editing, onBack = { editingProfile = null },
                        onRename = { nameFor = editing }, onDelete = { deleteFor = editing },
                        onSchedule = { scheduleFor = editing },
                    )
                    tab == Tab.Settings && alwaysPage -> AlwaysBlockedScreen(state, vm, onBack = { alwaysPage = false })
                    tab == Tab.Settings && profilesPage -> ProfilesScreen(
                        state, onBack = { profilesPage = false }, onOpen = { editingProfile = it }, onNew = { nameFor = "" },
                    )
                    else -> Crossfade(tab, animationSpec = tween(SleepMotion.CROSSFADE), label = "tab") { t ->
                        when (t) {
                            Tab.Home -> HomeScreen(state, vm, onCustomDuration = { customDuration = true })
                            Tab.Activity -> ActivityScreen(state.snapshot)
                            Tab.Settings -> SettingsScreen(
                                state, vm, themeMode, onThemeMode,
                                onOpenProfiles = { profilesPage = true },
                                onOpenAlways = { alwaysPage = true },
                                onOpenCodeEntry = { codeEntry = true },
                                onOpenConnect = onConnect,
                                onOpenStrict = { strictSheet = true },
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
                MessageBanner(
                    state.message ?: last, vm::dismissMessage,
                    actionLabel = if (state.canRetry) "Try again" else null, onAction = vm::retry,
                )
            }
            BottomNav(tab, { tab = it; profilesPage = false; alwaysPage = false; editingProfile = null }, flood, Modifier.navigationBarsPadding())
        }
    }

    // Sheets keep the base theme: a solid panel over the scrim reads the same whether or not the phone is flooded.
    SleepSheetHost(
        sheet,
        onDismiss = when (sheet) {
            is SheetItem.Codes, null -> null
            is SheetItem.Waiting -> ({ vm.setPending(Pending.NONE) })
            SheetItem.CodeEntry -> ({ codeEntry = false })
            is SheetItem.ProfileName -> ({ nameFor = null })
            is SheetItem.DeleteProfile -> ({ deleteFor = null })
            is SheetItem.EarlyUnlock -> vm::cancelEarlyUnlock
            SheetItem.CustomDuration -> ({ customDuration = false })
            SheetItem.Strict -> ({ strictSheet = false })
            is SheetItem.Schedule -> ({ scheduleFor = null })
        },
    ) { item ->
        when (item) {
            is SheetItem.Codes -> EmergencyCodesSheetContent(item.codes, vm::dismissCodes)
            is SheetItem.Waiting -> PairCardSheetContent(item.pending) { vm.setPending(Pending.NONE) }
            SheetItem.CodeEntry -> CodeEntrySheetContent { code ->
                vm.unlockWithCode(code)
                codeEntry = false
            }
            is SheetItem.ProfileName -> {
                val current = state.snapshot.profile(item.profileId)?.name ?: ""
                ProfileNameSheetContent(current) { name ->
                    if (item.profileId.isEmpty()) vm.createProfile(name) else vm.renameProfile(item.profileId, name)
                    nameFor = null
                }
            }
            is SheetItem.DeleteProfile -> DeleteProfileSheetContent(
                state.snapshot.profile(item.profileId)?.name ?: "this profile",
                onConfirm = { vm.deleteProfile(item.profileId); deleteFor = null; editingProfile = null },
                onCancel = { deleteFor = null },
            )
            is SheetItem.EarlyUnlock -> EarlyUnlockSheetContent(
                item.plannedMillis, item.remainingMillis, onConfirm = vm::confirmEarlyUnlock, onCancel = vm::cancelEarlyUnlock,
            )
            SheetItem.CustomDuration -> CustomDurationSheetContent(state.selectedDurationMillis) { ms ->
                vm.selectDuration(ms)
                customDuration = false
            }
            SheetItem.Strict -> StrictSheetContent(
                state.snapshot.strictUntilMillis?.takeIf { it > System.currentTimeMillis() }, java.time.ZoneId.systemDefault(),
            ) { ms ->
                vm.setStrict(ms)
                strictSheet = false
            }
            is SheetItem.Schedule -> {
                val profile = state.snapshot.profile(item.profileId)
                ScheduleSheetContent(
                    profile?.name ?: "This profile", profile?.schedule,
                    onSave = { vm.setProfileSchedule(item.profileId, it); scheduleFor = null },
                    onRemove = { vm.setProfileSchedule(item.profileId, null); scheduleFor = null },
                )
            }
        }
    }
}
