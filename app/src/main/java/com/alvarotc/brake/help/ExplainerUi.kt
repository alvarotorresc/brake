package com.alvarotc.brake.help

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.ButtonKind
import com.alvarotc.brake.ui.components.Ph
import com.alvarotc.brake.ui.components.PhIcon
import com.alvarotc.brake.ui.components.brakeClickable
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Marigold
import com.alvarotc.brake.ui.theme.OnMarigold
import com.alvarotc.brake.ui.theme.Space

/** What a "?" does. Provided once by the main screen: it opens the explainer sheet for the concept. */
val LocalExplainer = compositionLocalOf<(Concept) -> Unit> { {} }

@DrawableRes
private fun Glyph.res(): Int = when (this) {
    Glyph.BELL -> R.drawable.ph_bell
    Glyph.BELL_SLASH -> R.drawable.ph_bell_slash
    Glyph.BRIEFCASE -> R.drawable.ph_briefcase
    Glyph.CALENDAR_CHECK -> R.drawable.ph_calendar_check
    Glyph.CHART_LINE_UP -> R.drawable.ph_chart_line_up
    Glyph.CHAT_CIRCLE -> R.drawable.ph_chat_circle
    Glyph.DEVICE_MOBILE -> Ph.Phone
    Glyph.EYE -> R.drawable.ph_eye
    Glyph.FILM_STRIP -> R.drawable.ph_film_strip
    Glyph.GLOBE -> R.drawable.ph_globe
    Glyph.HAND_PALM -> R.drawable.ph_hand_palm
    Glyph.KEY -> Ph.Key
    Glyph.LOCK -> Ph.Lock
    Glyph.LOCK_OPEN -> Ph.LockOpen
    Glyph.NEWSPAPER -> R.drawable.ph_newspaper
    Glyph.PASSWORD -> R.drawable.ph_password
    Glyph.PAUSE_CIRCLE -> R.drawable.ph_pause_circle
    Glyph.PERSON_ARMS_SPREAD -> R.drawable.ph_person_arms_spread
    Glyph.PLUGS_CONNECTED -> R.drawable.ph_plugs_connected
    Glyph.PROHIBIT -> R.drawable.ph_prohibit
    Glyph.SHIELD_CHECK -> R.drawable.ph_shield_check
    Glyph.TRASH -> R.drawable.ph_trash
    Glyph.TREE_STRUCTURE -> R.drawable.ph_tree_structure
    Glyph.USER_CIRCLE -> R.drawable.ph_user_circle
    Glyph.WIFI_HIGH -> R.drawable.ph_wifi_high
}

/**
 * The "?" next to a concept's name: 24 dp icon, 48 dp touch target, opens the explainer sheet.
 * Rows put it beside their title ([com.alvarotc.brake.ui.components.SettingRow] does that for you).
 */
@Composable
fun InfoButton(concept: Concept, modifier: Modifier = Modifier, height: Dp = 48.dp) {
    val explain = LocalExplainer.current
    val title = stringResource(Explainers.of(concept).title)
    val about = stringResource(R.string.help_about, title)
    Box(
        modifier
            .size(width = 48.dp, height = height)
            .brakeClickable({ explain(concept) }, shape = CircleShape, pressScale = 0.9f)
            .semantics { contentDescription = about },
        contentAlignment = Alignment.Center,
    ) {
        PhIcon(Ph.Question, Brake.colors.muted, 24.dp)
    }
}

/**
 * The diagram of a concept: a row of 52 dp Phosphor tiles, each group with its caption underneath. Groups share the
 * row width, so a caption wraps (two lines, then an ellipsis) inside its own column instead of running into the
 * next one, and the whole block grows with the font size. Decoration only: the labels are spoken as one description.
 */
