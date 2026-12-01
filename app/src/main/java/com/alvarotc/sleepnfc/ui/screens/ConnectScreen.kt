package com.alvarotc.sleepnfc.ui.screens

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
import com.alvarotc.sleepnfc.MainViewModel
import com.alvarotc.sleepnfc.UiState
import com.alvarotc.sleepnfc.adb.PairingService
import com.alvarotc.sleepnfc.adb.PairingSession
import com.alvarotc.sleepnfc.adb.PairingState
import com.alvarotc.sleepnfc.core.PairingCode
import com.alvarotc.sleepnfc.ui.components.ButtonKind
import com.alvarotc.sleepnfc.ui.components.CodeField
import com.alvarotc.sleepnfc.ui.components.ErrorBlock
import com.alvarotc.sleepnfc.ui.components.PillKind
import com.alvarotc.sleepnfc.ui.components.RowShape
import com.alvarotc.sleepnfc.ui.components.SleepButton
import com.alvarotc.sleepnfc.ui.components.StatusPill
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType

const val GRANT_COMMAND = "adb shell pm grant com.alvarotc.sleepnfc android.permission.WRITE_SECURE_SETTINGS"

/** Pairs SleepNFC with Wireless debugging once. The code is typed in a notification (the dialog closes on app switch). */
@Composable
fun ConnectScreen(state: UiState, vm: MainViewModel, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = Sleep.colors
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
        AppBar("Connect SleepNFC", page = true)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "SleepNFC runs its own Wireless debugging connection. Pair once; after a reboot it reconnects by itself on Wi-Fi.",
                color = c.muted, style = SleepType.body,
            )
            Text(
                "1. Turn on Developer options > Wireless debugging.\n" +
                    "2. Tap \"Pair device with pairing code\".\n" +
                    "3. Tap Start below, then pull down the notification and type the 6-digit code there. " +
                    "The dialog closes if you leave it, so keep it open until the notification says it is waiting.",
                color = c.text, style = SleepType.body,
            )

            if (!state.adb.secureSettings) {
                Text(
                    "Recommended: grant WRITE_SECURE_SETTINGS once from a computer. SleepNFC then switches Wireless debugging on " +
                        "by itself and keeps its authorization from expiring. It survives reboots and reinstalls, not an uninstall.",
                    color = c.muted, style = SleepType.bodySmall,
                )
                SelectionContainer {
                    Text(
                        GRANT_COMMAND, color = c.text, style = SleepType.code,
                        modifier = Modifier.fillMaxWidth().background(c.surface, RowShape).padding(16.dp),
                    )
                }
            } else {
                StatusPill(PillKind.Ok, "WRITE_SECURE_SETTINGS granted")
            }

            if (!notifGranted) {
                ErrorBlock("Notifications are off") {
                    Text(
                        "The pairing code is typed in a notification, so SleepNFC needs permission to show one.",
                        color = c.text, style = SleepType.bodySmall,
                    )
                }
                SleepButton(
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
                    SleepButton(
                        "Pair", { PairingService.submitCode(context, code); code = "" },
                        enabled = PairingCode.parse(code) != null, block = true,
                    )
                }
                PairingState.Pairing -> Status(PillKind.Off, "Pairing", "One moment.")
                PairingState.Verifying -> Status(PillKind.Off, "Checking the connection", "Connecting and running a test command.")
                PairingState.Success -> Status(PillKind.Ok, "Connected", "SleepNFC now uses its own connection.")
                is PairingState.Failed -> ErrorBlock("Could not connect") {
                    Text(p.message, color = c.text, style = SleepType.bodySmall)
                }
            }

            when {
                busy -> SleepButton("Cancel", { PairingService.stop(context) }, kind = ButtonKind.Secondary, block = true)
                pairing == PairingState.Success -> SleepButton("Done", onClose, block = true)
                else -> {
                    SleepButton(
                        if (pairing is PairingState.Failed) "Try again" else "Start",
                        { PairingService.start(context) }, enabled = notifGranted, block = true,
                    )
                    SleepButton("Close", onClose, kind = ButtonKind.Secondary, block = true)
                }
            }
            Text(
                "Wireless debugging must be allowed on this Wi-Fi network (Android asks the first time you turn it on there).",
                color = c.muted, style = SleepType.bodySmall,
            )
        }
    }
}

@Composable
private fun Status(kind: PillKind, title: String, detail: String) {
    val c = Sleep.colors
    StatusPill(kind, title)
    Text(detail, color = c.text, style = SleepType.bodySmall)
}
