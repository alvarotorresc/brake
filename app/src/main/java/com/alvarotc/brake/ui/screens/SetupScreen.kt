package com.alvarotc.brake.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.R
import com.alvarotc.brake.UiState
import com.alvarotc.brake.core.EmptyState
import com.alvarotc.brake.core.Mode
import com.alvarotc.brake.core.isLocked
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.BrakePanel
import com.alvarotc.brake.ui.components.EmptyStateView
import com.alvarotc.brake.ui.components.ErrorBlock
import com.alvarotc.brake.ui.components.PillKind
import com.alvarotc.brake.ui.components.RowShape
import com.alvarotc.brake.ui.components.StatusPill
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType

const val PROVISION_COMMAND = "adb shell dpm set-device-owner com.alvarotc.brake/.AdminReceiver"

/** Shown while no enforcer is ready: the connection is not made yet. */
@Composable
fun SetupScreen(state: UiState, vm: MainViewModel, onConnect: () -> Unit, modifier: Modifier = Modifier) {
    val c = Brake.colors
    Column(modifier.fillMaxSize()) {
        AppBar(stringResource(R.string.app_name))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            EmptyStateView(EmptyState.NO_CONNECTION, illustrationWidth = 180.dp)
            if (state.snapshot.state.isLocked) {
                ErrorBlock(stringResource(R.string.setup_locked_title)) {
                    Text(stringResource(R.string.setup_locked_body), color = c.text, style = BrakeType.bodySmall)
                }
            }
            Text(stringResource(R.string.setup_title), color = c.text, style = BrakeType.title)
            Text(
                stringResource(R.string.setup_option_a),
                color = c.muted, style = BrakeType.body,
            )
            BrakeButton(stringResource(R.string.settings_connect_brake), onConnect, block = true)
            Text(
                stringResource(R.string.setup_option_b),
                color = c.muted, style = BrakeType.body,
            )
            BrakeButton(
                stringResource(R.string.setup_grant_shizuku), vm::requestShizukuPermission,
                kind = com.alvarotc.brake.ui.components.ButtonKind.Secondary,
                enabled = state.mode == Mode.SHIZUKU_NEEDS_PERMISSION, block = true,
            )
            Text(
                stringResource(R.string.setup_option_c),
                color = c.muted, style = BrakeType.body,
            )
            SelectionContainer {
                BrakePanel { Text(PROVISION_COMMAND, color = c.text, style = BrakeType.code) }
            }
            Text(stringResource(R.string.setup_readme), color = c.muted, style = BrakeType.bodySmall)
        }
    }
}
