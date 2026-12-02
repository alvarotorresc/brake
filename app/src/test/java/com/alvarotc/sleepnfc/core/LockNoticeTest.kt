package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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
}
