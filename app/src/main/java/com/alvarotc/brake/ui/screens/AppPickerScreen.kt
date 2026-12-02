package com.alvarotc.brake.ui.screens

import com.alvarotc.brake.ui.components.brakeToggleRow
import com.alvarotc.brake.ui.theme.Space
import com.alvarotc.brake.ui.components.panelSlice
import com.alvarotc.brake.ui.components.BrakeDivider
import com.alvarotc.brake.ui.components.PhIcon
import com.alvarotc.brake.ui.components.Ph
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.UiState
import com.alvarotc.brake.core.EmptyState
import com.alvarotc.brake.core.ScheduleFormat
import com.alvarotc.brake.help.Concept
import com.alvarotc.brake.ui.components.EmptyStateView
import com.alvarotc.brake.ui.components.GhostAppRows
import com.alvarotc.brake.core.isLocked
import com.alvarotc.brake.ui.components.AppTile
import com.alvarotc.brake.ui.components.PillKind
import com.alvarotc.brake.ui.components.SettingRow
import com.alvarotc.brake.ui.components.BrakeCheck
import com.alvarotc.brake.ui.components.BrakeGroup
import com.alvarotc.brake.ui.components.BrakeSwitch
import com.alvarotc.brake.ui.components.hairline
import com.alvarotc.brake.ui.components.brakeClickable
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType

@Composable
fun BackHeader(title: String, onBack: () -> Unit) {
    val c = Brake.colors
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).brakeClickable(onBack).semantics { contentDescription = "Back" }, contentAlignment = Alignment.Center) {
            PhIcon(Ph.CaretLeft, c.text, 24.dp)
        }
        Text(title, color = c.text, style = BrakeType.title, maxLines = 1)
    }
}

/**
 * One profile: name, default flag, delete, and which apps pause with it.
 * Nothing is editable while locked.
 */
@Composable
fun AppPickerScreen(
    state: UiState,
    vm: MainViewModel,
    profileId: String,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onSchedule: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val c = Brake.colors
    val snap = state.snapshot
    val locked = snap.state.isLocked
    val profile = snap.profile(profileId)
    if (profile == null) {
        // Deleted while open.
        onBack()
        return
    }
    val isDefault = snap.defaultProfileId == profile.id
    val count = profile.apps.size
    Column(modifier.fillMaxSize()) {
        BackHeader(profile.name, onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            item { ProfileBlockedLists(profile, locked, vm) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                    if (locked) Text("Locked. Profiles can't change until you unlock.", color = c.muted, style = BrakeType.bodySmall)
                    BrakeGroup {
                        SettingRow("Name", onClick = onRename, enabled = !locked, value = profile.name, chevron = true)
                        SettingRow("Card locks this profile", divider = true, info = Concept.PROFILES, trailing = {
                            BrakeSwitch(isDefault, { if (it) vm.setDefaultProfile(profile.id) }, enabled = !locked && !isDefault, label = "Card locks this profile")
                        })
                        SettingRow(
                            "Schedule", onClick = onSchedule, enabled = !locked, divider = true, chevron = true,
                            value = profile.schedule?.let(ScheduleFormat::summary) ?: "Off",
                        )
                        SettingRow("Allow a 5-minute pause", divider = true, info = Concept.PAUSE, trailing = {
                            BrakeSwitch(profile.pauseAllowed, { vm.setPauseAllowed(profile.id, it) }, enabled = !locked, label = "Allow a 5-minute pause")
                        })
                        SettingRow(
                            "Delete profile", onClick = onDelete, enabled = !locked && snap.profiles.size > 1,
                            divider = true, titleColor = c.danger,
                        )
                    }
                    Text("One pause a day while this profile is locked, never in strict mode.", color = c.muted, style = BrakeType.bodySmall)
                    if (snap.profiles.size == 1) Text("You need at least one profile.", color = c.muted, style = BrakeType.bodySmall)
                    if (count == 0 && state.apps.isNotEmpty()) {
                        EmptyStateView(EmptyState.NO_APPS, illustrationWidth = 160.dp)
                    } else {
                        Text(
                            "$count ${if (count == 1) "app" else "apps"} pause when you lock.",
                            color = c.muted, style = BrakeType.body, modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
            if (state.apps.isEmpty()) {
                // The scan runs after the first frame: ghost rows until it answers, then the honest "none".
                if (!state.appsLoaded) item { GhostAppRows() }
                else item { Text("No apps found to block.", color = c.muted, style = BrakeType.body) }
            }
            itemsIndexed(state.apps, key = { _, a -> a.packageName }) { i, app ->
                val first = i == 0
                val last = i == state.apps.lastIndex
                val on = app.packageName in profile.apps
                Column(Modifier.fillMaxWidth().panelSlice(first, last)) {
                if (!first) BrakeDivider()
                Row(
                    Modifier.fillMaxWidth()
                        .brakeToggleRow(on, enabled = !locked) { vm.toggleApp(profile.id, app.packageName, it) }
                        .alpha(if (locked) 0.6f else 1f)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(Space.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTile(app.packageName)
                    Column(Modifier.weight(1f)) {
                        Text(app.label, color = c.text, style = BrakeType.row, maxLines = 1)
                        Text(app.packageName, color = c.muted, style = BrakeType.label, maxLines = 1)
                    }
                    BrakeCheck(on)
                }
                }
            }
        }
    }
}
