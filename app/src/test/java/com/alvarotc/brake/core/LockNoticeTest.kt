package com.alvarotc.brake.core

import com.alvarotc.brake.i18n.en
import java.time.ZoneOffset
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
        val n = LockNotice.of(snap(LockState.LOCKED_NFC))!!
        assertEquals(Triple("Work", "Locked with the key", 5L), Triple(n.title, n.text.en(), n.sinceMillis))
    }

    @Test fun appLock() {
        val n = LockNotice.of(snap(LockState.LOCKED_APP))!!
        assertEquals(Triple("Work", "Locked from the app", 5L), Triple(n.title, n.text.en(), n.sinceMillis))
    }

    @Test fun legacyLockHasNoStartTime() {
        assertNull(LockNotice.of(snap(LockState.LOCKED_APP, at = null))?.sinceMillis)
    }

    @Test fun timedLockShowsEndTime() {
        val now = 1_704_146_400_000L // 2024-01-01 22:00 UTC
        val s = snap(LockState.LOCKED_APP).copy(lockEndsAtMillis = now + 100 * 60_000L)
        val n = LockNotice.of(s, now, ZoneOffset.UTC)!!
        assertEquals(Triple("Work", "Locked until 23:40", 5L), Triple(n.title, n.text.en(), n.sinceMillis))
    }

    @Test fun cardLockIgnoresEndTime() {
        val s = snap(LockState.LOCKED_NFC).copy(lockEndsAtMillis = 99L)
        assertEquals("Locked with the key", LockNotice.of(s, 0L, ZoneOffset.UTC)?.text?.en())
    }
}
