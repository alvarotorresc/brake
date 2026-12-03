package com.alvarotc.brake.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.Pending
import com.alvarotc.brake.R
import com.alvarotc.brake.UiState
import com.alvarotc.brake.core.AppPage
import com.alvarotc.brake.core.Messages
import com.alvarotc.brake.core.PageNav
import com.alvarotc.brake.core.ProfileRules
import com.alvarotc.brake.core.SubPage
import com.alvarotc.brake.help.Concept
import com.alvarotc.brake.help.ExplainerSheetContent
import com.alvarotc.brake.help.LocalExplainer
import com.alvarotc.brake.ui.components.BottomNav
import com.alvarotc.brake.ui.components.BrakeMotion
import com.alvarotc.brake.ui.components.BrakeSheetHost
import com.alvarotc.brake.ui.components.BrakeToastHost
import com.alvarotc.brake.ui.components.FloodBackground
import com.alvarotc.brake.ui.components.FloodTone
import com.alvarotc.brake.ui.components.PageHost
import com.alvarotc.brake.ui.components.Tab
import com.alvarotc.brake.ui.components.ToastHostState
import com.alvarotc.brake.ui.components.floodIconsLight
import com.alvarotc.brake.ui.components.lockVisual
import com.alvarotc.brake.ui.components.rememberFloodProgress
import com.alvarotc.brake.ui.screens.AboutScreen
import com.alvarotc.brake.ui.screens.ActivityScreen
import com.alvarotc.brake.ui.screens.AlwaysBlockedScreen
import com.alvarotc.brake.ui.screens.AppPickerScreen
import com.alvarotc.brake.ui.screens.CodeEntrySheetContent
import com.alvarotc.brake.ui.screens.ConnectScreen
import com.alvarotc.brake.ui.screens.CustomDurationSheetContent
import com.alvarotc.brake.ui.screens.DeleteProfileSheetContent
import com.alvarotc.brake.ui.screens.EarlyUnlockSheetContent
import com.alvarotc.brake.ui.screens.EmergencyCodesSheetContent
import com.alvarotc.brake.ui.screens.HelpScreen
import com.alvarotc.brake.ui.screens.HomeScreen
import com.alvarotc.brake.ui.screens.LicensesScreen
import com.alvarotc.brake.ui.screens.PairCardSheetContent
import com.alvarotc.brake.ui.screens.ProfileNameSheetContent
import com.alvarotc.brake.ui.screens.ProfilesScreen
import com.alvarotc.brake.ui.screens.ScheduleSheetContent
import com.alvarotc.brake.ui.screens.SettingsScreen
import com.alvarotc.brake.ui.screens.SetupScreen
import com.alvarotc.brake.ui.screens.StrictSheetContent
import com.alvarotc.brake.ui.screens.TutorialScreen
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.FloodBrakeColors
import com.alvarotc.brake.ui.theme.LocalBrakeColors
import com.alvarotc.brake.ui.theme.ThemeMode
import com.alvarotc.brake.ui.theme.lerpColors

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
    data class Explainer(val concept: Concept) : SheetItem
}

