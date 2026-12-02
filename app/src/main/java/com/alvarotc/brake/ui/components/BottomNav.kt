package com.alvarotc.brake.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Radius
import com.alvarotc.brake.ui.theme.Touch

/** Each tab has a regular icon and a filled one: only the selected tab shows the fill. */
enum class Tab(@StringRes val label: Int, @DrawableRes val icon: Int, @DrawableRes val iconFill: Int) {
    Home(R.string.nav_home, Ph.House, Ph.HouseFill),
    Activity(R.string.nav_activity, Ph.ChartBar, Ph.ChartBarFill),
    Settings(R.string.nav_settings, Ph.Sliders, Ph.SlidersFill),
}

private val NavPad = 4.dp
private val NavGap = 4.dp
private val IndicatorLip = 3.dp

/**
 * Pill nav bar: card surface with a hairline in light, and an accent indicator with a 3 dp lip that springs
 * between tabs. The palette comes from [Brake.colors], which already follows the flood.
 */
@Composable
fun BottomNav(selected: Tab, onSelect: (Tab) -> Unit, flood: State<Float>, modifier: Modifier = Modifier) {
    val c = Brake.colors
    val reduce = Brake.reduceMotion
    // The flood progress is read here so the bar recomposes while the palette moves.
    flood.value
    BoxWithConstraints(
        modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).fillMaxWidth()
            .background(c.surface, Radius.Stadium)
            .then(if (c.hairline) Modifier.border(1.dp, c.line, Radius.Stadium) else Modifier),
    ) {
        val count = Tab.entries.size
        val itemWidth = (maxWidth - NavPad * 2 - NavGap * (count - 1)) / count
        val x by animateDpAsState(
            (itemWidth + NavGap) * selected.ordinal,
            if (reduce) tween(100) else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            label = "navIndicator",
        )
        Row(
            Modifier.offset(x = NavPad + x, y = NavPad).size(itemWidth, Touch.navItem)
                .drawBehind {
                    drawRoundRect(c.accentLip, Offset(0f, IndicatorLip.toPx()), size, CornerRadius(size.height / 2))
                    drawRoundRect(c.accent, Offset.Zero, size, CornerRadius(size.height / 2))
                },
        ) {}
        Row(Modifier.padding(NavPad), horizontalArrangement = Arrangement.spacedBy(NavGap)) {
            Tab.entries.forEach { tab -> NavItem(tab, tab == selected) { onSelect(tab) } }
        }
    }
}

@Composable
private fun RowScope.NavItem(tab: Tab, on: Boolean, onClick: () -> Unit) {
    val c = Brake.colors
    val fg by animateColorAsState(if (on) c.onAccent else c.muted, tween(BrakeMotion.CHIP, easing = BrakeMotion.EaseOut), label = "navFg")
    Column(
        Modifier.weight(1f).heightIn(min = Touch.navItem)
            .brakeClickable(onClick, role = Role.Tab, pressScale = 0.97f)
            .semantics { this.selected = on },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        PhIcon(if (on) tab.iconFill else tab.icon, fg, 24.dp)
        Text(stringResource(tab.label), color = fg, style = BrakeType.nav)
    }
}
