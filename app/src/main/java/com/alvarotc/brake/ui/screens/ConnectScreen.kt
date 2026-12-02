package com.alvarotc.brake.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.UiState
import com.alvarotc.brake.adb.PairingService
import com.alvarotc.brake.adb.PairingSession
import com.alvarotc.brake.adb.PairingState
import com.alvarotc.brake.core.PairingCode
import com.alvarotc.brake.ui.components.ButtonKind
import com.alvarotc.brake.ui.components.CodeField
import com.alvarotc.brake.ui.components.ErrorBlock
import com.alvarotc.brake.ui.components.PillKind
import com.alvarotc.brake.ui.components.RowShape
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.StatusPill
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType

const val GRANT_COMMAND = "adb shell pm grant com.alvarotc.brake android.permission.WRITE_SECURE_SETTINGS"

/** Pairs Brake with Wireless debugging once. The code is typed in a notification (the dialog closes on app switch). */
@Composable
fun ConnectScreen(state: UiState, vm: MainViewModel, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = Brake.colors
    val context = LocalContext.current
    val pairing by PairingSession.state.collectAsState()
    var notifGranted by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifGranted = it }
    var code by rememberSaveable { mutableStateOf("") }

    BackHandler { onClose() }
    LaunchedEffect(pairing) { if (pairing == PairingState.Success) vm.onPaired() }
    LaunchedEffect(Unit) {
        vm.refreshAdb()
        if (pairing == PairingState.Success || pairing is PairingState.Failed) PairingSession.reset()
    }

    val busy = pairing is PairingState.Searching || pairing is PairingState.WaitingForCode ||
        pairing is PairingState.Pairing || pairing is PairingState.Verifying

    Column(modifier.fillMaxSize()) {
        AppBar("Connect Brake", page = true)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Brake runs its own Wireless debugging connection. Pair once; after a reboot it reconnects by itself on Wi-Fi.",
                color = c.muted, style = BrakeType.body,
            )
            Text(
                "1. Turn on Developer options > Wireless debugging.\n" +
                    "2. Tap \"Pair device with pairing code\".\n" +
                    "3. Tap Start below, then pull down the notification and type the 6-digit code there. " +
                    "The dialog closes if you leave it, so keep it open until the notification says it is waiting.",
                color = c.text, style = BrakeType.body,
            )

            if (!state.adb.secureSettings) {
                Text(
                    "Recommended: grant WRITE_SECURE_SETTINGS once from a computer. Brake then switches Wireless debugging on " +
                        "by itself and keeps its authorization from expiring. It survives reboots and reinstalls, not an uninstall.",
                    color = c.muted, style = BrakeType.bodySmall,
                )
                SelectionContainer {
                    Text(
                        GRANT_COMMAND, color = c.text, style = BrakeType.code,
                        modifier = Modifier.fillMaxWidth().background(c.surface, RowShape).padding(16.dp),
                    )
                }
            } else {
                StatusPill(PillKind.Ok, "WRITE_SECURE_SETTINGS granted")
            }

            if (!notifGranted) {
                ErrorBlock("Notifications are off") {
                    Text(
                        "The pairing code is typed in a notification, so Brake needs permission to show one.",
                        color = c.text, style = BrakeType.bodySmall,
                    )
                }
                BrakeButton(
                    "Allow notifications", { askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    kind = ButtonKind.Secondary, block = true,
                )
            }

            when (val p = pairing) {
                PairingState.Idle -> Unit
                PairingState.Searching -> Status(PillKind.Off, "Looking for the pairing dialog", "Open \"Pair device with pairing code\" now.")
                is PairingState.WaitingForCode -> {
                    Status(PillKind.Ok, "Waiting for the code", p.error ?: "Type it in the notification, or here if you use split screen.")
                    CodeField(code, { code = it.filter { ch -> ch.isDigit() }.take(6) }, "6-digit code", mono = true)
                    BrakeButton(
                        "Pair", { PairingService.submitCode(context, code); code = "" },
                        enabled = PairingCode.parse(code) != null, block = true,
                    )
                }
                PairingState.Pairing -> Status(PillKind.Off, "Pairing", "One moment.")
                PairingState.Verifying -> Status(PillKind.Off, "Checking the connection", "Connecting and running a test command.")
                PairingState.Success -> Status(PillKind.Ok, "Connected", "Brake now uses its own connection.")
                is PairingState.Failed -> ErrorBlock("Could not connect") {
                    Text(p.message, color = c.text, style = BrakeType.bodySmall)
                }
            }

            when {
                busy -> BrakeButton("Cancel", { PairingService.stop(context) }, kind = ButtonKind.Secondary, block = true)
                pairing == PairingState.Success -> BrakeButton("Done", onClose, block = true)
                else -> {
                    BrakeButton(
                        if (pairing is PairingState.Failed) "Try again" else "Start",
                        { PairingService.start(context) }, enabled = notifGranted, block = true,
                    )
                    BrakeButton("Close", onClose, kind = ButtonKind.Secondary, block = true)
                }
            }
            Text(
                "Wireless debugging must be allowed on this Wi-Fi network (Android asks the first time you turn it on there).",
                color = c.muted, style = BrakeType.bodySmall,
            )
        }
    }
}

@Composable
private fun Status(kind: PillKind, title: String, detail: String) {
    val c = Brake.colors
    StatusPill(kind, title)
    Text(detail, color = c.text, style = BrakeType.bodySmall)
}
