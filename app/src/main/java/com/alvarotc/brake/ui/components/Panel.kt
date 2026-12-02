package com.alvarotc.brake.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.Radius
import com.alvarotc.brake.ui.theme.Space

/** Surface, 20 dp corners and, in light, a 1 dp hairline so card separates from paper. The one container for panels and groups. */
@Composable
fun Modifier.brakePanelSurface(color: Color = Brake.colors.surface): Modifier {
    val c = Brake.colors
    return this
        .clip(Radius.Panel)
        .background(color)
        .then(if (c.hairline) Modifier.border(1.dp, c.line, Radius.Panel) else Modifier)
}

/** A padded panel for text and controls (Home states, Setup, Connect). */
@Composable
fun BrakePanel(
    modifier: Modifier = Modifier,
    color: Color = Brake.colors.surface,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().then(modifier).brakePanelSurface(color).padding(Space.panelPadding),
        verticalArrangement = verticalArrangement, content = content,
    )
}

/** The only divider: 1 dp hairline inset 16 dp on both sides. */
@Composable
fun BrakeDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(horizontal = Space.l).height(1.dp).background(Brake.colors.line))
}

/**
 * One row of a long list (lazy lists cannot live inside one [BrakeGroup]) drawn as a slice of a group:
 * rounded only at the first and last item, one hairline around the whole list in light.
 */
@Composable
fun Modifier.panelSlice(first: Boolean, last: Boolean): Modifier {
    val c = Brake.colors
    val r = Radius.panel
    val shape = RoundedCornerShape(
        topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
        bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp,
    )
    return this
        .clip(shape)
        .background(c.surface)
        .then(
            if (!c.hairline) Modifier
            else Modifier.drawWithContent {
                drawContent()
                val radius = r.toPx()
                val stroke = 1.dp.toPx()
                val extra = radius * 2
                val top = if (first) 0f else -extra
                val bottom = if (last) size.height else size.height + extra
                // The full group outline, clipped to this slice by the surrounding clip: only the sides (and corners at the ends) show.
                drawRoundRect(
                    c.line, Offset(stroke / 2, top + stroke / 2), Size(size.width - stroke, bottom - top - stroke),
                    CornerRadius(radius - stroke / 2), Stroke(stroke),
                )
            },
        )
}
