package com.alvarotc.sleepnfc.ui.theme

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

/** Theme-dependent roles. Flood, volt and cobalt are fixed tokens in Color.kt, identical in both themes. */
@Immutable
data class SleepColors(
    val dark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    /** Logo mark and waiting pulses: volt on ink, cobalt on chalk (volt is never text or ink-on-light). */
    val mark: Color,
    val danger: Color,
    val onDanger: Color,
    val toggleOff: Color,
    val scrim: Color,
    /** Rows, nav and sheets get a hairline in light so Paper separates from Chalk. */
    val hairline: Boolean,
    /** Selected chip, switch and check fill, and the text on it. */
    val accent: Color,
    val onAccent: Color,
    /** Activity bars: the card part. */
    val tide: Color,
    /** Activity bars: the app part. Volt on ink, ink on chalk (volt vanishes on light), ink on the flood (volt is the card part there). */
    val tideAlt: Color,
)

val DarkSleepColors = SleepColors(
    dark = true, background = Ink, surface = InkRaised, surfaceHigh = InkHigh, line = InkLine,
    text = Chalk, muted = MutedDark, mark = Volt, danger = DangerOnDark, onDanger = Ink,
    toggleOff = ToggleOffDark, scrim = Color(0xBD02040F), hairline = false,
    accent = Cobalt, onAccent = White, tide = Cobalt, tideAlt = Volt,
)

val LightSleepColors = SleepColors(
    dark = false, background = Chalk, surface = Paper, surfaceHigh = TileLight, line = LineLight,
    text = Ink, muted = MutedLight, mark = Cobalt, danger = DangerOnLight, onDanger = White,
    toggleOff = ToggleOffLight, scrim = Color(0x800A0F2E), hairline = true,
    accent = Cobalt, onAccent = White, tide = Cobalt, tideAlt = Ink,
)

/**
 * Roles while the phone is locked and the flood fills the screen. Same in both themes.
 * Surfaces are translucent black over the flood, so text keeps its contrast on cobalt and deep cobalt.
 * Danger turns volt because coral fails on cobalt.
 */
val FloodSleepColors = SleepColors(
    dark = true, background = Cobalt, surface = Color(0x38000000), surfaceHigh = Color(0x52000000),
    line = Color(0x47FFFFFF), text = White, muted = OnFlood, mark = Volt, danger = Volt, onDanger = Ink,
    toggleOff = Color(0x66000000), scrim = Color(0xBD02040F), hairline = false,
    accent = White, onAccent = Cobalt, tide = Volt, tideAlt = Ink,
)

/** Blends two role sets, so text and surfaces move with the flood instead of flipping. */
fun lerpColors(a: SleepColors, b: SleepColors, f: Float): SleepColors = when {
    f <= 0f -> a
    f >= 1f -> b
    else -> SleepColors(
        dark = if (f > 0.5f) b.dark else a.dark,
        background = lerp(a.background, b.background, f), surface = lerp(a.surface, b.surface, f),
        surfaceHigh = lerp(a.surfaceHigh, b.surfaceHigh, f), line = lerp(a.line, b.line, f),
        text = lerp(a.text, b.text, f), muted = lerp(a.muted, b.muted, f), mark = lerp(a.mark, b.mark, f),
        danger = lerp(a.danger, b.danger, f), onDanger = lerp(a.onDanger, b.onDanger, f),
        toggleOff = lerp(a.toggleOff, b.toggleOff, f), scrim = lerp(a.scrim, b.scrim, f),
        hairline = if (f > 0.5f) b.hairline else a.hairline,
        accent = lerp(a.accent, b.accent, f), onAccent = lerp(a.onAccent, b.onAccent, f), tide = lerp(a.tide, b.tide, f),
        tideAlt = lerp(a.tideAlt, b.tideAlt, f),
    )
}

val LocalSleepColors = staticCompositionLocalOf { DarkSleepColors }
val LocalReduceMotion = staticCompositionLocalOf { false }

object Sleep {
    val colors: SleepColors
        @Composable get() = LocalSleepColors.current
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
fun SleepTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = resolveDark(mode, isSystemInDarkTheme())
    val colors = if (dark) DarkSleepColors else LightSleepColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = Cobalt, onPrimary = White, tertiary = Volt, background = Ink, onBackground = Chalk,
            surface = Ink, onSurface = Chalk, surfaceContainer = InkRaised, error = DangerOnDark,
        )
    } else {
        lightColorScheme(
            primary = Cobalt, onPrimary = White, tertiary = Cobalt, background = Chalk, onBackground = Ink,
            surface = Chalk, onSurface = Ink, surfaceContainer = Paper, error = DangerOnLight,
        )
    }
    CompositionLocalProvider(LocalSleepColors provides colors, LocalReduceMotion provides rememberReduceMotion()) {
        MaterialTheme(colorScheme = scheme, typography = SleepMaterialTypography, content = content)
    }
}
