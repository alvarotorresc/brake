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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R
import com.alvarotc.brake.UiState
import com.alvarotc.brake.core.EmptyState
import com.alvarotc.brake.core.isLocked
import com.alvarotc.brake.ui.components.BrakeGroup
import com.alvarotc.brake.ui.components.EmptyStateView
import com.alvarotc.brake.ui.components.PillKind
import com.alvarotc.brake.ui.components.SettingRow
import com.alvarotc.brake.ui.components.StatusPill
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType

/** Named block lists. The card locks the default one; the app button locks whichever is picked on Home. */
@Composable
fun ProfilesScreen(
    state: UiState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Brake.colors
    val snap = state.snapshot
    val locked = snap.state.isLocked
    Column(modifier.fillMaxSize()) {
        BackHeader(stringResource(R.string.settings_profiles), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (locked) stringResource(R.string.profiles_locked_note, snap.activeProfile.name)
                else stringResource(R.string.profiles_note),
                color = c.muted, style = BrakeType.body,
            )
            BrakeGroup {
                snap.profiles.forEachIndexed { i, p ->
                    SettingRow(
                        p.name, onClick = { onOpen(p.id) }, divider = i > 0, chevron = true,
                        trailing = {
                            if (p.id == snap.defaultProfileId) StatusPill(PillKind.Ok, stringResource(R.string.profiles_default))
                            Text(pluralStringResource(R.plurals.fmt_apps, p.apps.size, p.apps.size), color = c.text, style = BrakeType.value)
                        },
                    )
                }
            }
            BrakeGroup { SettingRow(stringResource(R.string.sheet_new_profile), onClick = onNew, enabled = !locked, chevron = true) }
            // The app always keeps one profile, so "no profiles" is "only Default".
            if (snap.profiles.size == 1) EmptyStateView(EmptyState.ONLY_DEFAULT, illustrationWidth = 180.dp)
        }
    }
}
