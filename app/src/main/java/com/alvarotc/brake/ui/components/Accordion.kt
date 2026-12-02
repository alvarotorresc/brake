package com.alvarotc.brake.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Space
import com.alvarotc.brake.ui.theme.Touch

private const val ACCORDION_MS = 260

/**
 * A row that opens to show [content] under it (Help topics, licence texts). The whole row is the touch target, the
 * caret turns a quarter turn, and the body grows on the drawer curve. Reduced motion: no movement, just the change.
 * Put it inside a [BrakeGroup]; pass [divider] for every row after the first.
 */
@Composable
fun AccordionRow(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    divider: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Brake.colors
    val reduce = Brake.reduceMotion
    val turn by animateFloatAsState(
        if (expanded) 90f else 0f, if (reduce) tween(0) else tween(ACCORDION_MS, easing = BrakeMotion.Drawer), label = "caret",
    )
    val state = stringResource(if (expanded) R.string.a11y_expanded else R.string.a11y_collapsed)
    Column(modifier.fillMaxWidth()) {
        if (divider) BrakeDivider()
        Row(
            Modifier.fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = state }
                .defaultMinSize(minHeight = Touch.row)
                .padding(horizontal = Space.l, vertical = Space.s),
            horizontalArrangement = Arrangement.spacedBy(Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = c.text, style = BrakeType.row)
                if (subtitle != null) Text(subtitle, color = c.muted, style = BrakeType.bodySmall)
            }
            PhIcon(Ph.CaretRight, c.muted, 20.dp, Modifier.graphicsLayer { rotationZ = turn })
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (reduce) EnterTransition.None else expandVertically(tween(ACCORDION_MS, easing = BrakeMotion.Drawer)) + fadeIn(tween(ACCORDION_MS)),
            exit = if (reduce) ExitTransition.None else shrinkVertically(tween(ACCORDION_MS, easing = BrakeMotion.Drawer)) + fadeOut(tween(160)),
        ) {
            Column(Modifier.fillMaxWidth().padding(start = Space.l, end = Space.l, top = Space.xs, bottom = Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                content()
            }
        }
    }
}
