package com.alvarotc.brake.core

import com.alvarotc.brake.i18n.en
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PauseTest {
    private val utc = ZoneId.of("UTC")
    private lateinit var store: InMemoryStore
    private lateinit var enforcer: FakeEnforcer
    private lateinit var c: LockController
    private var now = 0L

    private fun at(d: Int, h: Int, m: Int) = LocalDateTime.of(2026, 3, d, h, m).atZone(utc).toInstant().toEpochMilli()
    private val minute = 60_000L
    private val hour = 3_600_000L
    private val apps = setOf("a.insta", "b.tiktok")

    @Before
    fun setUp() {
        store = InMemoryStore()
        enforcer = FakeEnforcer()
        now = at(2, 12, 0) // Monday
        c = LockController(store, enforcer, protectedPackages = setOf("self"), clock = { now }, zone = { utc })
        run {
            c.pairCard(CARD)
            c.setBlocked(apps)
            c.setPauseAllowed(DEFAULT_PROFILE_ID, true)
        }
    }

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }
    private fun snap() = store.snapshot
    private fun denied(o: Outcome<*>) = o as Outcome.Denied

    @Test fun pauseCanBeToggledOnlyWhileUnlocked() {
        assertTrue(snap().defaultProfile.pauseAllowed)
        run { c.lockFromApp() }
        assertEquals(Reason.LOCKED, denied(run { c.setPauseAllowed(DEFAULT_PROFILE_ID, false) }).reason)
        assertTrue(snap().defaultProfile.pauseAllowed)
    }

    @Test fun appLockCanPauseAndTheLockStaysOn() {
        run { c.lockFromApp() }
        val lockedAt = snap().lockedAtMillis
        val r = run { c.startPause() } as Outcome.Success
        assertEquals(now + 5 * minute, r.value)
        val s = snap()
        assertEquals(LockState.LOCKED_APP, s.state)
        assertEquals(now + 5 * minute, s.pauseUntilMillis)
        assertEquals("2026-03-02", s.lastPauseDay)
        assertEquals(lockedAt, s.lockedAtMillis)
        assertEquals(apps, s.suspended)
        assertTrue(enforcer.suspended.isEmpty())
        assertTrue(s.isPaused(now))
        assertTrue(s.sessions.isEmpty())
    }

    @Test fun cardLockCanPause() {
        run { c.tapCard(CARD) }
        assertTrue(run { c.startPause() } is Outcome.Success)
        assertEquals(LockState.LOCKED_NFC, snap().state)
    }

    @Test fun durationLockCanPauseWithoutMovingItsEnd() {
        run { c.lockFromApp(durationMillis = 2 * hour) }
        val end = snap().lockEndsAtMillis
        assertTrue(run { c.startPause() } is Outcome.Success)
        assertEquals(end, snap().lockEndsAtMillis)
        assertEquals(LockOrigin.DURATION, snap().lockOrigin)
    }

    @Test fun scheduledLockCanPauseWithoutMovingItsEnd() {
        run { c.setProfileSchedule(DEFAULT_PROFILE_ID, Schedule(setOf(DayOfWeek.MONDAY), 12 * 60 + 30, 14 * 60)) }
        run { c.tick() }
        now = at(2, 12, 31)
        run { c.tick() }
        assertEquals(LockOrigin.SCHEDULE, snap().lockOrigin)
        val end = snap().lockEndsAtMillis
        assertTrue(run { c.startPause() } is Outcome.Success)
        assertEquals(end, snap().lockEndsAtMillis)
        assertEquals(LockOrigin.SCHEDULE, snap().lockOrigin)
    }

    @Test fun notAllowedProfileCannotPause() {
        run { c.setPauseAllowed(DEFAULT_PROFILE_ID, false); c.lockFromApp() }
        assertEquals(Reason.PAUSE_NOT_ALLOWED, denied(run { c.startPause() }).reason)
        assertNull(snap().pauseUntilMillis)
        assertEquals(apps, enforcer.suspended)
    }

    @Test fun cannotPauseWhenUnlocked() {
        assertEquals(Reason.NOT_LOCKED, denied(run { c.startPause() }).reason)
    }

    @Test fun strictModeBlocksThePause() {
        run { c.setStrict(hour); c.lockFromApp() }
        val d = denied(run { c.startPause() })
        assertEquals(Reason.STRICT_MODE, d.reason)
        assertEquals(hour, d.remainingMillis)
        assertEquals(apps, enforcer.suspended)
    }

    @Test fun pauseWorksOnceStrictModeIsOver() {
        run { c.setStrict(hour) }
        now += 2 * hour
        run { c.lockFromApp() }
        assertTrue(run { c.startPause() } is Outcome.Success)
    }

    @Test fun onlyOnePauseAWholeDayAcrossLocks() {
        run { c.lockFromApp() }
        run { c.startPause() }
        now += 5 * minute
        run { c.tick() }
        assertEquals(Reason.PAUSE_USED_TODAY, denied(run { c.startPause() }).reason)
        run { c.unlockFromApp(); c.lockFromApp() }
        assertEquals(Reason.PAUSE_USED_TODAY, denied(run { c.startPause() }).reason)
    }

    @Test fun pauseIsAvailableAgainAfterLocalMidnight() {
        now = at(2, 23, 50)
        run { c.lockFromApp() }
        run { c.startPause() }
        now = at(2, 23, 59)
        run { c.tick() }
        assertEquals(Reason.PAUSE_USED_TODAY, denied(run { c.startPause() }).reason)
        now = at(3, 0, 0)
        assertTrue(run { c.startPause() } is Outcome.Success)
        assertEquals("2026-03-03", snap().lastPauseDay)
    }

    @Test fun dayBoundaryFollowsTheZone() {
        val madrid = ZoneId.of("Europe/Madrid")
        c = LockController(store, enforcer, clock = { now }, zone = { madrid })
        now = LocalDateTime.of(2026, 3, 2, 23, 30).atZone(utc).toInstant().toEpochMilli() // 00:30 on the 3rd in Madrid
        run { c.lockFromApp(); c.startPause() }
        assertEquals("2026-03-03", snap().lastPauseDay)
    }

    @Test fun cannotPauseTwiceAtOnce() {
        run { c.lockFromApp(); c.startPause() }
        assertEquals(Reason.PAUSE_ACTIVE, denied(run { c.startPause() }).reason)
    }

    @Test fun tickDuringThePauseChangesNothing() {
        run { c.lockFromApp(); c.startPause() }
        now += 4 * minute
        run { c.tick() }
        assertNotNull(snap().pauseUntilMillis)
        assertTrue(enforcer.suspended.isEmpty())
    }

    @Test fun expiryResuspendsExactlyTheStoredSet() {
        run { c.lockFromApp(); c.startPause() }
        // The profile's apps differ now; what was suspended is what comes back.
        store.snapshot = snap().copy(profiles = listOf(snap().defaultProfile.copy(apps = setOf("z.other"))))
        now += 5 * minute
        assertTrue(run { c.tick() } is Outcome.Success)
        assertEquals(apps, enforcer.suspended)
        assertNull(snap().pauseUntilMillis)
        assertEquals(LockState.LOCKED_APP, snap().state)
        assertEquals(apps, snap().suspended)
        assertTrue(snap().failedPackages.isEmpty())
    }

    @Test fun failedResuspendKeepsThePauseMarkedAndRetries() {
        run { c.lockFromApp(); c.startPause() }
        now += 5 * minute
        enforcer.failing = apps
        assertEquals(Reason.PAUSE_RESUME_FAILED, denied(run { c.tick() }).reason)
        assertNotNull(snap().pauseUntilMillis)
        assertFalse(snap().isPaused(now))
        assertEquals(apps.sorted(), snap().failedPackages.sorted())
        assertEquals(LockState.LOCKED_APP, snap().state)
        // An expired, unapplied pause keeps the alarm due.
        assertTrue(Timeline.nextWake(snap(), now, utc)!! <= now)
        enforcer.failing = emptySet()
        now += minute
        assertTrue(run { c.tick() } is Outcome.Success)
        assertNull(snap().pauseUntilMillis)
        assertEquals(apps, enforcer.suspended)
        assertTrue(snap().failedPackages.isEmpty())
    }

    @Test fun partialResuspendFailureClearsThePauseAndReportsThePackage() {
        run { c.lockFromApp(); c.startPause() }
        now += 5 * minute
        enforcer.failing = setOf("a.insta")
        assertTrue(run { c.tick() } is Outcome.Success)
        assertNull(snap().pauseUntilMillis)
        assertEquals(listOf("a.insta"), snap().failedPackages)
    }

    @Test fun missedAlarmIsFixedByTheNextTick() {
        run { c.lockFromApp(); c.startPause() }
        now += 3 * hour
        run { c.tick() }
        assertEquals(apps, enforcer.suspended)
        assertNull(snap().pauseUntilMillis)
    }

    @Test fun nextWakeIncludesThePauseEnd() {
        run { c.lockFromApp(); c.startPause() }
        assertEquals(now + 5 * minute, Timeline.nextWake(snap(), now, utc))
    }

    @Test fun startFailureChangesNothing() {
        run { c.lockFromApp() }
        enforcer.failing = apps
        assertEquals(Reason.UNLOCK_FAILED, denied(run { c.startPause() }).reason)
        assertNull(snap().pauseUntilMillis)
        assertNull(snap().lastPauseDay)
    }

    @Test fun unlockDuringThePauseWorksAndClearsIt() {
        run { c.lockFromApp(); c.startPause() }
        now += minute
        assertTrue(run { c.unlockFromApp() } is Outcome.Success)
        assertNull(snap().pauseUntilMillis)
        assertEquals("2026-03-02", snap().lastPauseDay)
        assertEquals(1, snap().sessions.size)
    }

    @Test fun cardUnlockDuringThePauseClearsIt() {
        run { c.tapCard(CARD); c.startPause() }
        assertTrue(run { c.tapCard(CARD) } is Outcome.Success)
        assertNull(snap().pauseUntilMillis)
        assertEquals(LockState.UNLOCKED, snap().state)
    }

    @Test fun codeUnlockDuringThePauseClearsIt() {
        val codes = (run { c.regenerateCodes(CARD) } as Outcome.Success).value
        run { c.tapCard(CARD); c.startPause() }
        assertTrue(run { c.unlockWithCode(codes[0]) } is Outcome.Success)
        assertNull(snap().pauseUntilMillis)
        assertEquals(LockState.UNLOCKED, snap().state)
    }

    @Test fun lockEndingDuringThePauseIsANormalUnlock() {
        run { c.lockFromApp(durationMillis = 3 * minute) }
        run { c.startPause() }
        now += 4 * minute
        assertTrue(run { c.tick() } is Outcome.Success)
        assertEquals(LockState.UNLOCKED, snap().state)
        assertNull(snap().pauseUntilMillis)
        assertEquals(1, snap().sessions.size)
        assertTrue(enforcer.suspended.isEmpty())
    }

    @Test fun sessionKeepsCountingThroughThePause() {
        run { c.lockFromApp() }
        val start = now
        run { c.startPause() }
        now += 10 * minute
        run { c.tick() }
        now += 10 * minute
        run { c.unlockFromApp() }
        val session = snap().sessions.single()
        assertEquals(start, session.startMillis)
        assertEquals(now, session.endMillis)
    }

    @Test fun reapplyKeepsAppsOpenDuringThePauseAndResuspendsAfter() {
        run { c.lockFromApp(); c.startPause() }
        run { c.reapply() }
        assertTrue(enforcer.suspended.isEmpty())
        assertNotNull(snap().pauseUntilMillis)
        now += 6 * minute
        run { c.reapply() }
        assertEquals(apps, enforcer.suspended)
        assertNull(snap().pauseUntilMillis)
    }

    @Test fun noticeSaysPausedAndUntilWhen() {
        run { c.lockFromApp(); c.startPause() }
        assertEquals("Paused until 12:05", LockNotice.of(snap(), now, utc)!!.text.en())
        assertEquals("Locked from the app", LockNotice.of(snap(), now + 6 * minute, utc)!!.text.en())
    }
}
