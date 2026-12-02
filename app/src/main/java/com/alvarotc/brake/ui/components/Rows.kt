package com.alvarotc.brake.ui.components

import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.alvarotc.brake.help.Concept
import com.alvarotc.brake.help.InfoButton
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeColors
import com.alvarotc.brake.ui.theme.BrakeType
import com.alvarotc.brake.ui.theme.Radius
import com.alvarotc.brake.ui.theme.Space
import com.alvarotc.brake.ui.theme.Touch
import com.alvarotc.brake.ui.theme.White
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val RowShape = Radius.Panel
val TileShape = Radius.Tile
private val CheckShape = RoundedCornerShape(8.dp)

fun hairline(c: BrakeColors): BorderStroke? = if (c.hairline) BorderStroke(1.dp, c.line) else null

/** Raised group of rows: the shared panel surface without padding. */
@Composable
fun BrakeGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().brakePanelSurface(), content = content)
}

/** Group heading. With [info] it carries the "?" of that concept; the row is then 40 dp tall (48 wide target). */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier, info: Concept? = null) {
    if (info == null) {
        Text(text, modifier.padding(start = Space.xs, bottom = Space.s), color = Brake.colors.muted, style = BrakeType.label)
    } else {
        Row(modifier.padding(start = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = Brake.colors.muted, style = BrakeType.label)
            InfoButton(info, height = 40.dp)
        }
    }
}

/** What a switch inside a [SettingRow] tells its row, so the whole row is the tap target. */
private class ToggleSpec(val checked: Boolean, val enabled: Boolean, val onChange: (Boolean) -> Unit)


private val LocalRowToggle = staticCompositionLocalOf<MutableState<ToggleSpec?>?> { null }

/**
 * One list row, 56 dp minimum. Pass [onClick] to make it a button. A [BrakeSwitch] in [trailing] makes
 * the whole row toggle. Pressed rows take the raised surface for 100 ms.
 * [info] adds the "?" of a concept beside the title. The row's touch layer then sits behind the content, so the
 * "?" is its own control and not a button inside a button.
 */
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
    info: Concept? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val c = Brake.colors
    val toggle = remember { mutableStateOf<ToggleSpec?>(null) }
    val spec = toggle.value
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val tint by animateColorAsState(
        if (pressed) c.surfaceHigh else Color.Transparent, tween(100, easing = BrakeMotion.EaseOut), label = "rowTint",
    )
    val action: Modifier = when {
        spec != null -> Modifier.toggleable(
            value = spec.checked, interactionSource = source, indication = null,
            enabled = spec.enabled, role = Role.Switch, onValueChange = spec.onChange,
        )
        onClick != null -> Modifier.clickable(
            interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick,
        )
        else -> Modifier
    }
    val frame = Modifier
        .fillMaxWidth()
        .background(tint)
        .then(if (focused) Modifier.border(3.dp, c.mark, RowShape) else Modifier)
    val look = Modifier
        .defaultMinSize(minHeight = Touch.row)
        .alpha(if (enabled) 1f else 0.5f)
    val rowContent: @Composable RowScope.() -> Unit = {
        if (info != null) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title, Modifier.weight(1f, fill = false).clearAndSetSemantics {}, color = titleColor ?: c.text, style = BrakeType.row,
                )
                InfoButton(info)
            }
        } else {
            Text(title, Modifier.weight(1f), color = titleColor ?: c.text, style = BrakeType.row)
        }
        if (value != null) Text(value, color = c.text, style = BrakeType.value)
        CompositionLocalProvider(LocalRowToggle provides toggle) { trailing?.invoke(this) }
        if (chevron) PhIcon(Ph.CaretRight, c.muted, 20.dp)
    }
    Column(modifier.fillMaxWidth()) {
        if (divider) BrakeDivider()
        if (info == null) {
            Row(
                frame.then(action).then(look).padding(horizontal = Space.l, vertical = Space.s),
                horizontalArrangement = Arrangement.spacedBy(Space.m),
                verticalAlignment = Alignment.CenterVertically,
                content = rowContent,
            )
        } else {
            Box(frame.then(look)) {
                Box(Modifier.matchParentSize().then(action).semantics { contentDescription = title })
                // 4 dp padding so the 48 dp "?" keeps the row at 56 dp.
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.xs),
                    horizontalArrangement = Arrangement.spacedBy(Space.m),
                    verticalAlignment = Alignment.CenterVertically,
                    content = rowContent,
                )
            }
        }
    }
}

/**
 * Switch: 52 by 32 dp, the thumb springs across, the off track is the outline colour (3:1).
 * Inside a [SettingRow] it only draws; the row owns the touch and the semantics. On its own it is a 48 dp target.
 */
@Composable
fun BrakeSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean, label: String) {
    val c = Brake.colors
    val slot = LocalRowToggle.current
    val latest by rememberUpdatedState(onCheckedChange)
    if (slot != null) {
        // One spec per (checked, enabled) pair: the row only recomposes when something it shows actually changed.
        val spec = remember(checked, enabled) { ToggleSpec(checked, enabled) { latest(it) } }
        SideEffect { if (slot.value !== spec) slot.value = spec }
        DisposableEffect(slot) { onDispose { slot.value = null } }
    }
    val reduce = Brake.reduceMotion
    val track by animateColorAsState(if (checked) c.accent else c.outline, tween(200, easing = BrakeMotion.EaseOut), label = "tg")
    val x by animateDpAsState(
        if (checked) 24.dp else 4.dp,
        if (reduce) tween(100) else spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow), label = "tgx",
    )
    val visual = Modifier
        .size(width = Touch.switchWidth, height = Touch.switchHeight)
        .alpha(if (enabled) 1f else 0.5f)
        .background(track, CircleShape)
    val thumb = Modifier.offset(x = x, y = 4.dp).size(24.dp).background(if (checked) White else c.surface, CircleShape)
    if (slot != null) {
        Box(visual.clearAndSetSemantics {}) { Box(thumb) }
    } else {
        Box(
            Modifier.heightIn(min = Touch.minTouch).toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
            contentAlignment = Alignment.Center,
        ) { Box(visual.semantics { contentDescription = label }) { Box(thumb) } }
    }
}

