package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardTest {
    private val work = Profile(
        "work", "Work", sections = setOf(Section.YOUTUBE_SHORTS), domains = setOf("youtube.com"), pauseAllowed = true,
    )
    private val unlocked = Snapshot(profiles = listOf(Profile(DEFAULT_PROFILE_ID, "Default"), work))
    private val locked = unlocked.copy(state = LockState.LOCKED_APP, lockedProfileId = "work")

    private fun <T> denied(o: Outcome<T>) = (o as Outcome.Denied).reason
    private fun snap(o: Outcome<Snapshot>) = (o as Outcome.Success).value

    // --- profile rules ---

    @Test fun profileFieldsAreEditedWhenUnlocked() {
        var s = snap(ProfileRules.setPauseAllowed(unlocked, DEFAULT_PROFILE_ID, true))
        s = snap(ProfileRules.setSections(s, DEFAULT_PROFILE_ID, setOf(Section.INSTAGRAM_REELS)))
        s = snap(ProfileRules.setDomains(s, DEFAULT_PROFILE_ID, setOf("a.com")))
        val p = s.profile(DEFAULT_PROFILE_ID)!!
        assertTrue(p.pauseAllowed)
        assertEquals(setOf(Section.INSTAGRAM_REELS), p.sections)
        assertEquals(setOf("a.com"), p.domains)
        assertEquals(work, s.profile("work"))
    }

    @Test fun profileEditsAreRefusedWhileLockedOrForUnknownProfiles() {
        assertEquals(Reason.LOCKED, denied(ProfileRules.setPauseAllowed(locked, "work", false)))
        assertEquals(Reason.LOCKED, denied(ProfileRules.setSections(locked, "work", emptySet())))
        assertEquals(Reason.LOCKED, denied(ProfileRules.setDomains(locked, "work", emptySet())))
        assertEquals(Reason.UNKNOWN_PROFILE, denied(ProfileRules.setPauseAllowed(unlocked, "nope", true)))
        assertEquals(Reason.UNKNOWN_PROFILE, denied(ProfileRules.setSections(unlocked, "nope", emptySet())))
        assertEquals(Reason.UNKNOWN_PROFILE, denied(ProfileRules.setDomains(unlocked, "nope", emptySet())))
    }

    // --- always lists ---

    @Test fun alwaysListsAreEditedWhenUnlockedAndRefusedWhileLocked() {
        val s = snap(GuardRules.setAlwaysSections(unlocked, setOf(Section.INSTAGRAM_REELS)))
        assertEquals(setOf(Section.INSTAGRAM_REELS), s.alwaysSections)
        assertEquals(setOf("x.com"), snap(GuardRules.setAlwaysDomains(unlocked, setOf("x.com"))).alwaysDomains)
        assertEquals(Reason.LOCKED, denied(GuardRules.setAlwaysSections(locked, emptySet())))
        assertEquals(Reason.LOCKED, denied(GuardRules.setAlwaysDomains(locked, emptySet())))
    }

    // --- active ---

    @Test fun nothingIsActiveWhenUnlockedWithoutAlwaysLists() {
        assertTrue(GuardRules.active(unlocked.copy(defaultProfileId = "work"), 0).isEmpty)
    }

    @Test fun lockedProfileListsAreActiveWhileLocked() {
        assertEquals(ActiveGuard(setOf(Section.YOUTUBE_SHORTS), setOf("youtube.com")), GuardRules.active(locked, 0))
    }

    @Test fun alwaysListsAreUnionedWithTheProfile() {
        val s = locked.copy(alwaysSections = setOf(Section.INSTAGRAM_REELS), alwaysDomains = setOf("x.com"))
        assertEquals(
            ActiveGuard(setOf(Section.INSTAGRAM_REELS, Section.YOUTUBE_SHORTS), setOf("x.com", "youtube.com")),
            GuardRules.active(s, 0),
        )
    }

    @Test fun alwaysListsActWhileUnlocked() {
        val s = unlocked.copy(alwaysSections = setOf(Section.INSTAGRAM_REELS))
        assertEquals(ActiveGuard(setOf(Section.INSTAGRAM_REELS), emptySet()), GuardRules.active(s, 0))
    }

    @Test fun aPauseSilencesOnlyTheProfileListsUntilItEnds() {
        val s = locked.copy(pauseUntilMillis = 1_000L, alwaysDomains = setOf("x.com"))
        assertEquals(ActiveGuard(emptySet(), setOf("x.com")), GuardRules.active(s, 999))
        assertEquals(ActiveGuard(setOf(Section.YOUTUBE_SHORTS), setOf("x.com", "youtube.com")), GuardRules.active(s, 1_000))
    }

    @Test fun theProfileInForceIsTheLockedOneNotTheDefault() {
        val s = locked.copy(lockedProfileId = DEFAULT_PROFILE_ID, defaultProfileId = "work")
        assertTrue(GuardRules.active(s, 0).isEmpty)
    }

    @Test fun couldBeActiveLooksAtAlwaysListsAndEveryProfile() {
        assertTrue(GuardRules.couldBeActive(unlocked))
        assertEquals(false, GuardRules.couldBeActive(Snapshot()))
        assertTrue(GuardRules.couldBeActive(Snapshot(alwaysDomains = setOf("x.com"))))
        assertTrue(GuardRules.couldBeActive(Snapshot(alwaysSections = setOf(Section.INSTAGRAM_REELS))))
    }

    // --- accessibility list ---

    private val me = "com.alvarotc.sleepnfc/com.alvarotc.sleepnfc.guard.GuardService"

    @Test fun serviceIsAppendedToEmptyOrNull() {
        assertEquals(me, AccessibilityList.withService(null, me))
        assertEquals(me, AccessibilityList.withService("", me))
        assertEquals(me, AccessibilityList.withService(":", me))
    }

    @Test fun serviceIsAppendedAfterOthersWithoutTouchingThem() {
        assertEquals("a/.A:b/.B:$me", AccessibilityList.withService("a/.A:b/.B", me))
        assertEquals("a/.A:$me", AccessibilityList.withService("a/.A:", me))
    }

    @Test fun serviceAlreadyPresentChangesNothing() {
        assertNull(AccessibilityList.withService(me, me))
        assertNull(AccessibilityList.withService("a/.A:$me:", me))
    }
}
