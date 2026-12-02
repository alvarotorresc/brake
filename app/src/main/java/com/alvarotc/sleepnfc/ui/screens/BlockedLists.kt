package com.alvarotc.sleepnfc.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.MainViewModel
import com.alvarotc.sleepnfc.UiState
import com.alvarotc.sleepnfc.core.DomainList
import com.alvarotc.sleepnfc.core.Profile
import com.alvarotc.sleepnfc.core.Section
import com.alvarotc.sleepnfc.core.SectionTable
import com.alvarotc.sleepnfc.core.isLocked
import com.alvarotc.sleepnfc.core.with
import com.alvarotc.sleepnfc.ui.components.ButtonKind
import com.alvarotc.sleepnfc.ui.components.CodeField
import com.alvarotc.sleepnfc.ui.components.GroupLabel
import com.alvarotc.sleepnfc.ui.components.SettingRow
import com.alvarotc.sleepnfc.ui.components.SleepButton
import com.alvarotc.sleepnfc.ui.components.SleepGroup
import com.alvarotc.sleepnfc.ui.components.SleepSwitch
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType

/** One switch per in-app section. [onChange] gets the whole new set. */
@Composable
fun SectionsGroup(sections: Set<Section>, enabled: Boolean, onChange: (Set<Section>) -> Unit) {
    Column {
        GroupLabel("Sections")
        SleepGroup {
            Section.entries.forEachIndexed { i, section ->
                val label = SectionTable.label(section)
                SettingRow(label, divider = i > 0, trailing = {
                    SleepSwitch(section in sections, { onChange(sections.with(section, it)) }, enabled = enabled, label = label)
                })
            }
        }
    }
}

/** Blocked websites: tap one to remove it, type a new one below. [onChange] gets the whole new set. */
@Composable
fun WebsitesGroup(domains: Set<String>, enabled: Boolean, onChange: (Set<String>) -> Unit) {
    val c = Sleep.colors
    var text by rememberSaveable { mutableStateOf("") }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val add = {
        val next = DomainList.add(domains, text)
        if (next == null) {
            invalid = true
        } else {
            invalid = false
            text = ""
            onChange(next)
        }
    }
    Column {
        GroupLabel("Websites")
        SleepGroup {
            domains.sorted().forEachIndexed { i, domain ->
                SettingRow(domain, onClick = { onChange(domains - domain) }, enabled = enabled, divider = i > 0, trailing = {
                    Text("Remove", color = c.muted, style = SleepType.value)
                })
            }
            if (enabled) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CodeField(text, { text = it; invalid = false }, "example.com", Modifier.weight(1f), mono = false, url = true)
                    SleepButton("Add", add, kind = ButtonKind.Secondary, enabled = text.isNotBlank())
                }
            }
        }
        if (invalid) {
            Text("That is not a valid website.", Modifier.padding(start = 4.dp, top = 6.dp), color = c.danger, style = SleepType.bodySmall)
        } else if (domains.isEmpty()) {
            Text("No websites blocked.", Modifier.padding(start = 4.dp, top = 6.dp), color = c.muted, style = SleepType.bodySmall)
        }
    }
}

/** Sections and websites blocked all the time, even when unlocked. Not editable while locked. */
@Composable
fun AlwaysBlockedScreen(state: UiState, vm: MainViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = Sleep.colors
    val snap = state.snapshot
    val locked = snap.state.isLocked
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize()) {
        BackHeader("Always blocked", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                if (locked) "Locked. These can't change until you unlock."
                else "Blocked all the time, locked or not. Use it to keep YouTube without Shorts.",
                color = c.muted, style = SleepType.body,
            )
            SectionsGroup(snap.alwaysSections, !locked, vm::setAlwaysSections)
            WebsitesGroup(snap.alwaysDomains, !locked, vm::setAlwaysDomains)
        }
    }
}

/** The sections and websites a profile blocks while it is locked. */
@Composable
fun ProfileBlockedLists(profile: Profile, locked: Boolean, vm: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(bottom = 16.dp)) {
        SectionsGroup(profile.sections, !locked) { vm.setProfileSections(profile.id, it) }
        WebsitesGroup(profile.domains, !locked) { vm.setProfileDomains(profile.id, it) }
    }
}
