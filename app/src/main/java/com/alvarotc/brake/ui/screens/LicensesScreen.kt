package com.alvarotc.brake.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R
import com.alvarotc.brake.about.LicenseCatalog
import com.alvarotc.brake.about.LicenseEntry
import com.alvarotc.brake.ui.components.AccordionRow
import com.alvarotc.brake.ui.components.BrakeGroup
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun android.content.Context.licenseAsset(file: String): String? =
    runCatching { assets.open("${LicenseCatalog.FOLDER}/$file").bufferedReader().use { it.readText() } }.getOrNull()

/** What Brake is built with. Tap an entry to read its licence; the texts ship in the app (assets/licenses). */
@Composable
fun LicensesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = Brake.colors
    val context = LocalContext.current
    val entries by produceState<List<LicenseEntry>?>(null) {
        value = withContext(Dispatchers.IO) { LicenseCatalog.parse(context.licenseAsset(LicenseCatalog.INDEX).orEmpty()) }
    }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize()) {
        BackHeader(stringResource(R.string.about_licenses), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.licenses_intro), color = c.muted, style = BrakeType.body)
            val list = entries
            when {
                list == null -> Unit
                list.isEmpty() -> Text(stringResource(R.string.licenses_list_error), color = c.danger, style = BrakeType.bodySmall)
                else -> BrakeGroup {
                    list.forEachIndexed { i, e ->
                        AccordionRow(
                            e.name, expanded = open == e.name, subtitle = e.license, divider = i > 0,
                            onToggle = { open = if (open == e.name) null else e.name },
                        ) {
                            // Read only while open, so the long GPL texts cost nothing until someone asks.
                            val text by produceState<String?>(null, e.file) { value = withContext(Dispatchers.IO) { context.licenseAsset(e.file) } }
                            SelectionContainer {
                                Text(text ?: stringResource(R.string.licenses_text_error), color = c.muted, style = BrakeType.code)
                            }
                        }
                    }
                }
            }
        }
    }
}
