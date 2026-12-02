package com.alvarotc.brake.ui.theme

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

/** Theme-dependent roles. Flood, marigold and flood tones are fixed tokens in Color.kt, identical in both themes. */
@Immutable
data class BrakeColors(
    val dark: Boolean,
    /** Paper. */
    val background: Color,
    /** Card: rows, panels, sheets, nav. */
    val surface: Color,
    val surfaceHigh: Color,
    /** Decorative hairline and dividers. Never the only cue for a control: use [outline] for that. */
    val line: Color,
    /** Borders of controls (chip, switch off track, empty check, field). 3:1 against paper and card. */
    val outline: Color,
    val text: Color,
    val muted: Color,
    /** Logo mark, waiting pulses and focus ring. Never marigold: that is the key's colour. */
    val mark: Color,
    val danger: Color,
    val onDanger: Color,
    val scrim: Color,
    /** Panels, nav and sheets get a hairline in light so card separates from paper. */
    val hairline: Boolean,
    /** Primary button, selected chip, switch on and check fill, and the text on it. */
    val accent: Color,
    val onAccent: Color,
    /** The 4 dp lip under the primary button. */
    val accentLip: Color,
    /** Quiet accent fill: the "working" pill and the focus halo. */
    val accentSoft: Color,
    val onAccentSoft: Color,
    /** Accent used as text or focus ring: lighter than [accent] in dark so it holds 4.5:1. */
    val accentText: Color,
    val placeholder: Color,
    /** Activity bars: the key part. */
    val tide: Color,
    /** Activity bars: the app part. */
    val tideAlt: Color,
)

val DarkBrakeColors = BrakeColors(
    dark = true, background = PaperDark, surface = CardDark, surfaceHigh = CardHighDark, line = HairlineDark,
    outline = OutlineDark, text = TextDark, muted = TextSoftDark, mark = AccentTextDark, danger = DangerDark,
    onDanger = PaperDark, scrim = ScrimDark, hairline = false,
    accent = AccentDark, onAccent = White, accentLip = AccentLipDark, accentSoft = AccentSoftDark,
    onAccentSoft = OnAccentSoftDark, accentText = AccentTextDark, placeholder = PlaceholderDark,
    tide = AccentDark, tideAlt = AccentTextDark,
)

val LightBrakeColors = BrakeColors(
    dark = false, background = PaperLight, surface = CardLight, surfaceHigh = CardHighLight, line = HairlineLight,
    outline = OutlineLight, text = TextLight, muted = TextSoftLight, mark = AccentLight, danger = DangerLight,
    onDanger = PaperLight, scrim = ScrimLight, hairline = true,
    accent = AccentLight, onAccent = White, accentLip = AccentLipLight, accentSoft = AccentSoftLight,
    onAccentSoft = AccentLight, accentText = AccentLight, placeholder = PlaceholderLight,
    tide = AccentLight, tideAlt = TextLight,
)

/**
 * Roles while the phone is locked and the flood fills the screen. Same in both themes.
 * Surfaces are translucent black over the flood, so text keeps its contrast on both flood tones.
 * Danger turns marigold because coral fails on the flood.
 */
val FloodBrakeColors = BrakeColors(
    dark = true, background = FloodApp, surface = FloodSurface, surfaceHigh = FloodSurfaceHigh,
    line = FloodHairline, outline = FloodOutline, text = White, muted = FloodSoft, mark = White,
    danger = Marigold, onDanger = OnMarigold, scrim = ScrimDark, hairline = false,
    accent = White, onAccent = FloodApp, accentLip = FloodAccentLip, accentSoft = FloodAccentSoft,
    onAccentSoft = White, accentText = White, placeholder = FloodPlaceholder,
    tide = Marigold, tideAlt = White,
)

/** Blends two role sets, so text and surfaces move with the flood instead of flipping. */
fun lerpColors(a: BrakeColors, b: BrakeColors, f: Float): BrakeColors = when {
    f <= 0f -> a
    f >= 1f -> b
    else -> BrakeColors(
        dark = if (f > 0.5f) b.dark else a.dark,
        background = lerp(a.background, b.background, f), surface = lerp(a.surface, b.surface, f),
        surfaceHigh = lerp(a.surfaceHigh, b.surfaceHigh, f), line = lerp(a.line, b.line, f),
        outline = lerp(a.outline, b.outline, f),
        text = lerp(a.text, b.text, f), muted = lerp(a.muted, b.muted, f), mark = lerp(a.mark, b.mark, f),
        danger = lerp(a.danger, b.danger, f), onDanger = lerp(a.onDanger, b.onDanger, f),
        scrim = lerp(a.scrim, b.scrim, f),
        hairline = if (f > 0.5f) b.hairline else a.hairline,
        accent = lerp(a.accent, b.accent, f), onAccent = lerp(a.onAccent, b.onAccent, f),
        accentLip = lerp(a.accentLip, b.accentLip, f), accentSoft = lerp(a.accentSoft, b.accentSoft, f),
        onAccentSoft = lerp(a.onAccentSoft, b.onAccentSoft, f), accentText = lerp(a.accentText, b.accentText, f),
        placeholder = lerp(a.placeholder, b.placeholder, f),
        tide = lerp(a.tide, b.tide, f), tideAlt = lerp(a.tideAlt, b.tideAlt, f),
    )
}

val LocalBrakeColors = staticCompositionLocalOf { DarkBrakeColors }
val LocalReduceMotion = staticCompositionLocalOf { false }

object Brake {
    val colors: BrakeColors
        @Composable get() = LocalBrakeColors.current
    val reduceMotion: Boolean
        @Composable get() = LocalReduceMotion.current
}

/** "Remove animations" in system settings sets the animator duration scale to 0. */
fun animationsOff(durationScale: Float): Boolean = durationScale == 0f

@Composable
private fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun read() = animationsOff(Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f))
    var off by remember { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                off = read()
            }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return off
}

@Composable
fun BrakeTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = resolveDark(mode, isSystemInDarkTheme())
    val colors = if (dark) DarkBrakeColors else LightBrakeColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = AccentDark, onPrimary = White, tertiary = Marigold, background = PaperDark, onBackground = TextDark,
            surface = PaperDark, onSurface = TextDark, surfaceContainer = CardDark, surfaceContainerHigh = CardHighDark,
            error = DangerDark, outline = OutlineDark, outlineVariant = HairlineDark,
        )
    } else {
        lightColorScheme(
            primary = AccentLight, onPrimary = White, tertiary = Marigold, background = PaperLight, onBackground = TextLight,
            surface = PaperLight, onSurface = TextLight, surfaceContainer = CardLight, surfaceContainerHigh = CardHighLight,
            error = DangerLight, outline = OutlineLight, outlineVariant = HairlineLight,
        )
    }
    CompositionLocalProvider(LocalBrakeColors provides colors, LocalReduceMotion provides rememberReduceMotion()) {
        MaterialTheme(colorScheme = scheme, typography = BrakeMaterialTypography, content = content)
    }
}
