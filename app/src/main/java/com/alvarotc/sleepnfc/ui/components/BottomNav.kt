package com.alvarotc.sleepnfc.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.ui.theme.Cobalt
import com.alvarotc.sleepnfc.ui.theme.FloodScrim
import com.alvarotc.sleepnfc.ui.theme.Ink
import com.alvarotc.sleepnfc.ui.theme.OnFlood
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType
import com.alvarotc.sleepnfc.ui.theme.Volt
import com.alvarotc.sleepnfc.ui.theme.White

enum class Tab(val label: String, val glyph: Glyph) {
    Home("Home", Glyph.Home), Activity("Activity", Glyph.Activity), Settings("Settings", Glyph.Settings)
}

/** Pill nav bar. Over the flood it goes translucent black and the active item turns volt. */
@Composable
fun BottomNav(selected: Tab, onSelect: (Tab) -> Unit, flood: State<Float>, modifier: Modifier = Modifier) {
    val c = Sleep.colors
    val f = flood.value
    val container = lerp(c.surface, Color(0x33000000), f)
    Row(
        modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).fillMaxWidth()
            .background(container, CircleShape)
            .then(if (c.hairline) Modifier.border(1.dp, lerp(c.line, Color.Transparent, f), CircleShape) else Modifier)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tab.entries.forEach { tab ->
            NavItem(tab, tab == selected, f, { onSelect(tab) })
        }
    }
}

@Composable
private fun RowScope.NavItem(tab: Tab, on: Boolean, f: Float, onClick: () -> Unit) {
    val c = Sleep.colors
    val activeBg = lerp(Cobalt, Volt, f)
    val activeFg = lerp(White, Ink, f)
    val idleFg = lerp(c.muted, OnFlood, f)
    val bg by animateColorAsState(if (on) activeBg else Color.Transparent, tween(SleepMotion.CHIP, easing = SleepMotion.EaseOut), label = "navBg")
    val fg by animateColorAsState(if (on) activeFg else idleFg, tween(SleepMotion.CHIP, easing = SleepMotion.EaseOut), label = "navFg")
    Column(
        Modifier.weight(1f).heightIn(min = 56.dp)
            .sleepClickable(onClick, role = Role.Tab, pressScale = 0.97f, focusColor = if (f > 0.5f) Volt else c.mark)
            .background(bg, CircleShape)
            .semantics { this.selected = on },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        GlyphIcon(tab.glyph, fg, 24.dp)
        Text(tab.label, color = fg, style = SleepType.nav)
    }
}
