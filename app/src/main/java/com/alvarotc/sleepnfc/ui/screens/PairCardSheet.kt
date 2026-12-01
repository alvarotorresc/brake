package com.alvarotc.sleepnfc.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.Pending
import com.alvarotc.sleepnfc.ui.components.ButtonKind
import com.alvarotc.sleepnfc.ui.components.Glyph
import com.alvarotc.sleepnfc.ui.components.GlyphIcon
import com.alvarotc.sleepnfc.ui.components.SleepButton
import com.alvarotc.sleepnfc.ui.components.SleepMotion
import com.alvarotc.sleepnfc.ui.components.cardLanding
import com.alvarotc.sleepnfc.ui.components.drawGlyph
import com.alvarotc.sleepnfc.ui.components.ping
import com.alvarotc.sleepnfc.ui.theme.Cobalt
import com.alvarotc.sleepnfc.ui.theme.DeepCobalt
import com.alvarotc.sleepnfc.ui.theme.Ink
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType
import com.alvarotc.sleepnfc.ui.theme.Volt

/** Sheet body for every flow that waits for a card tap. */
@Composable
fun ColumnScope.PairCardSheetContent(pending: Pending, onCancel: () -> Unit) {
    val c = Sleep.colors
    val (title, sub) = when (pending) {
        Pending.PAIR -> "Pair your card" to "Hold it flat against the back of the phone, near the top. Whatever is on it gets overwritten."
        Pending.REGENERATE -> "New emergency codes" to "Tap your current card. The 3 codes you have now stop working."
        Pending.REMOVE_OWNER -> "Remove device owner" to "Tap your current card. You can uninstall SleepNFC afterwards."
        Pending.AUTHORIZE_REPAIR -> "Replace your card" to "Tap your current card to allow a new one. Then tap the new card."
        Pending.NONE -> "" to ""
    }
    Text(title, color = c.text, style = SleepType.title)
    Text(sub, Modifier.padding(top = 4.dp), color = c.muted, style = SleepType.body)
    CardStage(Modifier.padding(top = 18.dp, bottom = 14.dp))
    Listening(Modifier.padding(bottom = 18.dp))
    SleepButton("Cancel", onCancel, kind = ButtonKind.Secondary, block = true)
}

/** A card flies in, settles on the NFC zone, three volt rings ping out. 3 s loop. Reduced motion: held still. */
@Composable
private fun CardStage(modifier: Modifier = Modifier) {
    val reduce = Sleep.reduceMotion
    val clock = if (reduce) null else rememberInfiniteTransition(label = "stage").animateFloat(
        0f, SleepMotion.CARD_LOOP.toFloat(),
        infiniteRepeatable(tween(SleepMotion.CARD_LOOP, easing = LinearEasing), RepeatMode.Restart),
        label = "stageClock",
    )
    val loop = SleepMotion.CARD_LOOP
    Box(
        modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(28.dp)).background(Cobalt)
            .semantics { contentDescription = "Animation: a card taps the NFC zone on the back of the phone" },
    ) {
        Canvas(Modifier.matchParentSize()) {
            val cx = size.width / 2f
            val phoneW = 116.dp.toPx()
            val phoneTop = 30.dp.toPx()
            drawRoundRect(DeepCobalt, Offset(cx - phoneW / 2, phoneTop), Size(phoneW, 230.dp.toPx()), CornerRadius(30.dp.toPx()))
            drawRoundRect(
                Color.White.copy(alpha = 0.35f), Offset(cx - phoneW / 2 + 1.5.dp.toPx(), phoneTop + 1.5.dp.toPx()),
                Size(phoneW - 3.dp.toPx(), 230.dp.toPx()), CornerRadius(28.5.dp.toPx()), style = Stroke(3.dp.toPx()),
            )
            drawRoundRect(
                Color.White.copy(alpha = 0.2f), Offset(cx - phoneW / 2 + 14.dp.toPx(), phoneTop + 14.dp.toPx()),
                Size(42.dp.toPx(), 42.dp.toPx()), CornerRadius(14.dp.toPx()),
            )
            // NFC zone
            val zone = 56.dp.toPx()
            val zoneTop = phoneTop + 88.dp.toPx()
            translate(cx - zone / 2, zoneTop) {
                drawGlyph(Glyph.Nfc, Volt, 2f, side = zone)
            }
            // The HTML pings from the top edge of the zone, not its middle.
            val center = Offset(cx, zoneTop)
            if (clock == null) {
                drawCircle(Volt.copy(alpha = 0.8f), 45.dp.toPx() * 1.6f, center, style = Stroke(3.dp.toPx()))
            } else {
                for (i in 0..2) {
                    val ms = clock.value
                    val local = (((ms - 250f * i) % loop + loop) % loop) / loop
                    val p = ping(local)
                    if (p.alpha > 0.001f) drawCircle(Volt.copy(alpha = p.alpha), 45.dp.toPx() * p.scale, center, style = Stroke(3.dp.toPx()))
                }
            }
        }
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = 92.dp).size(width = 104.dp, height = 66.dp)
                .graphicsLayer {
                    val l = if (clock == null) 1f else cardLanding(clock.value / loop)
                    translationX = (1f - l) * 120.dp.toPx()
                    translationY = (1f - l) * 80.dp.toPx()
                    rotationZ = (1f - l) * 14f
                }
                .background(Volt, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(Glyph.CardSolid, Ink, 34.dp) }
    }
}

@Composable
private fun Listening(modifier: Modifier = Modifier) {
    val c = Sleep.colors
    val reduce = Sleep.reduceMotion
    val blink = if (reduce) null else rememberInfiniteTransition(label = "listen").animateFloat(
        1f, 0.25f,
        infiniteRepeatable(tween(800, easing = SleepMotion.EaseInOut), RepeatMode.Reverse),
        label = "blink",
    )
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).graphicsLayer { alpha = blink?.value ?: 1f }.background(c.mark, CircleShape))
        Text("Listening for a card", color = c.text, style = SleepType.row.copy(fontSize = androidx.compose.ui.unit.TextUnit(15f, androidx.compose.ui.unit.TextUnitType.Sp)))
    }
}
