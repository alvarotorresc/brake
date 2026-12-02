package com.alvarotc.brake.ui.screens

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R
import com.alvarotc.brake.core.EmptyState
import com.alvarotc.brake.core.UiText
import com.alvarotc.brake.i18n.asString
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.CodeField
import com.alvarotc.brake.ui.components.IdleMotion
import com.alvarotc.brake.ui.components.IllustrationView
import com.alvarotc.brake.ui.components.RowShape
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType

/** Shown once after pairing or regenerating. Cannot be dismissed without confirming. */
@Composable
fun ColumnScope.EmergencyCodesSheetContent(codes: List<String>, onDone: () -> Unit) {
    val c = Brake.colors
    Text(stringResource(R.string.sheet_codes_title), color = c.text, style = BrakeType.title)
    Text(
        stringResource(R.string.sheet_codes_body),
        Modifier.padding(top = 4.dp), color = c.muted, style = BrakeType.body,
    )
    SelectionContainer {
        Column(
            Modifier.padding(top = 18.dp, bottom = 18.dp).fillMaxWidth().background(c.background, RowShape).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            codes.forEach { Text(it, color = c.danger, style = BrakeType.codeLarge) }
        }
    }
    BrakeButton(stringResource(R.string.sheet_codes_done), onDone, block = true)
}

/** Settings entry for the same code field the locked screen has inline. Also used when a card is lost. */
@Composable
fun ColumnScope.CodeEntrySheetContent(error: UiText?, onEdit: () -> Unit, onSubmit: (String) -> Unit) {
    val c = Brake.colors
    var code by rememberSaveable { mutableStateOf("") }
    // Small and still: a sheet with a keyboard open has little room.
    IllustrationView(EmptyState.KEY_LOST.illustration, Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp), maxWidth = 140.dp, idle = IdleMotion.FLOAT)
    Text(stringResource(R.string.home_emergency_code), color = c.text, style = BrakeType.title)
    Text(
        stringResource(R.string.sheet_code_entry_body),
        Modifier.padding(top = 4.dp), color = c.muted, style = BrakeType.body,
    )
    CodeField(code, { code = it; onEdit() }, "XXXX-XXXX-XXXX", Modifier.padding(top = 18.dp, bottom = if (error == null) 14.dp else 6.dp))
    FieldError(error, Modifier.padding(bottom = 14.dp))
    BrakeButton(stringResource(R.string.sheet_use_code), { onSubmit(code) }, enabled = code.isNotBlank(), block = true)
}

/** Error under a field. Announced when it appears; a field error never floats. */
@Composable
fun FieldError(text: UiText?, modifier: Modifier = Modifier) {
    if (text == null) return
    Text(
        text.asString(), modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = Brake.colors.danger, style = BrakeType.bodySmall,
    )
}

/**
 * Create or rename a profile. [problem] is the reason the name cannot be used (empty, taken) or null; it is shown
 * under the field after a first try, and the sheet stays open until the name is good.
 */
@Composable
fun ColumnScope.ProfileNameSheetContent(initial: String, problem: (String) -> UiText?, onSubmit: (String) -> Unit) {
    val c = Brake.colors
    val isNew = initial.isEmpty()
    var name by rememberSaveable(initial) { mutableStateOf(initial) }
    var tried by rememberSaveable(initial) { mutableStateOf(false) }
    val error = if (tried) problem(name) else null
    Text(stringResource(if (isNew) R.string.sheet_new_profile else R.string.sheet_rename_profile), color = c.text, style = BrakeType.title)
    Text(pluralStringResource(R.plurals.sheet_name_hint, com.alvarotc.brake.core.ProfileRules.MAX_NAME, com.alvarotc.brake.core.ProfileRules.MAX_NAME), Modifier.padding(top = 4.dp), color = c.muted, style = BrakeType.body)
    CodeField(name, { name = it.take(com.alvarotc.brake.core.ProfileRules.MAX_NAME) }, stringResource(R.string.sheet_profile_name), Modifier.padding(top = 18.dp, bottom = if (error == null) 14.dp else 6.dp), mono = false)
    FieldError(error, Modifier.padding(bottom = 14.dp))
    BrakeButton(
        stringResource(if (isNew) R.string.sheet_create_profile else R.string.sheet_save_name),
        { if (problem(name) == null) onSubmit(name) else tried = true },
        enabled = name.isNotBlank(), block = true,
    )
}

@Composable
fun ColumnScope.DeleteProfileSheetContent(name: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val c = Brake.colors
    Text(stringResource(R.string.sheet_delete_title, name), color = c.text, style = BrakeType.title)
    Text(stringResource(R.string.sheet_delete_body), Modifier.padding(top = 4.dp, bottom = 18.dp), color = c.muted, style = BrakeType.body)
    BrakeButton(stringResource(R.string.sheet_delete_profile), onConfirm, kind = com.alvarotc.brake.ui.components.ButtonKind.Danger, block = true)
    androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 10.dp))
    BrakeButton(stringResource(R.string.sheet_keep_it), onCancel, kind = com.alvarotc.brake.ui.components.ButtonKind.Secondary, block = true)
}
