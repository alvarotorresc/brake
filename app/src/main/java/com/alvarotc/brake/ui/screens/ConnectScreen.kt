package com.alvarotc.brake.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.R
import com.alvarotc.brake.UiState
import com.alvarotc.brake.adb.PairingService
import com.alvarotc.brake.adb.PairingSession
import com.alvarotc.brake.adb.PairingState
import com.alvarotc.brake.core.PairingCode
import com.alvarotc.brake.i18n.asString
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.BrakePanel
import com.alvarotc.brake.ui.components.ButtonKind
import com.alvarotc.brake.ui.components.CodeField
import com.alvarotc.brake.ui.components.ErrorBlock
import com.alvarotc.brake.ui.components.PillKind
import com.alvarotc.brake.ui.components.RowShape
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

    LaunchedEffect(pairing) { if (pairing == PairingState.Success) vm.onPaired() }
    LaunchedEffect(Unit) {
        vm.refreshAdb()
        if (pairing == PairingState.Success || pairing is PairingState.Failed) PairingSession.reset()
    }

    val busy = pairing is PairingState.Searching || pairing is PairingState.WaitingForCode ||
        pairing is PairingState.Pairing || pairing is PairingState.Verifying

    Column(modifier.fillMaxSize()) {
        AppBar(stringResource(R.string.settings_connect_brake), page = true)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(R.string.connect_intro),
                color = c.muted, style = BrakeType.body,
            )
            Text(
                stringResource(R.string.connect_steps),
                color = c.text, style = BrakeType.body,
            )

            if (!state.adb.secureSettings) {
                Text(
                    stringResource(R.string.connect_secure_hint),
                    color = c.muted, style = BrakeType.bodySmall,
                )
                SelectionContainer {
                    BrakePanel { Text(GRANT_COMMAND, color = c.text, style = BrakeType.code) }
                }
            } else {
                StatusPill(PillKind.Ok, stringResource(R.string.connect_secure_granted))
            }

            if (!notifGranted) {
                ErrorBlock(stringResource(R.string.connect_notif_off_title)) {
                    Text(
                        stringResource(R.string.connect_notif_off_body),
                        color = c.text, style = BrakeType.bodySmall,
                    )
                }
                BrakeButton(
                    stringResource(R.string.connect_allow_notif), { askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    kind = ButtonKind.Secondary, block = true,
                )
            }

            when (val p = pairing) {
                PairingState.Idle -> Unit
                PairingState.Searching -> Status(PillKind.Working, stringResource(R.string.pair_notif_searching_title), stringResource(R.string.connect_open_dialog))
                is PairingState.WaitingForCode -> {
                    Status(
                        PillKind.Working, stringResource(R.string.connect_waiting_title),
                        p.error?.asString() ?: stringResource(R.string.connect_waiting_body),
                    )
                    CodeField(code, { code = it.filter { ch -> ch.isDigit() }.take(6) }, stringResource(R.string.connect_code_hint), mono = true)
                    BrakeButton(
                        stringResource(R.string.connect_pair), { PairingService.submitCode(context, code); code = "" },
                        enabled = PairingCode.parse(code) != null, block = true,
                    )
                }
                PairingState.Pairing -> Status(PillKind.Working, stringResource(R.string.pair_notif_pairing), stringResource(R.string.pair_notif_one_moment))
                PairingState.Verifying -> Status(PillKind.Working, stringResource(R.string.pair_notif_verifying), stringResource(R.string.connect_verifying_body))
                PairingState.Success -> Status(PillKind.Ok, stringResource(R.string.settings_connected), stringResource(R.string.connect_success_body))
                is PairingState.Failed -> ErrorBlock(stringResource(R.string.msg_connection_failed_title)) {
                    Text(p.message.asString(), color = c.text, style = BrakeType.bodySmall)
                }
            }

            when {
                busy -> BrakeButton(stringResource(R.string.pair_cancel), { PairingService.stop(context) }, kind = ButtonKind.Secondary, block = true)
                pairing == PairingState.Success -> BrakeButton(stringResource(R.string.tut_done), onClose, block = true)
                else -> {
                    BrakeButton(
                        stringResource(if (pairing is PairingState.Failed) R.string.msg_action_try_again else R.string.connect_start),
                        { PairingService.start(context) }, enabled = notifGranted, block = true,
                    )
                    BrakeButton(stringResource(R.string.connect_close), onClose, kind = ButtonKind.Secondary, block = true)
                }
            }
            Text(
                stringResource(R.string.connect_footer),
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
