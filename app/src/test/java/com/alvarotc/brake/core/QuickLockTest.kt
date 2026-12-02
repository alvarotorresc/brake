package com.alvarotc.brake.core

import com.alvarotc.brake.i18n.en
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickLockTest {
    private fun msg(o: Outcome<LockState>) = QuickLock.message(o)?.en()
    private fun failureText(e: Exception) = QuickLock.failure(e).en()

    private val night = Profile("night", "Night")
    private val base = Snapshot(
        profiles = listOf(Profile(DEFAULT_PROFILE_ID, DEFAULT_PROFILE_NAME), night),
    )

    @Test fun tileLocksWhenUnlocked() {
        val t = QuickLock.tile(LockState.UNLOCKED)
        assertEquals(QuickAction.LOCK, t.action)
        assertFalse(t.active)
        assertEquals("Unlocked", t.subtitle.en())
    }

    @Test fun tileUnlocksAppLock() {
        val t = QuickLock.tile(LockState.LOCKED_APP)
        assertEquals(QuickAction.UNLOCK, t.action)
        assertTrue(t.active)
        assertEquals("Locked from app", t.subtitle.en())
    }

    @Test fun tileOnlyOpensAppForCardLock() {
        val t = QuickLock.tile(LockState.LOCKED_NFC)
        assertEquals(QuickAction.OPEN_APP, t.action)
        assertTrue(t.active)
        assertEquals("Locked by key", t.subtitle.en())
    }

    @Test fun widgetUnlockedShowsDefaultProfileAndLockButton() {
        val w = QuickLock.widget(base.copy(defaultProfileId = "night"))
        assertFalse(w.locked)
        assertEquals("Unlocked", w.title.en())
        assertEquals("Night", w.profile)
        assertNull(w.timerStartMillis)
        assertNull(w.hint)
        assertEquals(QuickAction.LOCK, w.button)
        assertEquals("Lock now", w.buttonLabel?.en())
    }

    @Test fun widgetCardLockHasTimerAndHintNoButton() {
        val w = QuickLock.widget(
            base.copy(state = LockState.LOCKED_NFC, lockedProfileId = "night", lockedAtMillis = 5_000L),
        )
        assertTrue(w.locked)
        assertEquals("Locked by key", w.title.en())
        assertEquals("Night", w.profile)
        assertEquals(5_000L, w.timerStartMillis)
        assertEquals("Tap your key to unlock", w.hint?.en())
        assertNull(w.button)
        assertNull(w.buttonLabel?.en())
    }

    @Test fun widgetAppLockHasUnlockButton() {
        val w = QuickLock.widget(base.copy(state = LockState.LOCKED_APP, lockedAtMillis = 1L))
        assertEquals("Locked from app", w.title.en())
        assertEquals(DEFAULT_PROFILE_NAME, w.profile)
        assertNull(w.hint)
        assertEquals(QuickAction.UNLOCK, w.button)
        assertEquals("Unlock", w.buttonLabel?.en())
    }

    @Test fun widgetLegacyLockWithoutStartHasNoTimer() {
        val w = QuickLock.widget(base.copy(state = LockState.LOCKED_APP, lockedAtMillis = null))
        assertNull(w.timerStartMillis)
    }

    @Test fun chronometerBaseCountsFromLockStart() {
        // Locked 90 s ago, device uptime 1_000_000 ms: the chronometer reads 1:30 right away.
        assertEquals(910_000L, QuickLock.chronometerBase(10_000L, 100_000L, 1_000_000L))
    }

    @Test fun chronometerBaseNeverRunsAheadOfNow() {
        // A start in the future (clock change) clamps to zero elapsed.
        assertEquals(1_000_000L, QuickLock.chronometerBase(200_000L, 100_000L, 1_000_000L))
    }

    @Test fun cleanSuccessIsSilent() {
        assertNull(msg(Outcome.Success(LockState.LOCKED_APP)))
        assertNull(msg(Outcome.Success(LockState.UNLOCKED)))
    }

    @Test fun partialLockWarns() {
        assertEquals(
            "Locked, but 2 apps could not be paused.",
            msg(Outcome.Success(LockState.LOCKED_APP, listOf("a", "b"))),
        )
        assertEquals(
            "Locked, but 1 app could not be paused.",
            msg(Outcome.Success(LockState.LOCKED_APP, listOf("a"))),
        )
    }

    @Test fun partialUnlockWarns() {
        assertEquals(
            "Unlocked, but 1 app could not be restored.",
            msg(Outcome.Success(LockState.UNLOCKED, listOf("a"))),
        )
    }

    @Test fun deniedReasonsAreExplained() {
        assertEquals("Pick apps to block first.", msg(Outcome.Denied(Reason.EMPTY_LIST)))
        assertEquals(
            "Locked by key. Tap your key to unlock.",
            msg(Outcome.Denied(Reason.NEEDS_CARD_OR_CODE)),
        )
        assertEquals(
            "Could not unlock. Still locked, try again.",
            msg(Outcome.Denied(Reason.UNLOCK_FAILED)),
        )
        assertEquals("Nothing changed.", msg(Outcome.Denied(Reason.NOT_LOCKED)))
    }

    @Test fun unavailableEnforcerShowsItsOwnText() {
        assertEquals(
            "Shizuku is not running.",
            failureText(EnforcerUnavailableException("Shizuku is not running.")),
        )
    }

    @Test fun unexpectedErrorsDoNotLeakDetails() {
        assertEquals("Something went wrong. Nothing changed.", failureText(IllegalStateException("boom")))
    }

    // 2024-01-01 22:00 UTC; the lock ends at 23:40 the same day.
    private val now = 1_704_146_400_000L
    private val ends = now + 100 * 60_000L
    private val utc = ZoneOffset.UTC

    @Test fun tileOpensAppForTimedLock() {
        val t = QuickLock.tile(LockState.LOCKED_APP, ends, now, utc)
        assertEquals(QuickAction.OPEN_APP, t.action)
        assertTrue(t.active)
        assertEquals("Until 23:40", t.subtitle.en())
    }

    @Test fun tileUnlocksAppLockWhoseTimeIsUp() {
        val t = QuickLock.tile(LockState.LOCKED_APP, now - 1, now, utc)
        assertEquals(QuickAction.UNLOCK, t.action)
        assertEquals("Locked from app", t.subtitle.en())
    }

    @Test fun tileTimedLockOnAnotherDayShowsDate() {
        val t = QuickLock.tile(LockState.LOCKED_APP, now + 24 * 3_600_000L, now, utc)
        assertEquals("Until Tue 2 Jan, 22:00", t.subtitle.en())
    }

    @Test fun widgetTimedLockHasNoUnlockButton() {
        val w = QuickLock.widget(base.copy(state = LockState.LOCKED_APP, lockedAtMillis = now, lockEndsAtMillis = ends), now, utc)
        assertTrue(w.locked)
        assertEquals("Timed lock", w.title.en())
        assertEquals("Until 23:40", w.hint?.en())
        assertNull(w.button)
        assertNull(w.buttonLabel?.en())
        assertEquals(now, w.timerStartMillis)
    }

    @Test fun widgetKeepsUnlockWhenTimeIsUp() {
        val w = QuickLock.widget(base.copy(state = LockState.LOCKED_APP, lockEndsAtMillis = now - 1), now, utc)
        assertEquals(QuickAction.UNLOCK, w.button)
    }

    @Test fun timedLockRefusalIsExplained() {
        assertEquals(
            "This lock ends on its own. Open the app to see when.",
            msg(Outcome.Denied(Reason.TIMED_LOCK, 5_000L)),
        )
        assertEquals("Only your key can end this lock early.", msg(Outcome.NeedsConfirmation(5_000L, 9_000L)))
    }
}
