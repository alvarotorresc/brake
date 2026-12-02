package com.alvarotc.sleepnfc.core

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionsTest {
    // --- table ---

    @Test fun everySectionHasOneSpecWithMarkers() {
        assertEquals(Section.entries.toSet(), SectionTable.specs.map { it.section }.toSet())
        assertEquals(Section.entries.size, SectionTable.specs.size)
        SectionTable.specs.forEach { spec ->
            assertTrue(spec.markerIds.isNotEmpty())
            assertTrue(spec.markerIds.all { it.startsWith("${spec.packageName}:id/") })
        }
    }

    @Test fun youtubeNeverUsesTheTimeBarThatNormalVideosShow() {
        assertTrue(SectionTable.spec(Section.YOUTUBE_SHORTS).markerIds.none { it.endsWith("reel_time_bar") })
    }

    @Test fun lookupByPackageOnlyReturnsEnabledSections() {
        val all = Section.entries.toSet()
        assertEquals(listOf(Section.INSTAGRAM_REELS), SectionTable.forPackage("com.instagram.android", all).map { it.section })
        assertEquals(listOf(Section.YOUTUBE_SHORTS), SectionTable.forPackage("com.google.android.youtube", all).map { it.section })
        assertTrue(SectionTable.forPackage("com.instagram.android", setOf(Section.YOUTUBE_SHORTS)).isEmpty())
        assertTrue(SectionTable.forPackage("com.other", all).isEmpty())
        assertTrue(SectionTable.forPackage(null, all).isEmpty())
    }

    @Test fun packagesAreThoseOfTheEnabledSections() {
        assertEquals(emptySet<String>(), SectionTable.packages(emptySet()))
        assertEquals(setOf("com.google.android.youtube"), SectionTable.packages(setOf(Section.YOUTUBE_SHORTS)))
        assertEquals("Instagram Reels", SectionTable.label(Section.INSTAGRAM_REELS))
    }

    // --- cooldown ---

    @Test fun cooldownLetsOneThroughPerKeyAndInterval() {
        var now = 10_000L
        val cd = Cooldown(1_500) { now }
        assertTrue(cd.tryAcquire("a"))
        assertFalse(cd.tryAcquire("a"))
        assertTrue(cd.tryAcquire("b"))
        now += 1_499
        assertFalse(cd.tryAcquire("a"))
        now += 1
        assertTrue(cd.tryAcquire("a"))
        assertFalse(cd.tryAcquire("a"))
    }

    // --- domain list ---

    @Test fun addingADomainNormalisesIt() {
        assertEquals(setOf("a.com", "example.com"), DomainList.add(setOf("a.com"), " https://www.Example.com/path "))
        assertEquals(setOf("a.com"), DomainList.add(setOf("a.com"), "a.com"))
    }

    @Test fun addingAnInvalidDomainChangesNothing() {
        assertNull(DomainList.add(setOf("a.com"), ""))
        assertNull(DomainList.add(setOf("a.com"), "nodot"))
    }

    @Test fun withAddsOrRemoves() {
        assertEquals(setOf(1, 2), setOf(1).with(2, true))
        assertEquals(setOf(1), setOf(1, 2).with(2, false))
        assertEquals(setOf(1), setOf(1).with(2, false))
    }

    // --- accessibility list ---

    @Test fun serviceIsFoundInTheEnabledList() {
        assertTrue(AccessibilityList.contains("a/.A:b/.B", "b/.B"))
        assertTrue(AccessibilityList.contains("a/.A:B/.b", "b/.B"))
        assertFalse(AccessibilityList.contains("a/.A", "b/.B"))
        assertFalse(AccessibilityList.contains(null, "b/.B"))
        assertFalse(AccessibilityList.contains("", "b/.B"))
    }

    // --- controller ---

    private val store = InMemoryStore()
    private val c = LockController(store, FakeEnforcer())
    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }
    private fun denied(o: Outcome<*>) = (o as Outcome.Denied).reason

    @Test fun controllerSavesProfileAndAlwaysLists() {
        assertTrue(run { c.setProfileSections(DEFAULT_PROFILE_ID, setOf(Section.YOUTUBE_SHORTS)) } is Outcome.Success)
        assertTrue(run { c.setProfileDomains(DEFAULT_PROFILE_ID, setOf("a.com")) } is Outcome.Success)
        assertTrue(run { c.setAlwaysSections(setOf(Section.INSTAGRAM_REELS)) } is Outcome.Success)
        assertTrue(run { c.setAlwaysDomains(setOf("b.com")) } is Outcome.Success)
        val s = store.snapshot
        assertEquals(setOf(Section.YOUTUBE_SHORTS), s.defaultProfile.sections)
        assertEquals(setOf("a.com"), s.defaultProfile.domains)
        assertEquals(setOf(Section.INSTAGRAM_REELS), s.alwaysSections)
        assertEquals(setOf("b.com"), s.alwaysDomains)
    }

    @Test fun controllerRefusesTheListsWhileLockedAndForUnknownProfiles() {
        assertEquals(Reason.UNKNOWN_PROFILE, denied(run { c.setProfileSections("nope", emptySet()) }))
        store.snapshot = store.snapshot.copy(state = LockState.LOCKED_APP)
        assertEquals(Reason.LOCKED, denied(run { c.setProfileSections(DEFAULT_PROFILE_ID, emptySet()) }))
        assertEquals(Reason.LOCKED, denied(run { c.setProfileDomains(DEFAULT_PROFILE_ID, emptySet()) }))
        assertEquals(Reason.LOCKED, denied(run { c.setAlwaysSections(emptySet()) }))
        assertEquals(Reason.LOCKED, denied(run { c.setAlwaysDomains(emptySet()) }))
    }
}
