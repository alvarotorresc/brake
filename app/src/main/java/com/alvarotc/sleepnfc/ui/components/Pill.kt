package com.alvarotc.sleepnfc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.ui.theme.Cobalt
import com.alvarotc.sleepnfc.ui.theme.Ink
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType
import com.alvarotc.sleepnfc.ui.theme.Volt
import com.alvarotc.sleepnfc.ui.theme.White

enum class PillKind { Unlocked, LockedCard, LockedApp, Ok, Off }

/** A real status, never decoration: lock state or connection. */
@Composable
fun StatusPill(kind: PillKind, text: String, modifier: Modifier = Modifier) {
    val c = Sleep.colors
    val bg: Color
    val fg: Color
    when (kind) {
        PillKind.Unlocked -> { bg = Color.Transparent; fg = c.text }
        PillKind.LockedCard -> { bg = Volt; fg = Ink }
        PillKind.LockedApp -> { bg = White; fg = Cobalt }
        PillKind.Ok -> { bg = c.text; fg = c.background }
        PillKind.Off -> { bg = c.danger; fg = c.onDanger }
    }
    Row(
        modifier
            .defaultMinSize(minHeight = 32.dp)
            .background(bg, CircleShape)
            .then(if (kind == PillKind.Unlocked) Modifier.border(2.dp, c.text, CircleShape) else Modifier)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = fg, style = SleepType.pill, maxLines = 1)
    }
}
