package com.alvarotc.brake.help

import com.alvarotc.brake.R

/**
 * Every explanation the app gives, as one table: title, plain-language body, the one-line helper that sits under a
 * risky switch, and the diagram (a row of tile groups with captions). Texts are string resources (help_*), so each language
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
            listOf(
                Group(listOf(Tile(Glyph.KEY, TileStyle.KEY), Arrow, Tile(Glyph.LOCK, TileStyle.PLAIN)), R.string.help_lock_types_l1, R.string.help_lock_types_l2),
                Group(listOf(Tile(Glyph.DEVICE_MOBILE, TileStyle.SOFT), Arrow, Tile(Glyph.LOCK_OPEN, TileStyle.PLAIN, Badge.KEY)), R.string.help_lock_types_l3, R.string.help_lock_types_l4),
            ),
        ),
    ),
    Concept.STRICT to Explainer(
        title = R.string.help_strict_title,
        body = R.string.help_strict_body,
        helper = R.string.help_strict_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.PASSWORD, TileStyle.PLAIN, Badge.NO)), R.string.help_strict_l1),
                Group(listOf(Tile(Glyph.PAUSE_CIRCLE, TileStyle.PLAIN, Badge.NO)), R.string.help_strict_l2),
                Group(listOf(Tile(Glyph.KEY, TileStyle.KEY, Badge.YES)), R.string.help_strict_l3),
            ),
            footer = R.string.help_strict_l4,
        ),
    ),
    Concept.PAUSE to Explainer(
        title = R.string.help_pause_title,
        body = R.string.help_pause_body,
        helper = R.string.help_pause_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.PAUSE_CIRCLE, TileStyle.SOFT)), R.string.help_pause_l1),
                Arrow,
                Group(listOf(Tile(Glyph.LOCK, TileStyle.PLAIN)), R.string.help_pause_l2),
            ),
            footer = R.string.help_pause_l3,
        ),
    ),
    Concept.ALWAYS to Explainer(
        title = R.string.help_always_title,
        body = R.string.help_always_body,
        helper = R.string.help_always_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.LOCK, TileStyle.PLAIN)), R.string.help_always_l1, R.string.help_always_l2),
                Word(R.string.help_always_l3),
                Group(listOf(Tile(Glyph.PROHIBIT, TileStyle.SOFT)), R.string.help_always_l4, R.string.help_always_l5),
            ),
        ),
    ),
    Concept.SECTIONS to Explainer(
        title = R.string.help_sections_title,
        body = R.string.help_sections_body,
        helper = R.string.help_sections_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.FILM_STRIP, TileStyle.PLAIN, Badge.NO)), R.string.help_sections_l1),
                Group(listOf(Tile(Glyph.NEWSPAPER, TileStyle.PLAIN, Badge.YES)), R.string.help_sections_l2),
                Group(listOf(Tile(Glyph.CHAT_CIRCLE, TileStyle.PLAIN, Badge.YES)), R.string.help_sections_l3),
            ),
            footer = R.string.help_sections_l4,
        ),
    ),
    Concept.WEBSITES to Explainer(
        title = R.string.help_websites_title,
        body = R.string.help_websites_body,
        helper = R.string.help_websites_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.GLOBE, TileStyle.PLAIN, Badge.NO)), R.string.help_websites_l1),
                Plus,
                Group(listOf(Tile(Glyph.TREE_STRUCTURE, TileStyle.PLAIN, Badge.NO)), R.string.help_websites_l2),
            ),
            footer = R.string.help_websites_l3,
        ),
    ),
    Concept.PROFILES to Explainer(
        title = R.string.help_profiles_title,
        body = R.string.help_profiles_body,
        helper = R.string.help_profiles_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.USER_CIRCLE, TileStyle.PLAIN), Arrow, Tile(Glyph.KEY, TileStyle.KEY)), R.string.help_profiles_l1, R.string.help_profiles_l2),
                Group(listOf(Tile(Glyph.BRIEFCASE, TileStyle.SOFT), Arrow, Tile(Glyph.CALENDAR_CHECK, TileStyle.SOFT)), R.string.help_profiles_l3, R.string.help_profiles_l4),
            ),
        ),
    ),
    Concept.CODES to Explainer(
        title = R.string.help_codes_title,
        body = R.string.help_codes_body,
        helper = R.string.help_codes_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.KEY, TileStyle.KEY, Badge.NO)), R.string.help_codes_l1),
                Arrow,
                Group(listOf(Tile(Glyph.PASSWORD, TileStyle.SOFT)), R.string.help_codes_l2),
                Arrow,
                Group(listOf(Tile(Glyph.LOCK_OPEN, TileStyle.PLAIN)), R.string.help_codes_l3),
            ),
        ),
    ),
    Concept.REPLACE to Explainer(
        title = R.string.help_replace_title,
        body = R.string.help_replace_body,
        helper = R.string.help_replace_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.KEY, TileStyle.KEY, Badge.NO)), R.string.help_replace_l1),
                Arrow,
                Group(listOf(Tile(Glyph.KEY, TileStyle.KEY, Badge.YES)), R.string.help_replace_l2),
            ),
        ),
    ),
    Concept.CONNECTION to Explainer(
        title = R.string.help_connection_title,
        body = R.string.help_connection_body,
        helper = R.string.help_connection_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.DEVICE_MOBILE, TileStyle.PLAIN)), R.string.help_connection_l1),
                Arrow,
                Group(listOf(Tile(Glyph.WIFI_HIGH, TileStyle.SOFT)), R.string.help_connection_l2),
                Arrow,
                Group(listOf(Tile(Glyph.PLUGS_CONNECTED, TileStyle.SOFT)), R.string.help_connection_l3),
            ),
            footer = R.string.help_connection_l4,
        ),
    ),
    Concept.A11Y to Explainer(
        title = R.string.help_a11y_title,
        body = R.string.help_a11y_body,
        helper = R.string.help_a11y_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.PERSON_ARMS_SPREAD, TileStyle.SOFT)), R.string.help_a11y_l1),
                Arrow,
                Group(listOf(Tile(Glyph.EYE, TileStyle.PLAIN)), R.string.help_a11y_l2),
            ),
            footer = R.string.help_a11y_l3,
        ),
    ),
    Concept.DND to Explainer(
        title = R.string.help_dnd_title,
        body = R.string.help_dnd_body,
        helper = R.string.help_dnd_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.LOCK, TileStyle.PLAIN), Arrow, Tile(Glyph.BELL_SLASH, TileStyle.SOFT)), R.string.help_dnd_l1, R.string.help_dnd_l2),
                Group(listOf(Tile(Glyph.LOCK_OPEN, TileStyle.PLAIN), Arrow, Tile(Glyph.BELL, TileStyle.PLAIN)), R.string.help_dnd_l3, R.string.help_dnd_l4),
            ),
        ),
    ),
    Concept.HARDEN to Explainer(
        title = R.string.help_harden_title,
        body = R.string.help_harden_body,
        helper = R.string.help_harden_helper,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.SHIELD_CHECK, TileStyle.SOFT)), R.string.help_harden_l1),
                Group(listOf(Tile(Glyph.TRASH, TileStyle.PLAIN, Badge.NO)), R.string.help_harden_l2),
                Group(listOf(Tile(Glyph.HAND_PALM, TileStyle.PLAIN, Badge.NO)), R.string.help_harden_l3),
            ),
            footer = R.string.help_harden_l4,
        ),
    ),
    Concept.PRIVACY to Explainer(
        title = R.string.help_privacy_title,
        body = R.string.help_privacy_body,
        helper = null,
        diagram = Diagram(
            listOf(
                Group(listOf(Tile(Glyph.USER_CIRCLE, TileStyle.PLAIN, Badge.NO)), R.string.help_privacy_l1),
                Group(listOf(Tile(Glyph.CHART_LINE_UP, TileStyle.PLAIN, Badge.NO)), R.string.help_privacy_l2),
                Group(listOf(Tile(Glyph.DEVICE_MOBILE, TileStyle.SOFT, Badge.YES)), R.string.help_privacy_l3),
            ),
            footer = R.string.help_privacy_l4,
        ),
    ),
    )
}
