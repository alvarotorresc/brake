package com.alvarotc.brake.help

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
 * The diagram of a concept, drawn from Phosphor icons in 52 dp tiles. Design space is 320 by 128 dp; it shrinks
 * to fit narrower parents and is decoration only (the labels are spoken as one description).
 */
@Composable
fun DiagramView(diagram: Diagram, modifier: Modifier = Modifier, radius: Dp = 20.dp) {
    val c = Brake.colors
    val spoken = diagram.labels.map { stringResource(it) }.joinToString(". ")
    BoxWithConstraints(
        modifier.fillMaxWidth().height(DiagramCanvas.HEIGHT.dp).clip(RoundedCornerShape(radius)).background(c.surfaceHigh)
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        val scale = minOf(1f, maxWidth.value / DiagramCanvas.WIDTH)
        Box(
            Modifier.requiredSize(DiagramCanvas.WIDTH.dp, DiagramCanvas.HEIGHT.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                .clearAndSetSemantics {},
        ) {
            diagram.elements.forEach { el ->
                when (el) {
                    is Tile -> DiagramTile(el)
                    is Arrow -> PhIcon(R.drawable.ph_arrow_right, c.muted, 20.dp, Modifier.offset(el.x.dp, el.y.dp))
                    is Plus -> PhIcon(R.drawable.ph_plus, c.muted, 20.dp, Modifier.offset(el.x.dp, el.y.dp))
                    is Label -> Box(Modifier.offset((el.x - 130).dp, (el.y - 12).dp).requiredWidth(260.dp), contentAlignment = Alignment.TopCenter) {
                        Text(
                            stringResource(el.text), color = if (el.secondary) c.muted else c.text, style = BrakeType.label,
                            textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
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
    Box(Modifier.offset(tile.x.dp, tile.y.dp).size(side).background(fill, shape).then(edge), contentAlignment = Alignment.Center) {
        PhIcon(tile.glyph.res(), ink, 30.dp)
    }
    // Badge centre sits 48 dp right and 4 dp below the tile's top-left corner.
    val cx = tile.x + 48
    val cy = tile.y + 4
    when (tile.badge) {
        Badge.NONE -> Unit
        Badge.NO, Badge.YES -> {
            Box(Modifier.offset((cx - 9).dp, (cy - 9).dp).size(18.dp).background(c.surface, CircleShape))
            PhIcon(
                if (tile.badge == Badge.NO) R.drawable.ph_x_circle_fill else R.drawable.ph_check_circle_fill,
                if (tile.badge == Badge.NO) c.danger else c.accentText, 22.dp, Modifier.offset((cx - 11).dp, (cy - 11).dp),
            )
        }
        Badge.KEY -> Box(
            Modifier.offset((cx - 11).dp, (cy - 11).dp).size(22.dp).background(Marigold, CircleShape).border(2.dp, c.surfaceHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) { PhIcon(Ph.Key, OnMarigold, 16.dp) }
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
