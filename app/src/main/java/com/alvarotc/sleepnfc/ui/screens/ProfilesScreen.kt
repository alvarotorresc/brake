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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.UiState
import com.alvarotc.sleepnfc.core.isLocked
import com.alvarotc.sleepnfc.ui.components.PillKind
import com.alvarotc.sleepnfc.ui.components.SettingRow
import com.alvarotc.sleepnfc.ui.components.SleepGroup
import com.alvarotc.sleepnfc.ui.components.StatusPill
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType

/** Named block lists. The card locks the default one; the app button locks whichever is picked on Home. */
@Composable
fun ProfilesScreen(
    state: UiState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Sleep.colors
    val snap = state.snapshot
    val locked = snap.state.isLocked
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize()) {
        BackHeader("Profiles", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (locked) "Locked. Profiles can't change until you unlock. ${snap.activeProfile.name} is the one in force."
                else "The card locks the default profile. The Lock button on Home locks the one you pick there.",
                color = c.muted, style = SleepType.body,
            )
            SleepGroup {
                snap.profiles.forEachIndexed { i, p ->
                    SettingRow(
                        p.name, onClick = { onOpen(p.id) }, divider = i > 0, chevron = true,
                        trailing = {
                            if (p.id == snap.defaultProfileId) StatusPill(PillKind.Ok, "Default")
                            Text("${p.apps.size} ${if (p.apps.size == 1) "app" else "apps"}", color = c.text, style = SleepType.value)
                        },
                    )
                }
            }
            SleepGroup { SettingRow("New profile", onClick = onNew, enabled = !locked, chevron = true) }
        }
    }
}
