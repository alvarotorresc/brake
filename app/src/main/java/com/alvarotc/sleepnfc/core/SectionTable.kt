package com.alvarotc.sleepnfc.core

/**
 * How one [Section] is recognised on screen: any visible view with one of [markerIds] means it is open.
 * Apps rename their views now and then; keeping up means editing [SectionTable.specs].
 */
data class SectionSpec(val section: Section, val label: String, val packageName: String, val markerIds: List<String>)

object SectionTable {
    val specs: List<SectionSpec> = listOf(
        SectionSpec(
            Section.INSTAGRAM_REELS, "Instagram Reels", "com.instagram.android",
            listOf("com.instagram.android:id/clips_viewer_view_pager"),
        ),
        // Not reel_time_bar: normal videos have it too. Normal videos use watch_player.
        SectionSpec(
            Section.YOUTUBE_SHORTS, "YouTube Shorts", "com.google.android.youtube",
            listOf("com.google.android.youtube:id/reel_recycler", "com.google.android.youtube:id/reel_player_page_container"),
        ),
    )

    fun spec(section: Section): SectionSpec = specs.first { it.section == section }

    fun label(section: Section): String = spec(section).label

    /** Packages worth watching for the enabled [sections]. */
    fun packages(sections: Set<Section>): Set<String> = specs.filter { it.section in sections }.map { it.packageName }.toSet()

    /** The enabled sections' specs that live in [packageName]. */
    fun forPackage(packageName: String?, sections: Set<Section>): List<SectionSpec> =
        specs.filter { it.section in sections && it.packageName == packageName }
}
