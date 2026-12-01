package com.alvarotc.sleepnfc.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.MainViewModel
import com.alvarotc.sleepnfc.Pending
import com.alvarotc.sleepnfc.UiState
import com.alvarotc.sleepnfc.core.LockState
import com.alvarotc.sleepnfc.core.Mode
import com.alvarotc.sleepnfc.core.isLocked

const val PROVISION_COMMAND = "adb shell dpm set-device-owner com.alvarotc.sleepnfc/.AdminReceiver"

@Composable
fun SleepTheme(content: @Composable () -> Unit) {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun MainScreen(state: UiState, vm: MainViewModel) {
    Surface(Modifier.fillMaxSize()) {
        when {
            !state.loaded -> Unit
            !state.mode.ready -> SetupScreen(state, vm)
            else -> OwnerScreen(state, vm)
        }
    }
}

@Composable
private fun SetupScreen(state: UiState, vm: MainViewModel) {
    Column(Modifier.statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.snapshot.state.isLocked) {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
                Text(
                    "Locked, but Shizuku is not available. Apps stay paused. Start Shizuku to unlock.",
                    Modifier.padding(16.dp),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Text("SleepNFC needs an enforcer", style = MaterialTheme.typography.headlineSmall)
        Text(
            when (state.mode) {
                Mode.SHIZUKU_NOT_INSTALLED -> "Shizuku is not installed."
                Mode.SHIZUKU_NOT_RUNNING -> "Shizuku is installed but not running. Start it again (it stops on reboot)."
                else -> "Shizuku is running but SleepNFC has no permission yet."
            },
            fontWeight = FontWeight.Bold,
        )
        Text("Option A, Shizuku: install Shizuku from the Play Store, start it with Wireless debugging (Developer options), then grant permission.")
        Button(onClick = vm::requestShizukuPermission, enabled = state.mode == Mode.SHIZUKU_NEEDS_PERMISSION) {
            Text("Grant Shizuku permission")
        }
        Text("Option B, Device Owner (stronger): remove all accounts, private space, work profile and extra users, then run:")
        SelectionContainer {
            Text(PROVISION_COMMAND, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }
        Text("See the README for details.")
    }
}

@Composable
private fun OwnerScreen(state: UiState, vm: MainViewModel) {
    val snap = state.snapshot
    val locked = snap.state.isLocked
    var code by remember { mutableStateOf("") }

    state.newCodes?.let { codes ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Emergency codes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Write them down on paper now. They are shown only once and each works once.")
                    SelectionContainer {
                        Column {
                            codes.forEach {
                                Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ vm.dismissCodes() }) { Text("I wrote them down") } },
        )
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            val title = when (snap.state) {
                LockState.UNLOCKED -> "Unlocked"
                LockState.LOCKED_NFC -> "Locked via NFC"
                LockState.LOCKED_APP -> "Locked from app"
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.headlineMedium)
                    Text("${snap.blocked.size} app(s) selected")
                    if (snap.state == LockState.LOCKED_NFC) Text("Only the card or an emergency code can unlock.")
                    if (!state.nfcAvailable) Text("This device has no NFC.")
                    else if (!state.nfcEnabled) Text("NFC is turned off in system settings.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = vm::lockFromApp, enabled = !locked) { Text("Lock") }
                        OutlinedButton(
                            onClick = vm::unlockFromApp,
                            enabled = snap.state == LockState.LOCKED_APP,
                        ) { Text("Unlock") }
                    }
                    Text("Tap the card at any time to lock (NFC) or unlock.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        state.message?.let { msg ->
            item {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Row(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, Modifier.weight(1f))
                        TextButton({ vm.dismissMessage() }) { Text("OK") }
                    }
                }
            }
        }

        if (snap.failedPackages.isNotEmpty()) {
            item {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Could not (un)suspend these packages:", fontWeight = FontWeight.Bold)
                        snap.failedPackages.forEach { Text(it, fontFamily = FontFamily.Monospace) }
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Card", style = MaterialTheme.typography.titleMedium)
                    if (state.pending != Pending.NONE) {
                        Text(pendingText(state.pending), fontWeight = FontWeight.Bold)
                        OutlinedButton({ vm.setPending(Pending.NONE) }) { Text("Cancel") }
                    } else if (snap.card == null || snap.repairAllowed) {
                        Text(if (snap.card == null) "No card paired." else "Replacement allowed: the old card stops working.")
                        Button({ vm.setPending(Pending.PAIR) }, enabled = !locked) { Text("Pair card") }
                    } else {
                        Text("Card paired. ${snap.codes.size} emergency code(s) left.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton({ vm.setPending(Pending.AUTHORIZE_REPAIR) }, enabled = !locked) { Text("Replace card") }
                            OutlinedButton({ vm.setPending(Pending.REGENERATE) }) { Text("New codes") }
                        }
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Emergency code", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("XXXX-XXXX-XXXX") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(onClick = { vm.unlockWithCode(code); code = "" }, enabled = code.isNotBlank()) {
                        Text("Use code (unlock / lost card)")
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Harden", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Switch(checked = snap.hardening, onCheckedChange = vm::setHardening, enabled = !locked && state.mode == Mode.DEVICE_OWNER)
                    }
                    Text(
                        if (state.mode != Mode.DEVICE_OWNER) "Not available in Shizuku mode (needs Device Owner)." else
                        "WARNING: ON blocks uninstall, safe mode, factory reset from Settings and DISABLES ADB " +
                            "(debugging features), which removes the escape hatch. Only change it while unlocked.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Remove device owner", style = MaterialTheme.typography.titleMedium)
                    if (state.mode == Mode.DEVICE_OWNER) {
                        Text("Needed to uninstall. Only while unlocked, with the card.", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(
                            { vm.setPending(Pending.REMOVE_OWNER) },
                            enabled = !locked && snap.card != null && state.pending == Pending.NONE,
                        ) { Text("Remove (tap card)") }
                    } else {
                        Text("Shizuku mode: no device owner to remove. Uninstall normally.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Text(
                if (locked) "Apps to block (locked, cannot edit)" else "Apps to block",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(state.apps, key = { it.packageName }) { app ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = app.packageName in snap.blocked,
                    onCheckedChange = { vm.toggleApp(app.packageName, it) },
                    enabled = !locked,
                )
                Column {
                    Text(app.label)
                    Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun pendingText(p: Pending): String = when (p) {
    Pending.PAIR -> "Tap the card or tag to pair now (it will be overwritten)."
    Pending.REGENERATE -> "Tap the current card to generate new emergency codes."
    Pending.REMOVE_OWNER -> "Tap the current card to remove device owner."
    Pending.AUTHORIZE_REPAIR -> "Tap the CURRENT card to authorize replacing it."
    Pending.NONE -> ""
}
