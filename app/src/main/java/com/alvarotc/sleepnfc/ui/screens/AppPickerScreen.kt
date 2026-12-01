package com.alvarotc.sleepnfc.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.MainViewModel
import com.alvarotc.sleepnfc.UiState
import com.alvarotc.sleepnfc.core.isLocked
import com.alvarotc.sleepnfc.ui.components.AppTile
import com.alvarotc.sleepnfc.ui.components.Glyph
import com.alvarotc.sleepnfc.ui.components.GlyphIcon
import com.alvarotc.sleepnfc.ui.components.SleepCheck
import com.alvarotc.sleepnfc.ui.components.hairline
import com.alvarotc.sleepnfc.ui.components.sleepClickable
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType

/** The single profile ("Default"): which apps pause when you lock. Not editable while locked. */
@Composable
fun AppPickerScreen(state: UiState, vm: MainViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = Sleep.colors
    val locked = state.snapshot.state.isLocked
    val count = state.snapshot.blocked.size
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).sleepClickable(onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(Glyph.Back, c.text, 24.dp) }
            Text("Default profile", color = c.text, style = SleepType.title)
        }
        Text(
            if (locked) "Locked. The list can't change until you unlock."
            else if (count == 0) "Pick the apps that pause when you lock."
            else "$count ${if (count == 1) "app" else "apps"} pause when you lock.",
            Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp), color = c.muted, style = SleepType.body,
        )
        if (state.apps.isEmpty()) {
            Text("No apps found to block.", Modifier.padding(horizontal = 20.dp), color = c.muted, style = SleepType.body)
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            itemsIndexed(state.apps, key = { _, a -> a.packageName }) { i, app ->
                val first = i == 0
                val last = i == state.apps.lastIndex
                val shape = RoundedCornerShape(
                    topStart = if (first) 20.dp else 0.dp, topEnd = if (first) 20.dp else 0.dp,
                    bottomStart = if (last) 20.dp else 0.dp, bottomEnd = if (last) 20.dp else 0.dp,
                )
                val on = app.packageName in state.snapshot.blocked
                Row(
                    Modifier.fillMaxWidth()
                        .sleepClickable({ vm.toggleApp(app.packageName, !on) }, enabled = !locked, role = Role.Checkbox, shape = shape, pressScale = 0.99f)
                        .background(c.surface)
                        .then(hairline(c)?.let { Modifier.border(it, shape) } ?: Modifier)
                        .drawBehind { if (!first) drawLine(c.line, Offset(16.dp.toPx(), 0f), Offset(size.width - 16.dp.toPx(), 0f), 1.dp.toPx()) }
                        .alpha(if (locked) 0.6f else 1f)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTile(app.packageName)
                    Column(Modifier.weight(1f)) {
                        Text(app.label, color = c.text, style = SleepType.row, maxLines = 1)
                        Text(app.packageName, color = c.muted, style = SleepType.label, maxLines = 1)
                    }
                    SleepCheck(on)
                }
            }
        }
    }
}