@Composable
fun DiagramView(diagram: Diagram, modifier: Modifier = Modifier, radius: Dp = 20.dp) {
    val c = Brake.colors
    val spoken = diagram.labels.map { stringResource(it) }.joinToString(". ")
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(radius)).background(c.surfaceHigh)
            .padding(horizontal = Space.m, vertical = Space.l)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            diagram.items.forEach { item ->
                when (item) {
                    is Group -> DiagramGroup(item, Modifier.weight(item.tileCount.coerceAtLeast(1).toFloat()))
                    is Arrow -> Connector { PhIcon(R.drawable.ph_arrow_right, c.muted, 20.dp) }
                    is Plus -> Connector { PhIcon(R.drawable.ph_plus, c.muted, 20.dp) }
                    is Word -> Connector { Text(stringResource(item.text), color = c.muted, style = BrakeType.label, maxLines = 1) }
                    is Tile -> DiagramTile(item)
                }
            }
        }
        diagram.footer?.let {
            Text(
                stringResource(it), Modifier.fillMaxWidth().padding(top = Space.m), color = c.muted, style = BrakeType.label,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Space between groups, level with the tile centres. */
@Composable
private fun Connector(content: @Composable () -> Unit) {
    Box(Modifier.defaultMinSize(minWidth = DiagramCanvas.CONNECTOR.dp).height(DiagramCanvas.TILE.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun DiagramGroup(group: Group, modifier: Modifier = Modifier) {
    val c = Brake.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Top) {
            group.parts.forEach { part ->
                when (part) {
                    is Tile -> DiagramTile(part)
                    is Arrow -> Connector { PhIcon(R.drawable.ph_arrow_right, c.muted, 20.dp) }
                    else -> Unit
                }
            }
        }
        group.label?.let {
            Text(
                stringResource(it), Modifier.fillMaxWidth().padding(top = Space.s), color = c.text, style = BrakeType.label,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        group.sub?.let {
            Text(
                stringResource(it), Modifier.fillMaxWidth().padding(top = Space.xs), color = c.muted, style = BrakeType.label,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DiagramTile(tile: Tile) {
    val c = Brake.colors
    val shape = RoundedCornerShape(16.dp)
    val side = DiagramCanvas.TILE.dp
    val fill = if (tile.style == TileStyle.SOFT) c.accentSoft else c.surface
    val ink = if (tile.style == TileStyle.SOFT) c.onAccentSoft else c.text
    val edge = when (tile.style) {
        TileStyle.KEY -> Modifier.border(2.5.dp, Marigold, shape)
        TileStyle.PLAIN -> Modifier.border(1.5.dp, c.line, shape)
        TileStyle.SOFT -> Modifier
    }
    Box(Modifier.size(side)) {
        Box(Modifier.size(side).background(fill, shape).then(edge), contentAlignment = Alignment.Center) {
            PhIcon(tile.glyph.res(), ink, 30.dp)
        }
        // Badge centre sits 48 dp right and 4 dp below the tile's top-left corner.
        when (tile.badge) {
            Badge.NONE -> Unit
            Badge.NO, Badge.YES -> Box(Modifier.align(Alignment.TopStart).offset(37.dp, (-7).dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(18.dp).background(c.surface, CircleShape))
                PhIcon(
                    if (tile.badge == Badge.NO) R.drawable.ph_x_circle_fill else R.drawable.ph_check_circle_fill,
                    if (tile.badge == Badge.NO) c.danger else c.accentText, 22.dp,
                )
            }
            Badge.KEY -> Box(
                Modifier.align(Alignment.TopStart).offset(37.dp, (-7).dp).size(22.dp).background(Marigold, CircleShape).border(2.dp, c.surfaceHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) { PhIcon(Ph.Key, OnMarigold, 16.dp) }
        }
    }
}

/** Content of the explainer bottom sheet: diagram, title, plain words, "Got it" and "Open Help". */
@Composable
fun ColumnScope.ExplainerSheetContent(concept: Concept, onGotIt: () -> Unit, onOpenHelp: () -> Unit) {
    val e = Explainers.of(concept)
    val c = Brake.colors
    DiagramView(e.diagram, Modifier.padding(top = Space.xs, bottom = Space.l))
    Text(stringResource(e.title), color = c.text, style = BrakeType.title)
    Text(stringResource(e.body), Modifier.padding(top = Space.xs, bottom = Space.screen), color = c.muted, style = BrakeType.body)
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        BrakeButton(stringResource(R.string.help_got_it), onGotIt, block = true)
        BrakeButton(stringResource(R.string.help_open), onOpenHelp, kind = ButtonKind.Quiet, block = true, modifier = Modifier.fillMaxWidth())
    }
}
