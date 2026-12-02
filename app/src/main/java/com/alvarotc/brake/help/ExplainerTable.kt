package com.alvarotc.brake.help

import com.alvarotc.brake.R

/**
 * Every explanation the app gives, as one table: title, plain-language body, the one-line helper that sits under a
 * risky switch, and the diagram (320 by 128 dp, coordinates from design B2). Texts are string resources (help_*), so each language
 * has its own copy.
 */
object Explainers {
    fun of(concept: Concept): Explainer = table.getValue(concept)

    /** The Help screen's topics, grouped by what the person is trying to do. Privacy is reached from About. */
    val helpGroups: List<HelpGroup> = listOf(
        HelpGroup(R.string.help_group_locking, listOf(Concept.LOCK_TYPES, Concept.STRICT, Concept.PAUSE)),
        HelpGroup(R.string.help_group_blocking, listOf(Concept.ALWAYS, Concept.SECTIONS, Concept.WEBSITES, Concept.PROFILES)),
        HelpGroup(R.string.help_group_key_and_codes, listOf(Concept.CODES, Concept.REPLACE)),
        HelpGroup(R.string.help_group_permissions, listOf(Concept.CONNECTION, Concept.A11Y, Concept.DND, Concept.HARDEN)),
    )

    private val table: Map<Concept, Explainer> = mapOf(
    Concept.LOCK_TYPES to Explainer(
        title = R.string.help_lock_types_title,
        body = R.string.help_lock_types_body,
        helper = null,
        diagram = Diagram(
            Tile(16, 14, Glyph.KEY, TileStyle.KEY),
            Arrow(72, 30),
            Tile(96, 14, Glyph.LOCK, TileStyle.PLAIN),
            Label(82, 88, R.string.help_lock_types_l1),
            Label(82, 106, R.string.help_lock_types_l2, secondary = true),
            Tile(172, 14, Glyph.DEVICE_MOBILE, TileStyle.SOFT),
            Arrow(228, 30),
            Tile(252, 14, Glyph.LOCK_OPEN, TileStyle.PLAIN, Badge.KEY),
            Label(238, 88, R.string.help_lock_types_l3),
            Label(238, 106, R.string.help_lock_types_l4, secondary = true),
        ),
    ),
    Concept.STRICT to Explainer(
        title = R.string.help_strict_title,
        body = R.string.help_strict_body,
        helper = R.string.help_strict_helper,
        diagram = Diagram(
            Tile(42, 14, Glyph.PASSWORD, TileStyle.PLAIN, Badge.NO),
            Label(68, 88, R.string.help_strict_l1),
            Tile(134, 14, Glyph.PAUSE_CIRCLE, TileStyle.PLAIN, Badge.NO),
            Label(160, 88, R.string.help_strict_l2),
            Tile(226, 14, Glyph.KEY, TileStyle.KEY, Badge.YES),
            Label(252, 88, R.string.help_strict_l3),
            Label(160, 110, R.string.help_strict_l4, secondary = true),
        ),
    ),
    Concept.PAUSE to Explainer(
        title = R.string.help_pause_title,
        body = R.string.help_pause_body,
        helper = R.string.help_pause_helper,
        diagram = Diagram(
            Tile(76, 14, Glyph.PAUSE_CIRCLE, TileStyle.SOFT),
            Label(102, 88, R.string.help_pause_l1),
            Arrow(150, 30),
            Tile(192, 14, Glyph.LOCK, TileStyle.PLAIN),
            Label(218, 88, R.string.help_pause_l2),
            Label(160, 110, R.string.help_pause_l3, secondary = true),
        ),
    ),
    Concept.ALWAYS to Explainer(
        title = R.string.help_always_title,
        body = R.string.help_always_body,
        helper = R.string.help_always_helper,
        diagram = Diagram(
            Tile(90, 20, Glyph.LOCK, TileStyle.PLAIN),
            Label(116, 94, R.string.help_always_l1),
            Label(116, 112, R.string.help_always_l2, secondary = true),
            Label(160, 51, R.string.help_always_l3, secondary = true),
            Tile(178, 20, Glyph.PROHIBIT, TileStyle.SOFT),
            Label(204, 94, R.string.help_always_l4),
            Label(204, 112, R.string.help_always_l5, secondary = true),
        ),
    ),
    Concept.SECTIONS to Explainer(
        title = R.string.help_sections_title,
        body = R.string.help_sections_body,
        helper = R.string.help_sections_helper,
        diagram = Diagram(
            Tile(42, 14, Glyph.FILM_STRIP, TileStyle.PLAIN, Badge.NO),
            Label(68, 88, R.string.help_sections_l1),
            Tile(134, 14, Glyph.NEWSPAPER, TileStyle.PLAIN, Badge.YES),
            Label(160, 88, R.string.help_sections_l2),
            Tile(226, 14, Glyph.CHAT_CIRCLE, TileStyle.PLAIN, Badge.YES),
            Label(252, 88, R.string.help_sections_l3),
            Label(160, 110, R.string.help_sections_l4, secondary = true),
        ),
    ),
    Concept.WEBSITES to Explainer(
        title = R.string.help_websites_title,
        body = R.string.help_websites_body,
        helper = R.string.help_websites_helper,
        diagram = Diagram(
            Tile(78, 14, Glyph.GLOBE, TileStyle.PLAIN, Badge.NO),
            Label(104, 88, R.string.help_websites_l1),
            Plus(150, 30),
            Tile(190, 14, Glyph.TREE_STRUCTURE, TileStyle.PLAIN, Badge.NO),
            Label(216, 88, R.string.help_websites_l2),
            Label(160, 110, R.string.help_websites_l3, secondary = true),
        ),
    ),
    Concept.PROFILES to Explainer(
        title = R.string.help_profiles_title,
        body = R.string.help_profiles_body,
        helper = R.string.help_profiles_helper,
        diagram = Diagram(
            Tile(16, 14, Glyph.USER_CIRCLE, TileStyle.PLAIN),
            Arrow(72, 30),
            Tile(96, 14, Glyph.KEY, TileStyle.KEY),
            Label(82, 88, R.string.help_profiles_l1),
            Label(82, 106, R.string.help_profiles_l2, secondary = true),
            Tile(172, 14, Glyph.BRIEFCASE, TileStyle.SOFT),
            Arrow(228, 30),
            Tile(252, 14, Glyph.CALENDAR_CHECK, TileStyle.SOFT),
            Label(238, 88, R.string.help_profiles_l3),
            Label(238, 106, R.string.help_profiles_l4, secondary = true),
        ),
    ),
    Concept.CODES to Explainer(
        title = R.string.help_codes_title,
        body = R.string.help_codes_body,
        helper = R.string.help_codes_helper,
        diagram = Diagram(
            Tile(46, 20, Glyph.KEY, TileStyle.KEY, Badge.NO),
            Label(72, 94, R.string.help_codes_l1),
            Arrow(106, 36),
            Tile(134, 20, Glyph.PASSWORD, TileStyle.SOFT),
            Label(160, 94, R.string.help_codes_l2),
            Arrow(194, 36),
            Tile(222, 20, Glyph.LOCK_OPEN, TileStyle.PLAIN),
            Label(248, 94, R.string.help_codes_l3),
        ),
    ),
    Concept.REPLACE to Explainer(
        title = R.string.help_replace_title,
        body = R.string.help_replace_body,
        helper = R.string.help_replace_helper,
        diagram = Diagram(
            Tile(90, 20, Glyph.KEY, TileStyle.KEY, Badge.NO),
            Label(116, 94, R.string.help_replace_l1),
            Arrow(150, 36),
            Tile(178, 20, Glyph.KEY, TileStyle.KEY, Badge.YES),
            Label(204, 94, R.string.help_replace_l2),
        ),
    ),
    Concept.CONNECTION to Explainer(
        title = R.string.help_connection_title,
        body = R.string.help_connection_body,
        helper = R.string.help_connection_helper,
        diagram = Diagram(
            Tile(46, 14, Glyph.DEVICE_MOBILE, TileStyle.PLAIN),
            Label(72, 88, R.string.help_connection_l1),
            Arrow(106, 30),
            Tile(134, 14, Glyph.WIFI_HIGH, TileStyle.SOFT),
            Label(160, 88, R.string.help_connection_l2),
            Arrow(194, 30),
            Tile(222, 14, Glyph.PLUGS_CONNECTED, TileStyle.SOFT),
            Label(248, 88, R.string.help_connection_l3),
            Label(160, 110, R.string.help_connection_l4, secondary = true),
        ),
    ),
    Concept.A11Y to Explainer(
        title = R.string.help_a11y_title,
        body = R.string.help_a11y_body,
        helper = R.string.help_a11y_helper,
        diagram = Diagram(
            Tile(68, 14, Glyph.PERSON_ARMS_SPREAD, TileStyle.SOFT),
            Label(94, 88, R.string.help_a11y_l1),
            Arrow(150, 30),
            Tile(200, 14, Glyph.EYE, TileStyle.PLAIN),
            Label(226, 88, R.string.help_a11y_l2),
            Label(160, 110, R.string.help_a11y_l3, secondary = true),
        ),
    ),
    Concept.DND to Explainer(
        title = R.string.help_dnd_title,
        body = R.string.help_dnd_body,
        helper = R.string.help_dnd_helper,
        diagram = Diagram(
            Tile(16, 14, Glyph.LOCK, TileStyle.PLAIN),
            Arrow(72, 30),
            Tile(96, 14, Glyph.BELL_SLASH, TileStyle.SOFT),
            Label(82, 88, R.string.help_dnd_l1),
            Label(82, 106, R.string.help_dnd_l2, secondary = true),
            Tile(172, 14, Glyph.LOCK_OPEN, TileStyle.PLAIN),
            Arrow(228, 30),
            Tile(252, 14, Glyph.BELL, TileStyle.PLAIN),
            Label(238, 88, R.string.help_dnd_l3),
            Label(238, 106, R.string.help_dnd_l4, secondary = true),
        ),
    ),
    Concept.HARDEN to Explainer(
        title = R.string.help_harden_title,
        body = R.string.help_harden_body,
        helper = R.string.help_harden_helper,
        diagram = Diagram(
            Tile(42, 14, Glyph.SHIELD_CHECK, TileStyle.SOFT),
            Label(68, 88, R.string.help_harden_l1),
            Tile(134, 14, Glyph.TRASH, TileStyle.PLAIN, Badge.NO),
            Label(160, 88, R.string.help_harden_l2),
            Tile(226, 14, Glyph.HAND_PALM, TileStyle.PLAIN, Badge.NO),
            Label(252, 88, R.string.help_harden_l3),
            Label(160, 110, R.string.help_harden_l4, secondary = true),
        ),
    ),
    Concept.PRIVACY to Explainer(
        title = R.string.help_privacy_title,
        body = R.string.help_privacy_body,
        helper = null,
        diagram = Diagram(
            Tile(42, 14, Glyph.USER_CIRCLE, TileStyle.PLAIN, Badge.NO),
            Label(68, 88, R.string.help_privacy_l1),
            Tile(134, 14, Glyph.CHART_LINE_UP, TileStyle.PLAIN, Badge.NO),
            Label(160, 88, R.string.help_privacy_l2),
            Tile(226, 14, Glyph.DEVICE_MOBILE, TileStyle.SOFT, Badge.YES),
            Label(252, 88, R.string.help_privacy_l3),
            Label(160, 110, R.string.help_privacy_l4, secondary = true),
        ),
    ),
    )
}
