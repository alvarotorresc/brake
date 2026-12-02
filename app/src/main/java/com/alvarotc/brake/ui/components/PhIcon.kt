package com.alvarotc.brake.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R

/** Phosphor Icons (MIT) as VectorDrawables in res/drawable, prefix `ph_`. Sizes: 20 dp in rows, 24 dp in bars and buttons. */
object Ph {
    val House = R.drawable.ph_house
    val HouseFill = R.drawable.ph_house_fill
    val ChartBar = R.drawable.ph_chart_bar
    val ChartBarFill = R.drawable.ph_chart_bar_fill
    val Sliders = R.drawable.ph_sliders_horizontal
    val SlidersFill = R.drawable.ph_sliders_horizontal_fill
    val CaretRight = R.drawable.ph_caret_right
    val CaretLeft = R.drawable.ph_caret_left
    val Lock = R.drawable.ph_lock
    val LockOpen = R.drawable.ph_lock_open
    val Check = R.drawable.ph_check_bold
    val Warning = R.drawable.ph_warning
    val Question = R.drawable.ph_question
    val ArrowSquareOut = R.drawable.ph_arrow_square_out
    val Copy = R.drawable.ph_copy
    val Phone = R.drawable.ph_device_mobile
    val Contactless = R.drawable.ph_contactless_payment

    /** The generic key: the design's own glyph, not a Phosphor icon. */
    val Key = R.drawable.ph_key
}

/** A tinted icon. Pass [contentDescription] only when the icon carries meaning on its own. */
@Composable
fun PhIcon(
    @DrawableRes res: Int,
    tint: Color,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Icon(painterResource(res), contentDescription, modifier.size(size), tint)
}

/** Draws [painter] into a Canvas, [side] px square at the origin. Translate first to place it. */
fun DrawScope.drawPh(painter: Painter, tint: Color, side: Float) {
    with(painter) { draw(Size(side, side), colorFilter = ColorFilter.tint(tint)) }
}

/** Same as [drawPh], with the top-left corner at ([x], [y]). */
fun DrawScope.drawPhAt(painter: Painter, tint: Color, x: Float, y: Float, side: Float) {
    translate(x, y) { drawPh(painter, tint, side) }
}
