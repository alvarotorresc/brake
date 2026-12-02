package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneOffset

class LockNoticeTest {
    private val work = Profile("w", "Work", setOf("a"))

    private fun snap(state: LockState, at: Long? = 5L) = Snapshot(
        state = state, profiles = listOf(work), defaultProfileId = "w", lockedProfileId = "w", lockedAtMillis = at,
    )

    @Test fun noNoticeWhenUnlocked() {
        assertNull(LockNotice.of(Snapshot()))
    }

    @Test fun cardLock() {
        assertEquals(LockNotice("Work", "Locked with the card", 5L), LockNotice.of(snap(LockState.LOCKED_NFC)))
    }

    @Test fun appLock() {
        assertEquals(LockNotice("Work", "Locked from the app", 5L), LockNotice.of(snap(LockState.LOCKED_APP)))
    }

    @Test fun legacyLockHasNoStartTime() {
        assertNull(LockNotice.of(snap(LockState.LOCKED_APP, at = null))?.sinceMillis)
    }

    @Test fun timedLockShowsEndTime() {
        val now = 1_704_146_400_000L // 2024-01-01 22:00 UTC
        val s = snap(LockState.LOCKED_APP).copy(lockEndsAtMillis = now + 100 * 60_000L)
        assertEquals(
            LockNotice("Work", "Locked until 23:40", 5L),
            LockNotice.of(s, now, ZoneOffset.UTC),
        )
    }

    @Test fun cardLockIgnoresEndTime() {
        val s = snap(LockState.LOCKED_NFC).copy(lockEndsAtMillis = 99L)
        assertEquals("Locked with the card", LockNotice.of(s, 0L, ZoneOffset.UTC)?.text)
    }
}
