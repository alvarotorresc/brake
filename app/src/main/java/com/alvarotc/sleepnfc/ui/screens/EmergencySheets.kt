package com.alvarotc.sleepnfc.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.ui.components.CodeField
import com.alvarotc.sleepnfc.ui.components.RowShape
import com.alvarotc.sleepnfc.ui.components.SleepButton
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType

/** Shown once after pairing or regenerating. Cannot be dismissed without confirming. */
@Composable
fun ColumnScope.EmergencyCodesSheetContent(codes: List<String>, onDone: () -> Unit) {
    val c = Sleep.colors
    Text("Emergency codes", color = c.text, style = SleepType.title)
    Text(
        "Write them down on paper now. They are shown only once and each works once.",
        Modifier.padding(top = 4.dp), color = c.muted, style = SleepType.body,
    )
    SelectionContainer {
        Column(
            Modifier.padding(top = 18.dp, bottom = 18.dp).fillMaxWidth().background(c.background, RowShape).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            codes.forEach { Text(it, color = c.danger, style = SleepType.codeLarge) }
        }
    }
    SleepButton("I wrote them down", onDone, block = true)
}

/** Settings entry for the same code field the locked screen has inline. Also used when a card is lost. */
@Composable
fun ColumnScope.CodeEntrySheetContent(onSubmit: (String) -> Unit) {
    val c = Sleep.colors
    var code by rememberSaveable { mutableStateOf("") }
    Text("Emergency code", color = c.text, style = SleepType.title)
    Text(
        "A valid code unlocks the phone, even without the card, and lets you pair a new card. Each code works once.",
        Modifier.padding(top = 4.dp), color = c.muted, style = SleepType.body,
    )
    CodeField(code, { code = it }, "XXXX-XXXX-XXXX", Modifier.padding(top = 18.dp, bottom = 14.dp))
    SleepButton("Use code", { onSubmit(code) }, enabled = code.isNotBlank(), block = true)
}

/** Create or rename a profile. */
@Composable
fun ColumnScope.ProfileNameSheetContent(initial: String, onSubmit: (String) -> Unit) {
    val c = Sleep.colors
    val isNew = initial.isEmpty()
    var name by rememberSaveable(initial) { mutableStateOf(initial) }
    Text(if (isNew) "New profile" else "Rename profile", color = c.text, style = SleepType.title)
    Text("A short name, like Work or Night. Up to ${com.alvarotc.sleepnfc.core.ProfileRules.MAX_NAME} characters.", Modifier.padding(top = 4.dp), color = c.muted, style = SleepType.body)
    CodeField(name, { name = it.take(com.alvarotc.sleepnfc.core.ProfileRules.MAX_NAME) }, "Profile name", Modifier.padding(top = 18.dp, bottom = 14.dp), mono = false)
    SleepButton(if (isNew) "Create profile" else "Save name", { onSubmit(name) }, enabled = name.isNotBlank(), block = true)
}

@Composable
fun ColumnScope.DeleteProfileSheetContent(name: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val c = Sleep.colors
    Text("Delete $name?", color = c.text, style = SleepType.title)
    Text("Its app list goes with it. The apps themselves are not touched.", Modifier.padding(top = 4.dp, bottom = 18.dp), color = c.muted, style = SleepType.body)
    SleepButton("Delete profile", onConfirm, kind = com.alvarotc.sleepnfc.ui.components.ButtonKind.Danger, block = true)
    androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 10.dp))
    SleepButton("Keep it", onCancel, kind = com.alvarotc.sleepnfc.ui.components.ButtonKind.Secondary, block = true)
}
