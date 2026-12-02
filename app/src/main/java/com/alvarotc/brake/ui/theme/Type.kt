@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.alvarotc.brake.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.alvarotc.brake.R

/**
 * Fraunces for display and titles: weight 600, SOFT 100, optical size following the text size.
 * The font is OFL 1.1 (assets/licenses/fraunces.txt).
 */
private fun fraunces(sizeSp: Int) = FontFamily(
    Font(
        R.font.fraunces_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(600),
            FontVariation.Setting("SOFT", 100f),
            FontVariation.Setting("opsz", sizeSp.toFloat().coerceIn(9f, 144f)),
        ),
    ),
)

private fun figtree(weight: Int) = FontFamily(
    Font(
        R.font.figtree_variable,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
    ),
)

/** Martian Mono is only for codes and commands. */
private fun mono(weight: Int) = FontFamily(
    Font(
        R.font.martian_mono_variable,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
    ),
)

/**
 * Type scale from design B: eight sizes (13, 14, 16, 18, 20, 24, 28, 32 sp), nothing under 13.
 * Fraunces for voice, Figtree for the interface, Martian Mono for codes. Body line height is 1.5.
 */
object BrakeType {
    val display = TextStyle(fontFamily = fraunces(32), fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.015).em)
    val page = TextStyle(fontFamily = fraunces(28), fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.01).em)
    val title = TextStyle(fontFamily = fraunces(24), fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = (-0.01).em)
    val brand = TextStyle(fontFamily = fraunces(20), fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.01).em)
    val ringTitle = brand
    val subtitle = TextStyle(fontFamily = figtree(700), fontSize = 18.sp, lineHeight = 24.sp)
    val button = TextStyle(fontFamily = figtree(700), fontSize = 16.sp, lineHeight = 20.sp)
    val buttonXl = TextStyle(fontFamily = figtree(700), fontSize = 18.sp, lineHeight = 24.sp)
    val buttonQuiet = TextStyle(fontFamily = figtree(600), fontSize = 16.sp, lineHeight = 20.sp)
    val value = TextStyle(fontFamily = figtree(700), fontSize = 14.sp, lineHeight = 20.sp)
    val body = TextStyle(fontFamily = figtree(400), fontSize = 16.sp, lineHeight = 24.sp)
    val bodySmall = TextStyle(fontFamily = figtree(400), fontSize = 14.sp, lineHeight = 20.sp)
    val row = TextStyle(fontFamily = figtree(600), fontSize = 16.sp, lineHeight = 24.sp)
    val chip = TextStyle(fontFamily = figtree(600), fontSize = 16.sp, lineHeight = 20.sp)
    val chipSmall = TextStyle(fontFamily = figtree(600), fontSize = 14.sp, lineHeight = 20.sp)
    val pill = TextStyle(fontFamily = figtree(700), fontSize = 14.sp, lineHeight = 18.sp)
    val label = TextStyle(fontFamily = figtree(600), fontSize = 13.sp, lineHeight = 16.sp)
    val nav = TextStyle(fontFamily = figtree(600), fontSize = 13.sp, lineHeight = 16.sp)
    val code = TextStyle(fontFamily = mono(500), fontSize = 14.sp, lineHeight = 20.sp)
    val codeLarge = TextStyle(fontFamily = mono(500), fontSize = 20.sp, lineHeight = 28.sp, letterSpacing = (-0.02).em)
    val timer = TextStyle(fontFamily = mono(500), fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.02).em, fontFeatureSettings = "tnum")
    val input = TextStyle(fontFamily = mono(500), fontSize = 16.sp, lineHeight = 24.sp)

    /** Every style, so tests can check the scale. */
    val all: List<TextStyle> = listOf(
        display, page, title, brand, ringTitle, subtitle, button, buttonXl, buttonQuiet, value, body, bodySmall, row,
        chip, chipSmall, pill, label, nav, code, codeLarge, timer, input,
    )

    /** The scale, in sp. */
    val scale: List<Float> = listOf(13f, 14f, 16f, 18f, 20f, 24f, 28f, 32f)
}

/** Material components we still use pick their text from here. */
val BrakeMaterialTypography = Typography(
    bodyLarge = BrakeType.body,
    bodyMedium = BrakeType.body,
    bodySmall = BrakeType.bodySmall,
    labelLarge = BrakeType.button,
    titleLarge = BrakeType.title,
    headlineMedium = BrakeType.display,
)
