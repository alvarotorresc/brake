package com.alvarotc.brake.help

import androidx.annotation.StringRes

/** The ideas a person cannot guess alone. One explainer sheet and one Help topic each (Privacy is reached from About). */
enum class Concept { LOCK_TYPES, STRICT, PAUSE, ALWAYS, SECTIONS, WEBSITES, PROFILES, CODES, REPLACE, CONNECTION, A11Y, DND, HARDEN, PRIVACY }

/** Icons a diagram can draw. The UI maps each to a Phosphor drawable, so this file stays free of Android. */
enum class Glyph {
    BELL, BELL_SLASH, BRIEFCASE, CALENDAR_CHECK, CHART_LINE_UP, CHAT_CIRCLE, DEVICE_MOBILE, EYE, FILM_STRIP, GLOBE,
    HAND_PALM, KEY, LOCK, LOCK_OPEN, NEWSPAPER, PASSWORD, PAUSE_CIRCLE, PERSON_ARMS_SPREAD, PLUGS_CONNECTED, PROHIBIT,
    SHIELD_CHECK, TRASH, TREE_STRUCTURE, USER_CIRCLE, WIFI_HIGH,
}

/** Tile look: plain card with a hairline, soft accent fill, or the marigold outline reserved for the physical key. */
enum class TileStyle { PLAIN, SOFT, KEY }

/** Corner mark on a tile: nothing, a red cross, a check, or the small marigold key. */
enum class Badge { NONE, NO, YES, KEY }

/** Diagram metrics, in dp. Tiles keep their size; everything else flows around them. */
object DiagramCanvas {
    const val TILE = 52
    const val CONNECTOR = 28
}

/** One piece of a diagram row, left to right. Nothing carries coordinates: the row lays itself out. */
sealed interface DiagramItem

/** A 52 dp tile. Only appears inside a [Group]. */
data class Tile(val glyph: Glyph, val style: TileStyle, val badge: Badge = Badge.NONE) : DiagramItem

/** A 20 dp arrow, either between two groups or between the tiles of one group. */
data object Arrow : DiagramItem

/** A 20 dp plus sign between two groups. */
data object Plus : DiagramItem

/** A short word between two groups, such as "or". */
data class Word(@StringRes val text: Int) : DiagramItem

/**
 * Tiles (and arrows between them) with their caption underneath. The caption is centred in the group's own column,
 * wraps to two lines and never spills into the neighbour.
 */
data class Group(
    val parts: List<DiagramItem>,
    @StringRes val label: Int?,
    @StringRes val sub: Int? = null,
) : DiagramItem {
    val tileCount: Int get() = parts.count { it is Tile }
}

/** A row of [items] plus an optional [footer] line under it. */
data class Diagram(val items: List<DiagramItem>, @StringRes val footer: Int? = null) {
    /** What a screen reader says is the labels, in order; the drawing itself is decoration. */
    val labels: List<Int>
        get() = buildList {
            items.forEach {
                when (it) {
                    is Group -> { it.label?.let(::add); it.sub?.let(::add) }
                    is Word -> add(it.text)
                    else -> Unit
                }
            }
            footer?.let(::add)
        }

    /** Primary captions, the ones that sit under a tile column (the narrowest text slots). */
    val groups: List<Group> get() = items.filterIsInstance<Group>()
}

data class Explainer(@StringRes val title: Int, @StringRes val body: Int, @StringRes val helper: Int?, val diagram: Diagram)

data class HelpGroup(@StringRes val title: Int, val concepts: List<Concept>)
