package com.alvarotc.brake.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing on the 4/8 grid. Screen and sheet margin 20, between blocks 16, label to content 8, between sections 24. */
object Space {
    val xs: Dp = 4.dp
    val s: Dp = 8.dp
    val m: Dp = 12.dp
    val l: Dp = 16.dp
    val screen: Dp = 20.dp
    val section: Dp = 24.dp
    val xl: Dp = 32.dp
    val panelPadding: Dp = 16.dp

    /** Every value above, for tests. 20 is the one screen margin the design keeps off the 4/8 grid. */
    val all: List<Dp> = listOf(xs, s, m, l, screen, section, xl, panelPadding)
}

/** Four named radii plus stadium for anything you can tap. */
object Radius {
    val tile: Dp = 12.dp
    val panel: Dp = 20.dp
    val scene: Dp = 24.dp
    val sheet: Dp = 28.dp

    val Tile = RoundedCornerShape(tile)
    val Panel = RoundedCornerShape(panel)
    val Scene = RoundedCornerShape(scene)
    val Sheet = RoundedCornerShape(topStart = sheet, topEnd = sheet)
    val Stadium = CircleShape
}

/** Touch targets and control sizes. Everything tappable is at least [minTouch] in both directions. */
object Touch {
    val minTouch: Dp = 48.dp
    val button: Dp = 56.dp
    val buttonBig: Dp = 64.dp
    val chip: Dp = 44.dp
    val chipSmall: Dp = 40.dp
    val row: Dp = 56.dp
    val navItem: Dp = 56.dp
    val switchWidth: Dp = 52.dp
    val switchHeight: Dp = 32.dp
    val pill: Dp = 32.dp
    val buttonLip: Dp = 4.dp
    val buttonSink: Dp = 3.dp

    /** Hit height of a control: its look can be smaller, the tappable area never is. */
    fun hit(visible: Dp): Dp = if (visible < minTouch) minTouch else visible
}
