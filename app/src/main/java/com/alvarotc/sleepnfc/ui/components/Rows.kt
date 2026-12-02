package com.alvarotc.sleepnfc.ui.components

import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.alvarotc.sleepnfc.ui.theme.Cobalt
import com.alvarotc.sleepnfc.ui.theme.Ink
import com.alvarotc.sleepnfc.ui.theme.Paper
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType
import com.alvarotc.sleepnfc.ui.theme.White
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val RowShape = RoundedCornerShape(20.dp)
val TileShape = RoundedCornerShape(14.dp)

fun hairline(c: com.alvarotc.sleepnfc.ui.theme.SleepColors): BorderStroke? = if (c.hairline) BorderStroke(1.dp, c.line) else null

/** Raised group of rows, 20 dp corners. Light adds a 1 dp line so Paper separates from Chalk. */
@Composable
fun SleepGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = Sleep.colors
    Column(
        modifier.fillMaxWidth().clip(RowShape).background(c.surface)
            .then(hairline(c)?.let { Modifier.border(it, RowShape) } ?: Modifier),
        content = content,
    )
}

@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(start = 4.dp, bottom = 6.dp), color = Sleep.colors.muted, style = SleepType.label)
}

/** One list row, 52 dp minimum. Pass [onClick] to make it a button. */
@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    divider: Boolean = false,
    value: String? = null,
    chevron: Boolean = false,
    titleColor: Color? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val c = Sleep.colors
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.sleepClickable(onClick, enabled, shape = RowShape, pressScale = 0.99f) else Modifier)
            .drawBehind { if (divider) drawLine(c.line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .defaultMinSize(minHeight = 52.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), color = titleColor ?: c.text, style = SleepType.row)
        if (value != null) Text(value, color = c.text, style = SleepType.value)
        trailing?.invoke(this)
        if (chevron) GlyphIcon(Glyph.Chevron, c.muted, 18.dp)
    }
}

@Composable
fun SleepSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean, label: String) {
    val c = Sleep.colors
    val track by animateColorAsState(if (checked) c.accent else c.toggleOff, tween(200, easing = SleepMotion.EaseOut), label = "tg")
    val x by animateDpAsState(if (checked) 28.dp else 4.dp, tween(200, easing = SleepMotion.EaseOut), label = "tgx")
    Box(
        Modifier
            .size(width = 56.dp, height = 32.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(CircleShape)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .background(track),
    ) {
        Box(Modifier.offset(x = x, y = 4.dp).size(24.dp).background(if (checked) c.onAccent else White, CircleShape))
    }
}

@Composable
fun SleepCheck(checked: Boolean, modifier: Modifier = Modifier) {
    val c = Sleep.colors
    val bg by animateColorAsState(if (checked) c.accent else Color.Transparent, tween(SleepMotion.CHIP, easing = SleepMotion.EaseOut), label = "ck")
    Box(
        modifier.size(26.dp).background(bg, RoundedCornerShape(8.dp))
            .then(if (checked) Modifier else Modifier.border(2.dp, c.muted, RoundedCornerShape(8.dp))),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) GlyphIcon(Glyph.Check, c.onAccent, 18.dp)
    }
}

/** Solid message bar. Not the flood colour, so contrast holds on every screen. */
@Composable
fun MessageBanner(
    message: String, onDismiss: () -> Unit, modifier: Modifier = Modifier,
    actionLabel: String? = null, onAction: (() -> Unit)? = null,
) {
    val c = Sleep.colors
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp)
            .clip(RowShape).background(if (c.dark) c.surfaceHigh else c.surface)
            .then(Modifier.border(if (c.dark) BorderStroke(0.dp, Color.Transparent) else BorderStroke(1.dp, c.line), RowShape))
            .padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, Modifier.weight(1f).padding(vertical = 8.dp), color = c.text, style = SleepType.bodySmall)
        if (actionLabel != null && onAction != null) SleepButton(actionLabel, onAction, kind = ButtonKind.Quiet, modifier = Modifier)
        SleepButton("OK", onDismiss, kind = ButtonKind.Quiet, modifier = Modifier)
    }
}

/** Error block: surface with a danger outline, icon, bold title. */
@Composable
fun ErrorBlock(title: String, modifier: Modifier = Modifier, body: @Composable ColumnScope.() -> Unit) {
    val c = Sleep.colors
    Row(
        modifier.fillMaxWidth().clip(RowShape).background(c.surface)
            .border(2.dp, c.danger, RowShape).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlyphIcon(Glyph.Alert, c.danger, 22.dp, Modifier.padding(top = 1.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = c.danger, style = SleepType.row.copy(fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold))
            body()
        }
    }
}


/** Paper input with mono text, used for emergency codes. Same in both themes. */
@Composable
fun CodeField(
    value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, mono: Boolean = true,
    numeric: Boolean = false, url: Boolean = false,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = (if (mono) SleepType.input else SleepType.row).copy(color = Ink),
        cursorBrush = SolidColor(Cobalt),
        keyboardOptions = if (numeric) KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
        else if (url) KeyboardOptions(
            capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
        )
        else KeyboardOptions(capitalization = if (mono) KeyboardCapitalization.Characters else KeyboardCapitalization.Words, autoCorrectEnabled = !mono),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).clip(TileShape).background(Paper).padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Text(placeholder, color = Color(0xFF6B7299), style = if (mono) SleepType.input else SleepType.row)
                inner()
            }
        },
    )
}

private val iconCache = LruCache<String, ImageBitmap>(120)

/** Real app icon from PackageManager, clipped to the 14 dp tile. */
@Composable
fun AppTile(packageName: String, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 36.dp, background: Color = Sleep.colors.surfaceHigh) {
    val ctx = LocalContext.current
    val bmp by produceState(iconCache.get(packageName), packageName) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching { ctx.packageManager.getApplicationIcon(packageName).toBitmap(96, 96).asImageBitmap() }.getOrNull()
            }?.also { iconCache.put(packageName, it) }
        }
    }
    Box(modifier.size(size).clip(TileShape).background(background), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it, contentDescription = null, modifier = Modifier.size(size)) }
    }
}

@Composable
fun CountTile(text: String, modifier: Modifier = Modifier, background: Color = Sleep.colors.surfaceHigh, color: Color = Sleep.colors.text, size: androidx.compose.ui.unit.Dp = 36.dp) {
    Box(modifier.size(size).clip(TileShape).background(background), contentAlignment = Alignment.Center) {
        Text(text, color = color, style = SleepType.chipSmall)
    }
}