@Composable
fun MainScreen(state: UiState, vm: MainViewModel, themeMode: ThemeMode, onThemeMode: (ThemeMode) -> Unit) {
    val c = Brake.colors
    var connecting by rememberSaveable { mutableStateOf(false) }
    // Messages are events: they are taken from the view model here and shown one by one by the host in ReadyScreen.
    val toasts = remember { ToastHostState() }
    LaunchedEffect(vm) { vm.messages.collect(toasts::show) }
    val ready = state.mode.ready
    val page = PageNav.resolve(state.loaded, state.tutorialSeen, ready, connecting)
    Box(Modifier.fillMaxSize().background(c.background)) {
        // Full-screen pages (tutorial, Setup, Connect, the app) change with the sub-screen transition and the
        // predictive back gesture. Connect is the only one with a way back.
        PageHost(
            page,
            parentOf = { PageNav.parent(it, ready) },
            directionOf = { from, to -> PageNav.direction(from, to) },
            onPop = { connecting = false },
            modifier = Modifier.fillMaxSize(),
        ) { p ->
            when (p) {
                AppPage.LOADING -> SystemBars(lightIcons = c.dark)
                AppPage.TUTORIAL -> {
                    SystemBars(lightIcons = c.dark)
                    TutorialScreen(connectionReady = ready, onFinish = vm::markTutorialSeen)
                }
                AppPage.CONNECT -> {
                    SystemBars(lightIcons = c.dark)
                    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        ConnectScreen(state, vm, onClose = { connecting = false })
                    }
                }
                AppPage.SETUP -> {
                    SystemBars(lightIcons = c.dark)
                    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) { SetupScreen(state, vm, onConnect = { connecting = true }) }
                }
                AppPage.READY -> ReadyScreen(state, vm, toasts, themeMode, onThemeMode, onConnect = { connecting = true })
            }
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
    state: UiState, vm: MainViewModel, toasts: ToastHostState, themeMode: ThemeMode, onThemeMode: (ThemeMode) -> Unit, onConnect: () -> Unit,
) {
    var navHeightPx by remember { mutableIntStateOf(0) }
    val base = Brake.colors
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var profilesPage by rememberSaveable { mutableStateOf(false) }
    var alwaysPage by rememberSaveable { mutableStateOf(false) }
    var editingProfile by rememberSaveable { mutableStateOf<String?>(null) }
    var lastEditing by rememberSaveable { mutableStateOf<String?>(null) }
    if (editingProfile != null) lastEditing = editingProfile
    var codeEntry by rememberSaveable { mutableStateOf(false) }
    var nameFor by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteFor by rememberSaveable { mutableStateOf<String?>(null) }
    var customDuration by rememberSaveable { mutableStateOf(false) }
    var strictSheet by rememberSaveable { mutableStateOf(false) }
    var scheduleFor by rememberSaveable { mutableStateOf<String?>(null) }
    var explainer by rememberSaveable { mutableStateOf<Concept?>(null) }
    var helpPage by rememberSaveable { mutableStateOf(false) }
    var helpFocus by rememberSaveable { mutableStateOf<Concept?>(null) }
    var aboutPage by rememberSaveable { mutableStateOf(false) }
    var licensesPage by rememberSaveable { mutableStateOf(false) }
    val explain = remember { { concept: Concept -> explainer = concept } }

    val tone = lockVisual(state.snapshot.state).flood
    val flood = rememberFloodProgress(tone)
    SystemBars(lightIcons = base.dark || floodIconsLight(flood.value, rising = tone != FloodTone.None))

    // The success moment of a pairing plays first; then the stored, unconfirmed codes take over (also after a restart).
    val sheet: SheetItem? = (if (state.pairDone) SheetItem.Waiting(Pending.PAIR) else null)
        ?: state.newCodes?.let { SheetItem.Codes(it) }
        ?: state.earlyUnlock?.let { SheetItem.EarlyUnlock(it.plannedMillis, it.remainingMillis) }
        ?: state.pending.takeIf { it != Pending.NONE }?.let { SheetItem.Waiting(it) }
        ?: nameFor?.let { SheetItem.ProfileName(it) }
        ?: deleteFor?.let { SheetItem.DeleteProfile(it) }
        ?: scheduleFor?.let { SheetItem.Schedule(it) }
        ?: if (customDuration) SheetItem.CustomDuration else null
        ?: if (strictSheet) SheetItem.Strict else null
        ?: if (codeEntry) SheetItem.CodeEntry else null
        ?: explainer?.let { SheetItem.Explainer(it) }

    FloodBackground(tone, flood)

    // Roles move with the flood, so text and surfaces never sit in the wrong palette while it rises or recedes.
    val colors = lerpColors(base, FloodBrakeColors, flood.value)
    CompositionLocalProvider(LocalBrakeColors provides colors, LocalExplainer provides explain) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                // Profiles, the app picker and Always blocked are pushed over Settings; Back pops them.
                val sub = when {
                    helpPage -> SubPage.HELP
                    tab != Tab.Settings -> SubPage.ROOT
                    licensesPage -> SubPage.LICENSES
                    aboutPage -> SubPage.ABOUT
                    editingProfile != null -> SubPage.PICKER
                    alwaysPage -> SubPage.ALWAYS
                    profilesPage -> SubPage.PROFILES
                    else -> SubPage.ROOT
                }
                val pop = {
                    when (sub) {
                        SubPage.HELP -> { helpPage = false; helpFocus = null }
                        SubPage.LICENSES -> licensesPage = false
                        SubPage.ABOUT -> aboutPage = false
                        SubPage.PICKER -> editingProfile = null
                        SubPage.PROFILES -> profilesPage = false
                        SubPage.ALWAYS -> alwaysPage = false
                        SubPage.ROOT -> Unit
                    }
                }
                PageHost(
                    sub,
                    parentOf = PageNav::parent,
                    directionOf = { from, to -> PageNav.direction(from, to) },
                    onPop = pop,
                    modifier = Modifier.fillMaxSize(),
                ) { p ->
                    when (p) {
                        SubPage.PICKER -> {
                            // Kept for the exit animation, when the state has already moved on.
                            val editing = editingProfile ?: lastEditing
                            if (editing != null) AppPickerScreen(
                                state, vm, editing, onBack = { editingProfile = null },
                                onRename = { nameFor = editing }, onDelete = { deleteFor = editing },
                                onSchedule = { scheduleFor = editing },
                            )
                        }
                        SubPage.HELP -> HelpScreen(
                            helpFocus, onBack = { helpPage = false; helpFocus = null }, onReplayTutorial = vm::replayTutorial,
                        )
                        SubPage.ABOUT -> AboutScreen(vm, onBack = { aboutPage = false }, onOpenLicenses = { licensesPage = true })
                        SubPage.LICENSES -> LicensesScreen(onBack = { licensesPage = false })
                        SubPage.ALWAYS -> AlwaysBlockedScreen(state, vm, onBack = { alwaysPage = false })
                        SubPage.PROFILES -> ProfilesScreen(
                            state, onBack = { profilesPage = false }, onOpen = { editingProfile = it }, onNew = { nameFor = "" },
                        )
                        SubPage.ROOT -> Crossfade(tab, animationSpec = tween(BrakeMotion.CROSSFADE), label = "tab") { t ->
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
                                    onOpenHelp = { helpPage = true },
                                    onOpenAbout = { aboutPage = true },
                                )
                            }
                        }
                    }
                }
            }
            BottomNav(
                tab, { tab = it; profilesPage = false; alwaysPage = false; editingProfile = null; helpPage = false; helpFocus = null; aboutPage = false; licensesPage = false }, flood,
                Modifier.navigationBarsPadding().onSizeChanged { navHeightPx = it.height },
            )
        }
    }

    // Toasts float above the bottom nav, over the content, and under the sheets. The nav is measured, not assumed.
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        BrakeToastHost(
            toasts, onAction = vm::onMessageAction, onGone = vm::onToastGone,
            modifier = Modifier.navigationBarsPadding().padding(bottom = with(LocalDensity.current) { navHeightPx.toDp() } + 8.dp),
        )
    }

    // Sheets keep the base theme: a solid panel over the scrim reads the same whether or not the phone is flooded.
    BrakeSheetHost(
        sheet,
        onDismiss = when (sheet) {
            is SheetItem.Codes, null -> null
            is SheetItem.Waiting -> if (state.pairDone) null else ({ vm.setPending(Pending.NONE) })
            SheetItem.CodeEntry -> ({ codeEntry = false })
            is SheetItem.ProfileName -> ({ nameFor = null })
            is SheetItem.DeleteProfile -> ({ deleteFor = null })
            is SheetItem.EarlyUnlock -> vm::cancelEarlyUnlock
            SheetItem.CustomDuration -> ({ customDuration = false })
            SheetItem.Strict -> ({ strictSheet = false })
            is SheetItem.Schedule -> ({ scheduleFor = null })
            is SheetItem.Explainer -> ({ explainer = null })
        },
    ) { item ->
        when (item) {
            is SheetItem.Codes -> EmergencyCodesSheetContent(item.codes, vm::dismissCodes)
            is SheetItem.Waiting -> PairCardSheetContent(item.pending, state.pairDone) { vm.setPending(Pending.NONE) }
            SheetItem.CodeEntry -> {
                LaunchedEffect(Unit) { vm.clearCodeError() }
                CodeEntrySheetContent(state.codeError, onEdit = vm::clearCodeError) { code ->
                    // A wrong code keeps the sheet open with the error under the field.
                    vm.unlockWithCode(code) { accepted -> if (accepted) codeEntry = false }
                }
            }
            is SheetItem.ProfileName -> {
                val current = state.snapshot.profile(item.profileId)?.name ?: ""
                val ignoring = item.profileId.takeIf { it.isNotEmpty() }
                ProfileNameSheetContent(
                    current,
                    problem = { ProfileRules.nameProblem(state.snapshot, it, ignoring)?.let(Messages::reasonText) },
                ) { name ->
                    if (item.profileId.isEmpty()) vm.createProfile(name) else vm.renameProfile(item.profileId, name)
                    nameFor = null
                }
            }
            is SheetItem.DeleteProfile -> DeleteProfileSheetContent(
                state.snapshot.profile(item.profileId)?.name ?: stringResource(R.string.main_this_profile),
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
            is SheetItem.Explainer -> ExplainerSheetContent(
                item.concept,
                onGotIt = { explainer = null },
                onOpenHelp = { explainer = null; helpFocus = item.concept; helpPage = true },
            )
            is SheetItem.Schedule -> {
                val profile = state.snapshot.profile(item.profileId)
                ScheduleSheetContent(
                    profile?.name ?: stringResource(R.string.main_this_profile_cap), profile?.schedule,
                    onSave = { vm.setProfileSchedule(item.profileId, it); scheduleFor = null },
                    onRemove = { vm.setProfileSchedule(item.profileId, null); scheduleFor = null },
                )
            }
        }
    }
}
