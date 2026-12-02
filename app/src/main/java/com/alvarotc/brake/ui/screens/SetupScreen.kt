package com.alvarotc.brake.ui.screens

import com.alvarotc.brake.ui.components.BrakePanel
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
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.UiState
import com.alvarotc.brake.core.EmptyState
import com.alvarotc.brake.core.Mode
import com.alvarotc.brake.core.isLocked
import com.alvarotc.brake.ui.components.EmptyStateView
import com.alvarotc.brake.ui.components.ErrorBlock
import com.alvarotc.brake.ui.components.PillKind
import com.alvarotc.brake.ui.components.RowShape
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.StatusPill
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType

const val PROVISION_COMMAND = "adb shell dpm set-device-owner com.alvarotc.brake/.AdminReceiver"

/** Shown while no enforcer is ready: the connection is not made yet. */
@Composable
fun SetupScreen(state: UiState, vm: MainViewModel, onConnect: () -> Unit, modifier: Modifier = Modifier) {
    val c = Brake.colors
    Column(modifier.fillMaxSize()) {
        AppBar("Brake")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            EmptyStateView(EmptyState.NO_CONNECTION, illustrationWidth = 180.dp)
            if (state.snapshot.state.isLocked) {
                ErrorBlock("Locked, but not connected.") {
                    Text("Apps stay paused. Connect Brake to unlock.", color = c.text, style = BrakeType.bodySmall)
                }
            }
            Text("Brake needs a connection", color = c.text, style = BrakeType.title)
            Text(
                "Option A, own connection (recommended): pair Brake once with Wireless debugging. No other app needed.",
                color = c.muted, style = BrakeType.body,
            )
            BrakeButton("Connect Brake", onConnect, block = true)
            Text(
                "Option B, Shizuku: install Shizuku from the Play Store, start it with Wireless debugging (Developer options), then grant permission.",
                color = c.muted, style = BrakeType.body,
            )
            BrakeButton(
                "Grant Shizuku permission", vm::requestShizukuPermission,
                kind = com.alvarotc.brake.ui.components.ButtonKind.Secondary,
                enabled = state.mode == Mode.SHIZUKU_NEEDS_PERMISSION, block = true,
            )
            Text(
                "Option C, Device Owner (stronger): remove all accounts, private space, work profile and extra users, then run:",
                color = c.muted, style = BrakeType.body,
            )
            SelectionContainer {
                BrakePanel { Text(PROVISION_COMMAND, color = c.text, style = BrakeType.code) }
            }
            Text("See the README for details.", color = c.muted, style = BrakeType.bodySmall)
        }
    }
}
