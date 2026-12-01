package com.alvarotc.sleepnfc.ui.screens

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
import com.alvarotc.sleepnfc.MainViewModel
import com.alvarotc.sleepnfc.UiState
import com.alvarotc.sleepnfc.core.Mode
import com.alvarotc.sleepnfc.core.isLocked
import com.alvarotc.sleepnfc.ui.components.ErrorBlock
import com.alvarotc.sleepnfc.ui.components.PillKind
import com.alvarotc.sleepnfc.ui.components.RowShape
import com.alvarotc.sleepnfc.ui.components.SleepButton
import com.alvarotc.sleepnfc.ui.components.StatusPill
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType

const val PROVISION_COMMAND = "adb shell dpm set-device-owner com.alvarotc.sleepnfc/.AdminReceiver"

/** Shown while no enforcer is ready: the connection is not made yet. */
@Composable
fun SetupScreen(state: UiState, vm: MainViewModel, modifier: Modifier = Modifier) {
    val c = Sleep.colors
    Column(modifier.fillMaxSize()) {
        AppBar("SleepNFC")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            StatusPill(PillKind.Off, "Not connected")
            if (state.snapshot.state.isLocked) {
                ErrorBlock("Locked, but Shizuku is not available.") {
                    Text("Apps stay paused. Start Shizuku to unlock.", color = c.text, style = SleepType.bodySmall)
                }
            }
            Text("SleepNFC needs an enforcer", color = c.text, style = SleepType.title)
            Text(
                when (state.mode) {
                    Mode.SHIZUKU_NOT_INSTALLED -> "Shizuku is not installed."
                    Mode.SHIZUKU_NOT_RUNNING -> "Shizuku is installed but not running. Start it again (it stops on reboot)."
                    else -> "Shizuku is running but SleepNFC has no permission yet."
                },
                color = c.text, style = SleepType.row,
            )
            Text(
                "Option A, Shizuku: install Shizuku from the Play Store, start it with Wireless debugging (Developer options), then grant permission.",
                color = c.muted, style = SleepType.body,
            )
            SleepButton(
                "Grant Shizuku permission", vm::requestShizukuPermission,
                enabled = state.mode == Mode.SHIZUKU_NEEDS_PERMISSION, block = true,
            )
            Text(
                "Option B, Device Owner (stronger): remove all accounts, private space, work profile and extra users, then run:",
                color = c.muted, style = SleepType.body,
            )
            SelectionContainer {
                Text(
                    PROVISION_COMMAND, color = c.text, style = SleepType.code,
                    modifier = Modifier.fillMaxWidth().background(c.surface, RowShape).padding(16.dp),
                )
            }
            Text("See the README for details.", color = c.muted, style = SleepType.bodySmall)
        }
    }
}
