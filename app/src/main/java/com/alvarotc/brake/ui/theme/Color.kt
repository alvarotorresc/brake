package com.alvarotc.brake.ui.theme

import androidx.compose.ui.graphics.Color

// Palette B: warm paper and graphite, cobalt for the app, marigold only for the physical key.
// res/values*/colors.xml and quick_colors.xml repeat a few of these; keep them in sync.

// Fixed tokens: identical in both themes, used by the flood and by the key.
val FloodApp = Color(0xFF2438D2)
val FloodCard = Color(0xFF141E8C)
val FloodSoft = Color(0xFFE8EBFF)
val Marigold = Color(0xFFF4B73B)
val OnMarigold = Color(0xFF1F1C27)
val White = Color(0xFFFFFFFF)

// Light theme
val PaperLight = Color(0xFFF2EEE8)
val CardLight = Color(0xFFFBF9F5)
val CardHighLight = Color(0xFFE9E3DA)
val HairlineLight = Color(0xFFDDD6CA)
val OutlineLight = Color(0xFF8A8378)
val TextLight = Color(0xFF1F1C27)
val TextSoftLight = Color(0xFF5D5764)
val AccentLight = Color(0xFF2A3FE0)
val AccentLipLight = Color(0xFF1B2AA6)
val AccentSoftLight = Color(0xFFDDE1FF)
val DangerLight = Color(0xFFB3261B)
val PlaceholderLight = Color(0xFF6E6872)

// Dark theme
val PaperDark = Color(0xFF161419)
val CardDark = Color(0xFF201D24)
val CardHighDark = Color(0xFF2B2830)
val HairlineDark = Color(0xFF35313B)
val OutlineDark = Color(0xFF7D7681)
val TextDark = Color(0xFFF3EEE7)
val TextSoftDark = Color(0xFFB4ADB3)
val AccentDark = Color(0xFF4A5EF2)
val AccentLipDark = Color(0xFF3040C4)
val AccentSoftDark = Color(0xFF262A57)
val OnAccentSoftDark = Color(0xFFBDC6FF)
val AccentTextDark = Color(0xFF98A6FF)
val DangerDark = Color(0xFFFF8D80)
val PlaceholderDark = Color(0xFF9A939C)

// Flood overlays: translucent so text keeps its contrast on both flood tones.
val FloodSurface = Color(0x33000000)
val FloodSurfaceHigh = Color(0x52000000)
val FloodHairline = Color(0x47FFFFFF)
val FloodOutline = Color(0xB8FFFFFF)
val FloodAccentLip = Color(0x57000000)
val FloodAccentSoft = Color(0x29FFFFFF)
val FloodPlaceholder = Color(0xB3FFFFFF)
val ScrimLight = Color(0x751F1C27)
val ScrimDark = Color(0x99000000)

// Legacy names, kept so branches written against the previous palette still compile. Every use shows as a
// deprecation warning: move it to the new name (and check it really means the key before using Marigold), then delete these.
@Deprecated("The flood tone", ReplaceWith("FloodApp"))
val Cobalt = FloodApp

@Deprecated("The deep flood tone", ReplaceWith("FloodCard"))
val DeepCobalt = FloodCard

@Deprecated("Marigold, and only for the physical key", ReplaceWith("Marigold"))
val Volt = Marigold

@Deprecated("Soft text on the flood", ReplaceWith("FloodSoft"))
val OnFlood = FloodSoft

@Deprecated("Text on marigold", ReplaceWith("OnMarigold"))
val Ink = OnMarigold
