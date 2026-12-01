@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.alvarotc.sleepnfc.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.alvarotc.sleepnfc.R

private fun archivo(weight: Int, width: Float) = FontFamily(
    Font(
        R.font.archivo_variable,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
    ),
)

private fun figtree(weight: Int) = FontFamily(
    Font(
        R.font.figtree_variable,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
    ),
)

private fun mono(weight: Int) = FontFamily(
    Font(
        R.font.martian_mono_variable,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
    ),
)

/** Type scale from the design: Archivo wide for voice, Figtree for reading, Martian Mono for codes. */
object SleepType {
    val display = TextStyle(fontFamily = archivo(850, 118f), fontSize = 32.sp, lineHeight = 32.sp, letterSpacing = (-0.03).em)
    val section = TextStyle(fontFamily = archivo(850, 118f), fontSize = 30.sp, lineHeight = 32.sp, letterSpacing = (-0.025).em)
    val page = TextStyle(fontFamily = archivo(850, 118f), fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.03).em)
    val brand = TextStyle(fontFamily = archivo(850, 118f), fontSize = 18.sp, lineHeight = 22.sp, letterSpacing = (-0.02).em)
    val title = TextStyle(fontFamily = archivo(800, 112f), fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = (-0.01).em)
    val ringTitle = TextStyle(fontFamily = archivo(800, 112f), fontSize = 19.sp, lineHeight = 21.sp, letterSpacing = (-0.01).em)
    val button = TextStyle(fontFamily = archivo(800, 112f), fontSize = 17.sp, lineHeight = 20.sp)
    val buttonXl = TextStyle(fontFamily = archivo(800, 112f), fontSize = 20.sp, lineHeight = 24.sp)
    val buttonQuiet = TextStyle(fontFamily = archivo(800, 112f), fontSize = 15.sp, lineHeight = 18.sp)
    val value = TextStyle(fontFamily = archivo(800, 112f), fontSize = 14.sp, lineHeight = 18.sp)
    val body = TextStyle(fontFamily = figtree(400), fontSize = 16.sp, lineHeight = 22.sp)
    val bodySmall = TextStyle(fontFamily = figtree(500), fontSize = 14.sp, lineHeight = 19.sp)
    val row = TextStyle(fontFamily = figtree(600), fontSize = 16.sp, lineHeight = 22.sp)
    val chip = TextStyle(fontFamily = figtree(700), fontSize = 15.sp, lineHeight = 20.sp)
    val chipSmall = TextStyle(fontFamily = figtree(700), fontSize = 13.sp, lineHeight = 16.sp)
    val pill = TextStyle(fontFamily = figtree(800), fontSize = 14.sp, lineHeight = 18.sp)
    val label = TextStyle(fontFamily = figtree(600), fontSize = 13.sp, lineHeight = 17.sp)
    val nav = TextStyle(fontFamily = figtree(700), fontSize = 12.sp, lineHeight = 15.sp)
    val code = TextStyle(fontFamily = mono(500), fontSize = 14.sp, lineHeight = 20.sp)
    val codeLarge = TextStyle(fontFamily = mono(500), fontSize = 20.sp, lineHeight = 30.sp, letterSpacing = (-0.02).em)
    val timer = TextStyle(fontFamily = mono(500), fontSize = 22.sp, lineHeight = 24.sp, letterSpacing = (-0.05).em, fontFeatureSettings = "tnum")
    val input = TextStyle(fontFamily = mono(500), fontSize = 16.sp, lineHeight = 22.sp)
}

/** Material components we still use pick their text from here. */
val SleepMaterialTypography = Typography(
    bodyLarge = SleepType.body,
    bodyMedium = SleepType.body,
    bodySmall = SleepType.bodySmall,
    labelLarge = SleepType.button,
    titleLarge = SleepType.title,
    headlineMedium = SleepType.display,
)
