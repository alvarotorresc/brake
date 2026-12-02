package com.alvarotc.brake.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.BuildConfig
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.about.AppVersion
import com.alvarotc.brake.help.Concept
import com.alvarotc.brake.help.Explainers
import com.alvarotc.brake.Pending
import com.alvarotc.brake.UiState
import com.alvarotc.brake.core.ErrorScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.DisposableEffect
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.RowShape
import com.alvarotc.brake.core.Mode
import com.alvarotc.brake.ui.components.ButtonKind
import com.alvarotc.brake.ui.components.ErrorBlock
import com.alvarotc.brake.core.StatsFormat
import com.alvarotc.brake.core.isLocked
import com.alvarotc.brake.ui.components.GroupLabel
import com.alvarotc.brake.ui.components.PillKind
import com.alvarotc.brake.ui.components.SettingRow
import com.alvarotc.brake.ui.components.BrakeChip
import com.alvarotc.brake.ui.components.BrakeGroup
import com.alvarotc.brake.ui.components.BrakeSwitch
import com.alvarotc.brake.ui.components.StatusPill
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    state: UiState,
    vm: MainViewModel,
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenCodeEntry: () -> Unit,
    onOpenConnect: () -> Unit,
    onOpenStrict: () -> Unit = {},
    onOpenAlways: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val c = Brake.colors
    val snap = state.snapshot
    val locked = snap.state.isLocked
    val owner = state.mode == Mode.DEVICE_OWNER
    val n = snap.profiles.size
    val feedback by vm.feedbackSettings.collectAsState()
    // The note about the removed device owner lasts until this screen is left.
    DisposableEffect(Unit) { onDispose { vm.clearProtectionNote() } }
    Column(modifier.fillMaxSize()) {
        AppBar("Settings", page = true)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (locked) Text("Locked. Most settings are off until you unlock.", color = c.muted, style = BrakeType.bodySmall)

            Section("Blocking") {
                SettingRow(
                    "Profiles", onClick = onOpenProfiles, value = "$n ${if (n == 1) "profile" else "profiles"}", chevron = true,
                    info = Concept.PROFILES,
                )
                SettingRow(
                    "Always blocked", onClick = onOpenAlways, divider = true, chevron = true, info = Concept.ALWAYS,
                    value = (snap.alwaysSections.size + snap.alwaysDomains.size).let { if (it == 0) "Off" else "$it" },
                )
            }

            Section("Sections and websites") {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                SettingRow("Accessibility service", info = Concept.A11Y, trailing = {
                    StatusPill(if (state.guardOn) PillKind.Ok else PillKind.Off, if (state.guardOn) "On" else "Off")
                })
                if (!state.guardOn) {
                    SettingRow(
                        "Turn on", divider = true, chevron = true,
                        onClick = {
                            scope.launch {
                                if (!vm.turnOnGuard()) context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            }
                        },
                    )
                }
            }

            Section("Card") {
                SettingRow("Card", trailing = {
                    StatusPill(if (snap.card != null) PillKind.Ok else PillKind.Unlocked, if (snap.card != null) "Paired" else "Not paired")
                })
                if (snap.card == null || snap.repairAllowed) {
                    SettingRow(
                        if (snap.card == null) "Pair card" else "Pair replacement card",
                        onClick = { vm.setPending(Pending.PAIR) }, enabled = !locked, chevron = true, divider = true,
                    )
                } else {
                    SettingRow(
                        "Replace card", onClick = { vm.setPending(Pending.AUTHORIZE_REPAIR) }, enabled = !locked, chevron = true, divider = true,
                        info = Concept.REPLACE,
                    )
                    SettingRow(
                        "New emergency codes", onClick = { vm.setPending(Pending.REGENERATE) },
                        value = "${snap.codes.size} left", chevron = true, divider = true, info = Concept.CODES,
                    )
                }
            }
            if (snap.card != null && snap.repairAllowed) {
                Text("Replacement allowed: the old card stops working.", color = c.muted, style = BrakeType.bodySmall)
            }

            Section("Recovery") {
                SettingRow("Enter emergency code", onClick = onOpenCodeEntry, chevron = true)
            }

            val strictUntil = snap.strictUntilMillis?.takeIf { it > System.currentTimeMillis() }
            Section("Strict mode") {
                SettingRow(
                    "Strict mode", onClick = onOpenStrict, chevron = true, info = Concept.STRICT,
                    value = strictUntil?.let { "Until ${StatsFormat.dateTime(it, java.time.ZoneId.systemDefault())}" } ?: "Off",
                )
            }
            HelperLine(Concept.STRICT)
            Section("While locked") {
                val context = LocalContext.current
                val openAccess = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
                SettingRow("Turn on Do Not Disturb while locked", info = Concept.DND, trailing = {
                    BrakeSwitch(
                        state.dndWhileLocked,
                        { on ->
                            vm.setDndWhileLocked(on)
                            if (on && !state.dndAccess) openAccess()
                        },
                        enabled = true, label = "Turn on Do Not Disturb while locked",
                    )
                })
                SettingRow(
                    "Do Not Disturb access", onClick = openAccess, divider = true, chevron = true,
                    value = if (state.dndAccess) "Allowed" else "Not allowed",
                )
            }
            HelperLine(Concept.DND)
            if (state.dndWhileLocked && !state.dndAccess) {
                Text(
                    "Allow Brake under Do Not Disturb access. It starts working the next time you lock.",
                    color = c.muted, style = BrakeType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Section("Protection") {
                SettingRow("Harden", info = Concept.HARDEN, trailing = {
                    BrakeSwitch(snap.hardening, vm::setHardening, enabled = !locked && owner, label = "Harden")
                })
                if (owner) {
                    SettingRow(
                        "Remove device owner", onClick = { vm.setPending(Pending.REMOVE_OWNER) },
                        enabled = !locked && snap.card != null && state.pending == Pending.NONE, chevron = true, divider = true,
                    )
                }
            }
            Text(
                if (!owner) "Hardening is not available without Device Owner. There is no device owner to remove: uninstall normally."
                else "WARNING: ON blocks uninstall, safe mode, factory reset from Settings and DISABLES ADB (debugging features), " +
                    "which removes the escape hatch. Only change it while unlocked. Removing the device owner is needed to uninstall, " +
                    "only while unlocked, with the card.",
                color = if (owner) c.danger else c.muted, style = BrakeType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp),
            )

            state.protectionNote?.let { note ->
                Text(
                    note, color = c.text, style = BrakeType.bodySmall,
                    modifier = Modifier.fillMaxWidth().background(c.surface, RowShape).padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }

            Section("Appearance") {
                SettingRow("Theme", trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeMode.entries.forEach {
                            BrakeChip(
                                when (it) { ThemeMode.SYSTEM -> "System"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark" },
                                selected = it == themeMode, onClick = { onThemeMode(it) }, small = true,
                            )
                        }
                    }
                })
                SettingRow("Sounds", divider = true, trailing = {
                    BrakeSwitch(feedback.soundsEnabled, vm::setSoundsEnabled, enabled = true, label = "Sounds")
                })
                SettingRow("Haptics", divider = true, trailing = {
                    BrakeSwitch(feedback.hapticsEnabled, vm::setHapticsEnabled, enabled = true, label = "Haptics")
                })
            }

            Section("Connection") {
                val ownAdb = state.mode == Mode.OWN_ADB
                SettingRow("Mode", info = Concept.CONNECTION, value = when (state.mode) {
                    Mode.DEVICE_OWNER -> "Device owner"
                    Mode.OWN_ADB -> "Own connection"
                    Mode.SHIZUKU -> "Shizuku"
                    else -> "None"
                })
                SettingRow("Status", divider = true, trailing = {
                    when {
                        state.mode == Mode.DEVICE_OWNER || state.mode == Mode.SHIZUKU -> StatusPill(PillKind.Ok, "Connected")
                        state.adb.connected -> StatusPill(PillKind.Ok, "Connected")
                        !state.adb.onWifi -> StatusPill(PillKind.Off, "No Wi-Fi")
                        else -> StatusPill(PillKind.Off, "Not connected")
                    }
                })
                if (ownAdb && !state.adb.connected) {
                    SettingRow("Connect now", onClick = vm::connectAdbNow, chevron = true, divider = true)
                }
                if (!owner) {
                    SettingRow(
                        if (state.adb.paired) "Pair again" else "Connect Brake",
                        onClick = onOpenConnect, chevron = true, divider = true,
                    )
                    SettingRow(
                        "WRITE_SECURE_SETTINGS", value = if (state.adb.secureSettings) "Granted" else "Not granted", divider = true,
                    )
                }
            }
            state.blockingError?.takeIf { it.scope == ErrorScope.CONNECTION }?.let { error ->
                ErrorBlock(error.title) {
                    Text(error.body, color = c.text, style = BrakeType.bodySmall)
                    if (error.retry) {
                        BrakeButton("Try again", vm::retry, kind = ButtonKind.Secondary, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
            if (!owner && !state.adb.secureSettings) {
                Text(
                    "Grant it once from a computer so Brake can switch Wireless debugging on by itself:",
                    color = c.muted, style = BrakeType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp),
                )
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(GRANT_COMMAND, color = c.text, style = BrakeType.code, modifier = Modifier.padding(horizontal = 4.dp))
                }
            }

            Section("Help") {
                SettingRow("Help", onClick = onOpenHelp, chevron = true)
                SettingRow("Replay tutorial", onClick = vm::replayTutorial, chevron = true, divider = true)
            }

            Section("About") {
                SettingRow("About Brake", onClick = onOpenAbout, chevron = true, value = AppVersion.format(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE))
            }
        }
    }
}

@Composable
private fun Section(label: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column {
        GroupLabel(label)
        BrakeGroup(content = content)
    }
}

/** One muted line under a switch: what it changes and what it costs. The wording is the explainer's helper line. */
@Composable
private fun HelperLine(concept: Concept) {
    val text = Explainers.of(concept).helper ?: return
    Text(text, color = Brake.colors.muted, style = BrakeType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp))
}
