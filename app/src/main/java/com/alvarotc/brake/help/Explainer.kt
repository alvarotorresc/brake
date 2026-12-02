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

/** Diagram canvas, in dp. Every coordinate below is in this space. */
object DiagramCanvas {
    const val WIDTH = 320
    const val HEIGHT = 128
    const val TILE = 52
}

sealed interface DiagramElement

/** A 52 dp tile with its top-left corner at ([x], [y]). */
data class Tile(val x: Int, val y: Int, val glyph: Glyph, val style: TileStyle, val badge: Badge = Badge.NONE) : DiagramElement

/** A 20 dp arrow with its top-left corner at ([x], [y]). */
data class Arrow(val x: Int, val y: Int) : DiagramElement

/** A 20 dp plus sign with its top-left corner at ([x], [y]). */
data class Plus(val x: Int, val y: Int) : DiagramElement

/** Text centred on [x], with its baseline at [y]. */
data class Label(val x: Int, val y: Int, @StringRes val text: Int, val secondary: Boolean = false) : DiagramElement

data class Diagram(val elements: List<DiagramElement>) {
    constructor(vararg elements: DiagramElement) : this(elements.toList())

    /** What a screen reader says is the labels, in order; the drawing itself is decoration. */
    val labels: List<Int> get() = elements.filterIsInstance<Label>().map { it.text }
}

data class Explainer(@StringRes val title: Int, @StringRes val body: Int, @StringRes val helper: Int?, val diagram: Diagram)

data class HelpGroup(@StringRes val title: Int, val concepts: List<Concept>)
