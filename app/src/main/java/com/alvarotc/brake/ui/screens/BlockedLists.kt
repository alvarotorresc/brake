package com.alvarotc.brake.ui.screens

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.R
import com.alvarotc.brake.UiState
import com.alvarotc.brake.core.DomainList
import com.alvarotc.brake.core.Profile
import com.alvarotc.brake.core.Section
import com.alvarotc.brake.core.SectionTable
import com.alvarotc.brake.core.isLocked
import com.alvarotc.brake.core.with
import com.alvarotc.brake.help.Concept
import com.alvarotc.brake.help.Explainers
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.BrakeGroup
import com.alvarotc.brake.ui.components.BrakeSwitch
import com.alvarotc.brake.ui.components.ButtonKind
import com.alvarotc.brake.ui.components.CodeField
import com.alvarotc.brake.ui.components.GroupLabel
import com.alvarotc.brake.ui.components.SettingRow
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType

/** One muted line under a group: what it needs or costs, from the explainer table. */
@Composable
private fun HelperText(concept: Concept) {
    val text = Explainers.of(concept).helper?.let { stringResource(it) } ?: return
    Text(text, Modifier.padding(start = 4.dp, top = 6.dp), color = Brake.colors.muted, style = BrakeType.bodySmall)
}

/** One switch per in-app section. [onChange] gets the whole new set. */
@Composable
fun SectionsGroup(sections: Set<Section>, enabled: Boolean, onChange: (Set<Section>) -> Unit) {
    Column {
        GroupLabel(stringResource(R.string.blocked_sections), info = Concept.SECTIONS)
        BrakeGroup {
            Section.entries.forEachIndexed { i, section ->
                val label = SectionTable.label(section)
                SettingRow(label, divider = i > 0, trailing = {
                    BrakeSwitch(section in sections, { onChange(sections.with(section, it)) }, enabled = enabled, label = label)
                })
            }
        }
        HelperText(Concept.SECTIONS)
    }
}

/** Blocked websites: tap one to remove it, type a new one below. [onChange] gets the whole new set. */
@Composable
fun WebsitesGroup(domains: Set<String>, enabled: Boolean, onChange: (Set<String>) -> Unit) {
    val c = Brake.colors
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
        GroupLabel(stringResource(R.string.blocked_websites), info = Concept.WEBSITES)
        BrakeGroup {
            domains.sorted().forEachIndexed { i, domain ->
                SettingRow(domain, onClick = { onChange(domains - domain) }, enabled = enabled, divider = i > 0, trailing = {
                    Text(stringResource(R.string.blocked_remove), color = c.muted, style = BrakeType.value)
                })
            }
            if (enabled) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CodeField(text, { text = it; invalid = false }, "example.com", Modifier.weight(1f), mono = false, url = true)
                    BrakeButton(stringResource(R.string.blocked_add), add, kind = ButtonKind.Secondary, enabled = text.isNotBlank())
                }
            }
        }
        if (invalid) {
            Text(stringResource(R.string.blocked_invalid), Modifier.padding(start = 4.dp, top = 6.dp), color = c.danger, style = BrakeType.bodySmall)
        } else if (domains.isEmpty()) {
            Text(stringResource(R.string.blocked_none), Modifier.padding(start = 4.dp, top = 6.dp), color = c.muted, style = BrakeType.bodySmall)
        }
        HelperText(Concept.WEBSITES)
    }
}

/** Sections and websites blocked all the time, even when unlocked. Not editable while locked. */
@Composable
fun AlwaysBlockedScreen(state: UiState, vm: MainViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = Brake.colors
    val snap = state.snapshot
    val locked = snap.state.isLocked
    Column(modifier.fillMaxSize()) {
        BackHeader(stringResource(R.string.settings_always_blocked), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(if (locked) R.string.blocked_always_locked else R.string.blocked_always_note),
                color = c.muted, style = BrakeType.body,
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
