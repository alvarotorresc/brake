package com.alvarotc.brake.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.BuildConfig
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.Pending
import com.alvarotc.brake.R
import com.alvarotc.brake.UiState
import com.alvarotc.brake.about.AppVersion
import com.alvarotc.brake.core.AppLanguage
import com.alvarotc.brake.core.ErrorScope
import com.alvarotc.brake.core.Mode
import com.alvarotc.brake.core.StatsFormat
import com.alvarotc.brake.core.isLocked
import com.alvarotc.brake.help.Concept
import com.alvarotc.brake.help.Explainers
import com.alvarotc.brake.i18n.AppLocale
import com.alvarotc.brake.i18n.asString
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.BrakeChip
import com.alvarotc.brake.ui.components.BrakeGroup
import com.alvarotc.brake.ui.components.BrakeSwitch
import com.alvarotc.brake.ui.components.ButtonKind
import com.alvarotc.brake.ui.components.ErrorBlock
import com.alvarotc.brake.ui.components.GroupLabel
import com.alvarotc.brake.ui.components.PillKind
import com.alvarotc.brake.ui.components.RowShape
import com.alvarotc.brake.ui.components.SettingRow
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
    val dndLabel = stringResource(R.string.settings_dnd_switch)
    val hardenLabel = stringResource(R.string.settings_harden)
    // The note about the removed device owner lasts until this screen is left.
    DisposableEffect(Unit) { onDispose { vm.clearProtectionNote() } }
    Column(modifier.fillMaxSize()) {
        AppBar(stringResource(R.string.settings_title), page = true)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (locked) Text(stringResource(R.string.settings_locked_note), color = c.muted, style = BrakeType.bodySmall)

            Section(stringResource(R.string.settings_sec_blocking)) {
                SettingRow(
                    stringResource(R.string.settings_profiles), onClick = onOpenProfiles, value = pluralStringResource(R.plurals.settings_profiles_count, n, n), chevron = true,
                    info = Concept.PROFILES,
                )
                SettingRow(
                    stringResource(R.string.settings_always_blocked), onClick = onOpenAlways, divider = true, chevron = true, info = Concept.ALWAYS,
                    value = (snap.alwaysSections.size + snap.alwaysDomains.size).let { if (it == 0) stringResource(R.string.settings_off) else "$it" },
                )
            }

            Section(stringResource(R.string.settings_sec_guard)) {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                SettingRow(stringResource(R.string.settings_accessibility), info = Concept.A11Y, trailing = {
                    StatusPill(if (state.guardOn) PillKind.Ok else PillKind.Off, stringResource(if (state.guardOn) R.string.settings_on else R.string.settings_off))
                })
                if (!state.guardOn) {
                    SettingRow(
                        stringResource(R.string.settings_turn_on), divider = true, chevron = true,
                        onClick = {
                            scope.launch {
                                if (!vm.turnOnGuard()) context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            }
                        },
                    )
                }
            }

            Section(stringResource(R.string.settings_sec_key)) {
                SettingRow(stringResource(R.string.settings_key), trailing = {
                    StatusPill(if (snap.card != null) PillKind.Ok else PillKind.Unlocked, stringResource(if (snap.card != null) R.string.settings_paired else R.string.settings_not_paired))
                })
                if (snap.card == null || snap.repairAllowed) {
                    SettingRow(
                        stringResource(if (snap.card == null) R.string.settings_pair_key else R.string.settings_pair_replacement),
                        onClick = { vm.setPending(Pending.PAIR) }, enabled = !locked, chevron = true, divider = true,
                    )
                } else {
                    SettingRow(
                        stringResource(R.string.settings_replace_key), onClick = { vm.setPending(Pending.AUTHORIZE_REPAIR) }, enabled = !locked, chevron = true, divider = true,
                        info = Concept.REPLACE,
                    )
                    SettingRow(
                        stringResource(R.string.settings_new_codes), onClick = { vm.setPending(Pending.REGENERATE) },
                        value = pluralStringResource(R.plurals.settings_codes_left, snap.codes.size, snap.codes.size), chevron = true, divider = true, info = Concept.CODES,
                    )
                }
            }
            if (snap.card != null && snap.repairAllowed) {
                Text(stringResource(R.string.settings_replacement_allowed), color = c.muted, style = BrakeType.bodySmall)
            }

            Section(stringResource(R.string.settings_sec_recovery)) {
                SettingRow(stringResource(R.string.settings_enter_code), onClick = onOpenCodeEntry, chevron = true)
            }

            val strictUntil = snap.strictUntilMillis?.takeIf { it > System.currentTimeMillis() }
            Section(stringResource(R.string.settings_strict)) {
                SettingRow(
                    stringResource(R.string.settings_strict), onClick = onOpenStrict, chevron = true, info = Concept.STRICT,
                    value = strictUntil?.let { stringResource(R.string.settings_strict_until, StatsFormat.dateTime(it, java.time.ZoneId.systemDefault())) }
                        ?: stringResource(R.string.settings_off),
                )
            }
            HelperLine(Concept.STRICT)
            Section(stringResource(R.string.settings_sec_while_locked)) {
                val context = LocalContext.current
                val openAccess = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
                SettingRow(dndLabel, info = Concept.DND, trailing = {
                    BrakeSwitch(
                        state.dndWhileLocked,
                        { on ->
                            vm.setDndWhileLocked(on)
                            if (on && !state.dndAccess) openAccess()
                        },
                        enabled = true, label = dndLabel,
                    )
                })
                SettingRow(
                    stringResource(R.string.settings_dnd_access), onClick = openAccess, divider = true, chevron = true,
                    value = stringResource(if (state.dndAccess) R.string.settings_allowed else R.string.settings_not_allowed),
                )
            }
            HelperLine(Concept.DND)
            if (state.dndWhileLocked && !state.dndAccess) {
                Text(
                    stringResource(R.string.settings_dnd_hint),
                    color = c.muted, style = BrakeType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Section(stringResource(R.string.settings_sec_protection)) {
                SettingRow(hardenLabel, info = Concept.HARDEN, trailing = {
                    BrakeSwitch(snap.hardening, vm::setHardening, enabled = !locked && owner, label = hardenLabel)
                })
                if (owner) {
                    SettingRow(
                        stringResource(R.string.settings_remove_owner), onClick = { vm.setPending(Pending.REMOVE_OWNER) },
                        enabled = !locked && snap.card != null && state.pending == Pending.NONE, chevron = true, divider = true,
                    )
                }
            }
            Text(
                stringResource(if (!owner) R.string.settings_harden_unavailable else R.string.settings_harden_warning),
                color = if (owner) c.danger else c.muted, style = BrakeType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp),
            )

            state.protectionNote?.let { note ->
                Text(
                    note.asString(), color = c.text, style = BrakeType.bodySmall,
                    modifier = Modifier.fillMaxWidth().background(c.surface, RowShape).padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }

            Section(stringResource(R.string.settings_sec_appearance)) {
                SettingRow(stringResource(R.string.settings_theme), trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeMode.entries.forEach {
                            BrakeChip(
                                stringResource(
                                    when (it) {
                                        ThemeMode.SYSTEM -> R.string.settings_theme_system
                                        ThemeMode.LIGHT -> R.string.settings_theme_light
                                        ThemeMode.DARK -> R.string.settings_theme_dark
                                    },
                                ),
                                selected = it == themeMode, onClick = { onThemeMode(it) }, small = true,
                            )
                        }
                    }
                })
                SettingRow(stringResource(R.string.settings_sounds), divider = true, trailing = {
                    BrakeSwitch(feedback.soundsEnabled, vm::setSoundsEnabled, enabled = true, label = stringResource(R.string.settings_sounds))
                })
                SettingRow(stringResource(R.string.settings_haptics), divider = true, trailing = {
                    BrakeSwitch(feedback.hapticsEnabled, vm::setHapticsEnabled, enabled = true, label = stringResource(R.string.settings_haptics))
                })
            }

            LanguageSection()

            Section(stringResource(R.string.settings_sec_connection)) {
                val ownAdb = state.mode == Mode.OWN_ADB
                SettingRow(stringResource(R.string.settings_mode), info = Concept.CONNECTION, value = stringResource(
                    when (state.mode) {
                        Mode.DEVICE_OWNER -> R.string.settings_mode_owner
                        Mode.OWN_ADB -> R.string.settings_mode_own
                        Mode.SHIZUKU -> R.string.settings_mode_shizuku
                        else -> R.string.settings_mode_none
                    },
                ))
                SettingRow(stringResource(R.string.settings_status), divider = true, trailing = {
                    when {
                        state.mode == Mode.DEVICE_OWNER || state.mode == Mode.SHIZUKU -> StatusPill(PillKind.Ok, stringResource(R.string.settings_connected))
                        state.adb.connected -> StatusPill(PillKind.Ok, stringResource(R.string.settings_connected))
                        !state.adb.onWifi -> StatusPill(PillKind.Off, stringResource(R.string.settings_no_wifi))
                        else -> StatusPill(PillKind.Off, stringResource(R.string.msg_not_connected_title))
                    }
                })
                if (ownAdb && !state.adb.connected) {
                    SettingRow(stringResource(R.string.settings_connect_now), onClick = vm::connectAdbNow, chevron = true, divider = true)
                }
                if (!owner) {
                    SettingRow(
                        stringResource(if (state.adb.paired) R.string.settings_pair_again else R.string.settings_connect_brake),
                        onClick = onOpenConnect, chevron = true, divider = true,
                    )
                    SettingRow(
                        "WRITE_SECURE_SETTINGS", value = stringResource(if (state.adb.secureSettings) R.string.settings_granted else R.string.settings_not_granted), divider = true,
                    )
                }
            }
            state.blockingError?.takeIf { it.scope == ErrorScope.CONNECTION }?.let { error ->
                ErrorBlock(error.title.asString()) {
                    Text(error.body.asString(), color = c.text, style = BrakeType.bodySmall)
                    if (error.retry) {
                        BrakeButton(stringResource(R.string.msg_action_try_again), vm::retry, kind = ButtonKind.Secondary, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
            if (!owner && !state.adb.secureSettings) {
                Text(
                    stringResource(R.string.settings_grant_hint),
                    color = c.muted, style = BrakeType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp),
                )
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(GRANT_COMMAND, color = c.text, style = BrakeType.code, modifier = Modifier.padding(horizontal = 4.dp))
                }
            }

            Section(stringResource(R.string.settings_sec_help)) {
                SettingRow(stringResource(R.string.settings_help), onClick = onOpenHelp, chevron = true)
                SettingRow(stringResource(R.string.settings_replay_tutorial), onClick = vm::replayTutorial, chevron = true, divider = true)
            }

            Section(stringResource(R.string.settings_sec_about)) {
                SettingRow(stringResource(R.string.settings_about), onClick = onOpenAbout, chevron = true, value = AppVersion.format(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE).asString())
            }
        }
    }
}

/** System default, English or Spanish. The platform stores the choice and recreates the activity, so the UI follows at once. */
@Composable
private fun LanguageSection() {
    val context = LocalContext.current
    var current by remember { mutableStateOf(AppLocale.current(context)) }
    Section(stringResource(R.string.settings_language)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppLanguage.entries.forEach { language ->
                BrakeChip(
                    stringResource(
                        when (language) {
                            AppLanguage.SYSTEM -> R.string.settings_language_system
                            AppLanguage.ENGLISH -> R.string.settings_language_english
                            AppLanguage.SPANISH -> R.string.settings_language_spanish
                        },
                    ),
                    selected = language == current,
                    onClick = {
                        if (language != current) {
                            current = language
                            AppLocale.set(context, language)
                        }
                    },
                )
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
    val text = Explainers.of(concept).helper?.let { stringResource(it) } ?: return
    Text(text, color = Brake.colors.muted, style = BrakeType.bodySmall, modifier = Modifier.padding(horizontal = 4.dp))
}
