package com.alvarotc.sleepnfc.ui.screens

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.MainViewModel
import com.alvarotc.sleepnfc.Pending
import com.alvarotc.sleepnfc.UiState
import com.alvarotc.sleepnfc.core.Mode
import com.alvarotc.sleepnfc.core.StatsFormat
import com.alvarotc.sleepnfc.core.isLocked
import com.alvarotc.sleepnfc.ui.components.GroupLabel
import com.alvarotc.sleepnfc.ui.components.PillKind
import com.alvarotc.sleepnfc.ui.components.SettingRow
import com.alvarotc.sleepnfc.ui.components.SleepChip
import com.alvarotc.sleepnfc.ui.components.SleepGroup
import com.alvarotc.sleepnfc.ui.components.SleepSwitch
import com.alvarotc.sleepnfc.ui.components.StatusPill
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType
import com.alvarotc.sleepnfc.ui.theme.ThemeMode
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
    modifier: Modifier = Modifier,
) {
    val c = Sleep.colors
    val snap = state.snapshot
    val locked = snap.state.isLocked
    val owner = state.mode == Mode.DEVICE_OWNER
    val n = snap.profiles.size
    Column(modifier.fillMaxSize()) {
        AppBar("Settings", page = true)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (locked) Text("Locked. Most settings are off until you unlock.", color = c.muted, style = SleepType.bodySmall)

            Section("Blocking") {
                SettingRow("Profiles", onClick = onOpenProfiles, value = "$n ${if (n == 1) "profile" else "profiles"}", chevron = true)
                SettingRow(
                    "Always blocked", onClick = onOpenAlways, divider = true, chevron = true,
                    value = (snap.alwaysSections.size + snap.alwaysDomains.size).let { if (it == 0) "Off" else "$it" },
                )
            }

            Section("Sections and websites") {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                SettingRow("Accessibility service", trailing = {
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
                    SettingRow("Replace card", onClick = { vm.setPending(Pending.AUTHORIZE_REPAIR) }, enabled = !locked, chevron = true, divider = true)
                    SettingRow(
                        "New emergency codes", onClick = { vm.setPending(Pending.REGENERATE) },
                        value = "${snap.codes.size} left", chevron = true, divider = true,
                    )
                }
            }
            if (snap.card != null && snap.repairAllowed) {
                Text("Replacement allowed: the old card stops working.", color = c.muted, style = SleepType.bodySmall)
            }

            Section("Recovery") {
                SettingRow("Enter emergency code", onClick = onOpenCodeEntry, chevron = true)
            }

            val strictUntil = snap.strictUntilMillis?.takeIf { it > System.currentTimeMillis() }
            Section("Strict mode") {
                SettingRow(
                    "Strict mode", onClick = onOpenStrict, chevron = true,
                    value = strictUntil?.let { "Until ${StatsFormat.dateTime(it, java.time.ZoneId.systemDefault())}" } ?: "Off",
                )
            }
            Text(
                "While it's on, emergency codes won't unlock the phone. Your card still does, and it can't be turned off early.",
                color = c.muted, style = SleepType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp),
            )
            Section("While locked") {
                val context = LocalContext.current
                val openAccess = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
                SettingRow("Turn on Do Not Disturb while locked", trailing = {
                    SleepSwitch(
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
            if (state.dndWhileLocked && !state.dndAccess) {
                Text(
                    "Allow SleepNFC under Do Not Disturb access. It starts working the next time you lock.",
                    color = c.muted, style = SleepType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Section("Protection") {
                SettingRow("Harden", trailing = {
                    SleepSwitch(snap.hardening, vm::setHardening, enabled = !locked && owner, label = "Harden")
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
                color = if (owner) c.danger else c.muted, style = SleepType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp),
            )

            Section("Appearance") {
                SettingRow("Theme", trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeMode.entries.forEach {
                            SleepChip(
                                when (it) { ThemeMode.SYSTEM -> "System"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark" },
                                selected = it == themeMode, onClick = { onThemeMode(it) }, small = true,
                            )
                        }
                    }
                })
            }

            Section("Connection") {
                val ownAdb = state.mode == Mode.OWN_ADB
                SettingRow("Mode", value = when (state.mode) {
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
                        if (state.adb.paired) "Pair again" else "Connect SleepNFC",
                        onClick = onOpenConnect, chevron = true, divider = true,
                    )
                    SettingRow(
                        "WRITE_SECURE_SETTINGS", value = if (state.adb.secureSettings) "Granted" else "Not granted", divider = true,
                    )
                }
            }
            if (!owner && !state.adb.secureSettings) {
                Text(
                    "Grant it once from a computer so SleepNFC can switch Wireless debugging on by itself:",
                    color = c.muted, style = SleepType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp),
                )
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(GRANT_COMMAND, color = c.text, style = SleepType.code, modifier = Modifier.padding(horizontal = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun Section(label: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column {
        GroupLabel(label)
        SleepGroup(content = content)
    }
}
