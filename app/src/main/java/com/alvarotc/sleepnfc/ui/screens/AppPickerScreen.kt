package com.alvarotc.sleepnfc.ui.screens

import androidx.activity.compose.BackHandler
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
import com.alvarotc.sleepnfc.MainViewModel
import com.alvarotc.sleepnfc.UiState
import com.alvarotc.sleepnfc.core.ScheduleFormat
import com.alvarotc.sleepnfc.core.isLocked
import com.alvarotc.sleepnfc.ui.components.AppTile
import com.alvarotc.sleepnfc.ui.components.Glyph
import com.alvarotc.sleepnfc.ui.components.GlyphIcon
import com.alvarotc.sleepnfc.ui.components.PillKind
import com.alvarotc.sleepnfc.ui.components.SettingRow
import com.alvarotc.sleepnfc.ui.components.SleepCheck
import com.alvarotc.sleepnfc.ui.components.SleepGroup
import com.alvarotc.sleepnfc.ui.components.SleepSwitch
import com.alvarotc.sleepnfc.ui.components.hairline
import com.alvarotc.sleepnfc.ui.components.sleepClickable
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType

@Composable
fun BackHeader(title: String, onBack: () -> Unit) {
    val c = Sleep.colors
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).sleepClickable(onBack).semantics { contentDescription = "Back" }, contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.Back, c.text, 24.dp)
        }
        Text(title, color = c.text, style = SleepType.title, maxLines = 1)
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
    val c = Sleep.colors
    val snap = state.snapshot
    val locked = snap.state.isLocked
    val profile = snap.profile(profileId)
    BackHandler(onBack = onBack)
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
                    if (locked) Text("Locked. Profiles can't change until you unlock.", color = c.muted, style = SleepType.bodySmall)
                    SleepGroup {
                        SettingRow("Name", onClick = onRename, enabled = !locked, value = profile.name, chevron = true)
                        SettingRow("Card locks this profile", divider = true, trailing = {
                            SleepSwitch(isDefault, { if (it) vm.setDefaultProfile(profile.id) }, enabled = !locked && !isDefault, label = "Card locks this profile")
                        })
                        SettingRow(
                            "Schedule", onClick = onSchedule, enabled = !locked, divider = true, chevron = true,
                            value = profile.schedule?.let(ScheduleFormat::summary) ?: "Off",
                        )
                        SettingRow("Allow a 5-minute pause", divider = true, trailing = {
                            SleepSwitch(profile.pauseAllowed, { vm.setPauseAllowed(profile.id, it) }, enabled = !locked, label = "Allow a 5-minute pause")
                        })
                        SettingRow(
                            "Delete profile", onClick = onDelete, enabled = !locked && snap.profiles.size > 1,
                            divider = true, titleColor = c.danger,
                        )
                    }
                    Text("One pause a day while this profile is locked, never in strict mode.", color = c.muted, style = SleepType.bodySmall)
                    if (snap.profiles.size == 1) Text("You need at least one profile.", color = c.muted, style = SleepType.bodySmall)
                    Text(
                        if (count == 0) "Pick the apps that pause when you lock."
                        else "$count ${if (count == 1) "app" else "apps"} pause when you lock.",
                        color = c.muted, style = SleepType.body, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            if (state.apps.isEmpty()) {
                item { Text("No apps found to block.", color = c.muted, style = SleepType.body) }
            }
            itemsIndexed(state.apps, key = { _, a -> a.packageName }) { i, app ->
                val first = i == 0
                val last = i == state.apps.lastIndex
                val shape = RoundedCornerShape(
                    topStart = if (first) 20.dp else 0.dp, topEnd = if (first) 20.dp else 0.dp,
                    bottomStart = if (last) 20.dp else 0.dp, bottomEnd = if (last) 20.dp else 0.dp,
                )
                val on = app.packageName in profile.apps
                Row(
                    Modifier.fillMaxWidth()
                        .sleepClickable({ vm.toggleApp(profile.id, app.packageName, !on) }, enabled = !locked, role = Role.Checkbox, shape = shape, pressScale = 0.99f)
                        .background(c.surface)
                        .then(hairline(c)?.let { Modifier.border(it, shape) } ?: Modifier)
                        .drawBehind { if (!first) drawLine(c.line, Offset(16.dp.toPx(), 0f), Offset(size.width - 16.dp.toPx(), 0f), 1.dp.toPx()) }
                        .alpha(if (locked) 0.6f else 1f)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTile(app.packageName)
                    Column(Modifier.weight(1f)) {
                        Text(app.label, color = c.text, style = SleepType.row, maxLines = 1)
                        Text(app.packageName, color = c.muted, style = SleepType.label, maxLines = 1)
                    }
                    SleepCheck(on)
                }
            }
        }
    }
}
