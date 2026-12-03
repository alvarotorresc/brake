package com.alvarotc.brake.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.BuildConfig
import com.alvarotc.brake.MainViewModel
import com.alvarotc.brake.R
import com.alvarotc.brake.about.AboutLinks
import com.alvarotc.brake.about.AppVersion
import com.alvarotc.brake.about.WhatsNew
import com.alvarotc.brake.core.MessageKind
import com.alvarotc.brake.core.UiMessage
import com.alvarotc.brake.core.uiText
import com.alvarotc.brake.help.Concept
import com.alvarotc.brake.help.LocalExplainer
import com.alvarotc.brake.i18n.asString
import com.alvarotc.brake.ui.components.BrakeGroup
import com.alvarotc.brake.ui.components.BrakePanel
import com.alvarotc.brake.ui.components.GroupLabel
import com.alvarotc.brake.ui.components.Ph
import com.alvarotc.brake.ui.components.PhIcon
import com.alvarotc.brake.ui.components.SettingRow
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Space

private const val COPIED_MS = 1_600L

/** App mark, version (tap to copy), what changed, the author's links, licences and privacy. */
@Composable
fun AboutScreen(vm: MainViewModel, onBack: () -> Unit, onOpenLicenses: () -> Unit, modifier: Modifier = Modifier) {
    val c = Brake.colors
    val context = LocalContext.current
    val explain = LocalExplainer.current
    val version = AppVersion.format(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE).asString()
    val versionLabel = stringResource(R.string.about_version_label)
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(COPIED_MS)
            copied = false
        }
    }
    val open = { url: String ->
        // A phone with no browser throws; say so instead of crashing.
        val started = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.isSuccess
        if (!started) vm.showMessage(UiMessage(uiText(R.string.about_no_app), MessageKind.ERROR))
    }
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize()) {
        BackHeader(stringResource(R.string.settings_sec_about), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.padding(vertical = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_mark_closed), contentDescription = null, modifier = Modifier.size(48.dp))
                Column {
                    Text(stringResource(R.string.app_name), color = c.text, style = BrakeType.title)
                    Text(stringResource(R.string.about_tagline), color = c.muted, style = BrakeType.bodySmall)
                }
            }
            BrakeGroup {
                SettingRow(
                    stringResource(R.string.about_version),
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText(versionLabel, version))
                        copied = true
                        vm.showMessage(UiMessage(uiText(R.string.about_version_copied)))
                    },
                    value = if (copied) stringResource(R.string.about_copied) else version,
                    trailing = { PhIcon(Ph.Copy, c.muted, 20.dp) },
                )
            }
            Column {
                GroupLabel(stringResource(R.string.about_whats_new, BuildConfig.VERSION_NAME))
                BrakePanel(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    WhatsNew.items.forEach { Text(stringResource(it), color = c.text, style = BrakeType.bodySmall) }
                }
            }
            Column {
                GroupLabel(stringResource(R.string.about_made_by))
                BrakeGroup {
                    SettingRow(stringResource(R.string.about_website), onClick = { open(AboutLinks.WEBSITE) }, value = "alvarotc.com", trailing = { PhIcon(Ph.ArrowSquareOut, c.muted, 20.dp) })
                    SettingRow(
                        "GitHub", onClick = { open(AboutLinks.GITHUB) }, divider = true, value = "alvarotorresc",
                        trailing = { PhIcon(Ph.ArrowSquareOut, c.muted, 20.dp) },
                    )
                }
            }
            BrakeGroup {
                SettingRow(stringResource(R.string.about_licenses), onClick = onOpenLicenses, chevron = true)
                SettingRow(stringResource(R.string.about_privacy), onClick = { explain(Concept.PRIVACY) }, chevron = true, divider = true)
            }
        }
    }
}