@Composable
fun BrakeCheck(checked: Boolean, modifier: Modifier = Modifier) {
    val c = Brake.colors
    val bg by animateColorAsState(if (checked) c.accent else Color.Transparent, tween(BrakeMotion.CHIP, easing = BrakeMotion.EaseOut), label = "ck")
    val edge by animateColorAsState(if (checked) c.accent else c.outline, tween(BrakeMotion.CHIP, easing = BrakeMotion.EaseOut), label = "ckEdge")
    val pop by animateFloatAsState(
        if (checked) 1f else 0.7f,
        if (Brake.reduceMotion) tween(100) else spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), label = "ckPop",
    )
    Box(
        modifier.size(28.dp).background(bg, CheckShape).border(2.dp, edge, CheckShape),
        contentAlignment = Alignment.Center,
    ) {
        PhIcon(Ph.Check, c.onAccent, 18.dp, Modifier.graphicsLayer { scaleX = pop; scaleY = pop; alpha = if (checked) 1f else 0f })
    }
}

/** Whole-row checkbox for list rows outside [SettingRow]: pressed tint, focus ring, announced as checked. */
@Composable
fun Modifier.brakeToggleRow(checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit): Modifier {
    val c = Brake.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val tint by animateColorAsState(
        if (pressed) c.surfaceHigh else Color.Transparent, tween(100, easing = BrakeMotion.EaseOut), label = "rowTint",
    )
    return this
        .background(tint)
        .then(if (focused) Modifier.border(3.dp, c.mark, RowShape) else Modifier)
        .toggleable(
            value = checked, interactionSource = source, indication = null, enabled = enabled,
            role = Role.Checkbox, onValueChange = onChange,
        )
}

/** Error block: surface with a danger outline, icon, bold title. */
@Composable
fun ErrorBlock(title: String, modifier: Modifier = Modifier, body: @Composable ColumnScope.() -> Unit) {
    val c = Brake.colors
    Row(
        modifier.fillMaxWidth().clip(RowShape).background(c.surface)
            .border(2.dp, c.danger, RowShape).padding(horizontal = Space.l, vertical = Space.m),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        PhIcon(Ph.Warning, c.danger, 20.dp, Modifier.padding(top = 2.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = c.danger, style = BrakeType.button)
            body()
        }
    }
}

/**
 * Input for emergency codes, commands and web addresses: a paper well with an outline in both themes,
 * a 2 dp accent ring with a soft halo on focus, a 2 dp danger ring plus message on [error].
 */
@Composable
fun CodeField(
    value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, mono: Boolean = true,
    numeric: Boolean = false, url: Boolean = false, error: String? = null,
) {
    val c = Brake.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val style = (if (mono) BrakeType.input else BrakeType.row).copy(color = c.text)
    val ring = when {
        error != null -> c.danger
        focused -> c.accentText
        else -> c.outline
    }
    Column(modifier.fillMaxWidth()) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            interactionSource = source,
            textStyle = style,
            cursorBrush = SolidColor(c.accentText),
            keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number)
            else if (url) KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Uri)
            else KeyboardOptions(capitalization = if (mono) KeyboardCapitalization.Characters else KeyboardCapitalization.Words, autoCorrectEnabled = !mono),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().defaultMinSize(minHeight = Touch.button)
                        .drawBehind {
                            if (focused && error == null) {
                                val halo = 4.dp.toPx()
                                drawRoundRect(
                                    c.accentSoft, Offset(-halo / 2, -halo / 2), Size(size.width + halo, size.height + halo),
                                    CornerRadius(Radius.tile.toPx() + halo / 2), Stroke(halo),
                                )
                            }
                        }
                        .clip(TileShape).background(c.background)
                        .border(if (focused || error != null) 2.dp else 1.5.dp, ring, TileShape)
                        .padding(horizontal = Space.l),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) Text(placeholder, color = c.placeholder, style = style)
                    inner()
                }
            },
        )
        if (error != null) {
            Row(Modifier.padding(start = Space.xs, top = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                PhIcon(Ph.Warning, c.danger, 16.dp, Modifier.padding(top = 2.dp))
                Text(error, color = c.danger, style = BrakeType.bodySmall)
            }
        }
    }
}

private val iconCache = LruCache<String, ImageBitmap>(120)

/** Real app icon from PackageManager, clipped to the 12 dp tile. */
@Composable
fun AppTile(packageName: String, modifier: Modifier = Modifier, size: Dp = 36.dp, background: Color = Brake.colors.surfaceHigh) {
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
fun CountTile(text: String, modifier: Modifier = Modifier, background: Color = Brake.colors.surfaceHigh, color: Color = Brake.colors.text, size: Dp = 36.dp) {
    Box(modifier.size(size).clip(TileShape).background(background), contentAlignment = Alignment.Center) {
        Text(text, color = color, style = BrakeType.chipSmall)
    }
}
