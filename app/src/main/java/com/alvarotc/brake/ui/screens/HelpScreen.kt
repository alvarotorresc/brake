package com.alvarotc.brake.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.help.Concept
import com.alvarotc.brake.help.DiagramView
import com.alvarotc.brake.help.Explainers
import com.alvarotc.brake.ui.components.AccordionRow
import com.alvarotc.brake.ui.components.BrakeGroup
import com.alvarotc.brake.ui.components.GroupLabel
import com.alvarotc.brake.ui.components.SettingRow
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Space

/**
 * Every explanation in one place, grouped by what the person is trying to do. [focus] opens one topic on arrival
 * (coming from "Open Help" in an explainer sheet). "Replay tutorial" is first because it is what people look for.
 */
@Composable
fun HelpScreen(focus: Concept?, onBack: () -> Unit, onReplayTutorial: () -> Unit, modifier: Modifier = Modifier) {
    val c = Brake.colors
    // Saved as names so the open topics survive rotation.
    var open by rememberSaveable { mutableStateOf(listOfNotNull(focus?.name)) }
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize()) {
        BackHeader("Help", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                GroupLabel("New here?")
                BrakeGroup { SettingRow("Replay tutorial", onClick = onReplayTutorial, chevron = true) }
                Text("A short walk through how locking works.", Modifier.padding(start = Space.xs, top = Space.s), color = c.muted, style = BrakeType.bodySmall)
            }
            Explainers.helpGroups.forEach { group ->
                Column {
                    GroupLabel(group.title)
                    BrakeGroup {
                        group.concepts.forEachIndexed { i, concept ->
                            val e = Explainers.of(concept)
                            AccordionRow(
                                e.title, expanded = concept.name in open, divider = i > 0,
                                onToggle = { open = if (concept.name in open) open - concept.name else open + concept.name },
                            ) {
                                DiagramView(e.diagram, radius = 16.dp)
                                Text(e.body, color = c.muted, style = BrakeType.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
