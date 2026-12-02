package com.alvarotc.sleepnfc.core

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TimedLockTest {
    private val utc = ZoneId.of("UTC")
    private lateinit var store: InMemoryStore
    private lateinit var enforcer: FakeEnforcer
    private lateinit var c: LockController
    private var codes: List<String> = emptyList()
    private var now = 0L

    private fun at(d: Int, h: Int, m: Int) = LocalDateTime.of(2026, 3, d, h, m).atZone(utc).toInstant().toEpochMilli()
    private val hour = 3_600_000L
    private val minute = 60_000L

    @Before
    fun setUp() {
        store = InMemoryStore()
        enforcer = FakeEnforcer()
        now = at(2, 12, 0) // Monday
        c = LockController(store, enforcer, protectedPackages = setOf("self"), clock = { now }, zone = { utc })
        run {
            codes = (c.pairCard(CARD) as Outcome.Success).value
            c.setBlocked(setOf("a.insta", "b.tiktok"))
        }
    }

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }
    private fun snap() = store.snapshot
    private fun denied(o: Outcome<*>) = o as Outcome.Denied

    // --- duration ---

    @Test fun durationLockRecordsItsEnd() {
        assertEquals(LockState.LOCKED_APP, (run { c.lockFromApp(durationMillis = 2 * hour) } as Outcome.Success).value)
        assertEquals(now + 2 * hour, snap().lockEndsAtMillis)
        assertEquals(LockOrigin.DURATION, snap().lockOrigin)
    }

    @Test fun invalidDurationsAreDenied() {
        assertEquals(Reason.INVALID_DURATION, denied(run { c.lockFromApp(durationMillis = 0) }).reason)
        assertEquals(Reason.INVALID_DURATION, denied(run { c.lockFromApp(durationMillis = 25 * hour) }).reason)
        assertEquals(LockState.UNLOCKED, snap().state)
    }

    @Test fun appButtonCannotEndATimedLock() {
        run { c.lockFromApp(durationMillis = 2 * hour) }
        now += 48 * minute
        val d = denied(run { c.unlockFromApp() })
        assertEquals(Reason.TIMED_LOCK, d.reason)
        assertEquals(72 * minute, d.remainingMillis)
        assertEquals(LockState.LOCKED_APP, snap().state)
    }

    @Test fun appButtonWorksOnceTheTimeIsUp() {
        run { c.lockFromApp(durationMillis = hour) }
        now += hour
        assertEquals(LockState.UNLOCKED, (run { c.unlockFromApp() } as Outcome.Success).value)
    }

    @Test fun durationLockDoesNotOverrideAnExistingLock() {
        run { c.tapCard(CARD) }
        run { c.lockFromApp(durationMillis = hour) }
        assertEquals(LockState.LOCKED_NFC, snap().state)
        assertNull(snap().lockEndsAtMillis)
    }

    @Test fun tickDoesNothingBeforeTheEnd() {
        run { c.lockFromApp(durationMillis = hour) }
        now += 59 * minute
        run { c.tick() }
        assertEquals(LockState.LOCKED_APP, snap().state)
    }

    @Test fun tickUnlocksAtTheEndAndRecordsAnAppSession() {
        run { c.lockFromApp(durationMillis = hour) }
        val start = now
        now += hour
        assertEquals(LockState.UNLOCKED, (run { c.tick() } as Outcome.Success).value)
        assertEquals(LockState.UNLOCKED, snap().state)
        assertNull(snap().lockEndsAtMillis)
        assertEquals(LockOrigin.MANUAL, snap().lockOrigin)
        assertEquals(listOf(LockSession(start, now, LockVia.APP, "Default")), snap().sessions)
        assertTrue(enforcer.suspended.isEmpty())
    }

    @Test fun failedTimedUnlockKeepsTheLockAndRetries() {
        run { c.lockFromApp(durationMillis = hour) }
        enforcer.failing = setOf("a.insta", "b.tiktok")
        now += hour
        assertEquals(Reason.UNLOCK_FAILED, denied(run { c.tick() }).reason)
        assertEquals(LockState.LOCKED_APP, snap().state)
        enforcer.failing = emptySet()
        now += 5 * minute
        assertEquals(LockState.UNLOCKED, (run { c.tick() } as Outcome.Success).value)
        assertEquals(1, snap().sessions.size)
    }

    // --- early unlock with the card ---

    @Test fun cardOnATimedLockAsksFirst() {
        run { c.lockFromApp(durationMillis = 2 * hour) }
        now += 48 * minute
        val o = run { c.tapCard(CARD) } as Outcome.NeedsConfirmation
        assertEquals(72 * minute, o.remainingMillis)
        assertEquals(2 * hour, o.plannedMillis)
        assertEquals(LockState.LOCKED_APP, snap().state)
    }

    @Test fun wrongCardOnATimedLockIsJustDenied() {
        run { c.lockFromApp(durationMillis = hour) }
        assertEquals(Reason.WRONG_CARD, denied(run { c.tapCard(OTHER_CARD) }).reason)
    }

    @Test fun confirmingUnlocksWithTheCard() {
        run { c.lockFromApp(durationMillis = 2 * hour) }
        now += hour
        run { c.tapCard(CARD) }
        assertEquals(LockState.UNLOCKED, (run { c.confirmEarlyUnlock(CARD) } as Outcome.Success).value)
        assertEquals(LockState.UNLOCKED, snap().state)
        assertEquals(1, snap().sessions.size)
    }

    @Test fun confirmingNeedsTheRightCard() {
        run { c.lockFromApp(durationMillis = hour) }
        assertEquals(Reason.WRONG_CARD, denied(run { c.confirmEarlyUnlock(OTHER_CARD) }).reason)
        assertEquals(LockState.LOCKED_APP, snap().state)
    }

    @Test fun confirmingWhenNothingIsLockedIsDenied() {
        assertEquals(Reason.NOT_LOCKED, denied(run { c.confirmEarlyUnlock(CARD) }).reason)
    }

    @Test fun cardUnlocksDirectlyOnceTheTimeIsUp() {
        run { c.lockFromApp(durationMillis = hour) }
        now += hour + minute
        assertEquals(LockState.UNLOCKED, (run { c.tapCard(CARD) } as Outcome.Success).value)
    }

    @Test fun cardUnlocksAnOpenEndedAppLockDirectly() {
        run { c.lockFromApp() }
        assertEquals(LockState.UNLOCKED, (run { c.tapCard(CARD) } as Outcome.Success).value)
    }

    @Test fun emergencyCodeStillUnlocksATimedLock() {
        run { c.lockFromApp(durationMillis = hour) }
        assertEquals(LockState.UNLOCKED, (run { c.unlockWithCode(codes[0]) } as Outcome.Success).value)
        assertNull(snap().lockEndsAtMillis)
    }

    // --- strict mode ---

    @Test fun strictModeBlocksCodesWhileLocked() {
        run { c.setStrict(24 * hour) }
        run { c.tapCard(CARD) }
        val d = denied(run { c.unlockWithCode(codes[0]) })
        assertEquals(Reason.STRICT_MODE, d.reason)
        assertEquals(24 * hour, d.remainingMillis)
        assertEquals(3, snap().codes.size)
        assertEquals(LockState.LOCKED_NFC, snap().state)
    }

    @Test fun strictModeLeavesTheCardWorking() {
        run { c.setStrict(hour) }
        run { c.tapCard(CARD) }
        assertEquals(LockState.UNLOCKED, (run { c.tapCard(CARD) } as Outcome.Success).value)
    }

    @Test fun strictModeEndsOnItsOwn() {
        run { c.setStrict(hour) }
        run { c.lockFromApp() }
        now += hour
        assertEquals(LockState.UNLOCKED, (run { c.unlockWithCode(codes[0]) } as Outcome.Success).value)
    }

    @Test fun strictModeDoesNotStopACodeWhileUnlocked() {
        run { c.setStrict(hour) }
        assertEquals(LockState.UNLOCKED, (run { c.unlockWithCode(codes[0]) } as Outcome.Success).value)
    }

    @Test fun strictModeCannotBeShortenedOrClearedButCanBeExtended() {
        run { c.setStrict(10 * hour) }
        val d = denied(run { c.setStrict(2 * hour) })
        assertEquals(Reason.STRICT_ACTIVE, d.reason)
        assertEquals(10 * hour, d.remainingMillis)
        assertEquals(now + 10 * hour, snap().strictUntilMillis)
        run { c.setStrict(20 * hour) }
        assertEquals(now + 20 * hour, snap().strictUntilMillis)
    }

    @Test fun strictModeCanBeSetAgainAfterItEnded() {
        run { c.setStrict(hour) }
        now += 2 * hour
        run { c.setStrict(30 * minute) }
        assertEquals(now + 30 * minute, snap().strictUntilMillis)
    }

    @Test fun strictModeRejectsBadDurations() {
        assertEquals(Reason.INVALID_DURATION, denied(run { c.setStrict(0) }).reason)
        assertEquals(Reason.INVALID_DURATION, denied(run { c.setStrict(31 * 24 * hour) }).reason)
        assertNull(snap().strictUntilMillis)
    }

    // --- schedules ---

    private val weekdays = (1..5).map { DayOfWeek.of(it) }.toSet()
    private val night = Schedule(weekdays, 22 * 60, 7 * 60)

    private fun withNightSchedule(lastTick: Long? = null) {
        run { c.setProfileSchedule(DEFAULT_PROFILE_ID, night) }
        store.snapshot = snap().copy(lastTickMillis = lastTick)
    }

    @Test fun scheduleIsSavedOnTheProfile() {
        assertEquals(Outcome.Success(Unit), run { c.setProfileSchedule(DEFAULT_PROFILE_ID, night) })
        assertEquals(night, snap().defaultProfile.schedule)
        run { c.setProfileSchedule(DEFAULT_PROFILE_ID, null) }
        assertNull(snap().defaultProfile.schedule)
    }

    @Test fun scheduleRejectsBadInputAndLockedState() {
        assertEquals(Reason.INVALID_SCHEDULE, denied(run { c.setProfileSchedule(DEFAULT_PROFILE_ID, Schedule(emptySet(), 1, 2)) }).reason)
        assertEquals(Reason.UNKNOWN_PROFILE, denied(run { c.setProfileSchedule("nope", night) }).reason)
        run { c.lockFromApp() }
        assertEquals(Reason.LOCKED, denied(run { c.setProfileSchedule(DEFAULT_PROFILE_ID, night) }).reason)
    }

    @Test fun tickStartsAScheduledLockAndEndsItAtTheEnd() {
        withNightSchedule(lastTick = at(2, 21, 0))
        now = at(2, 22, 0)
        assertEquals(LockState.LOCKED_APP, (run { c.tick() } as Outcome.Success).let { snap().state })
        assertEquals(at(3, 7, 0), snap().lockEndsAtMillis)
        assertEquals(LockOrigin.SCHEDULE, snap().lockOrigin)
        assertEquals(setOf("a.insta", "b.tiktok"), enforcer.suspended)
        now = at(3, 7, 0)
        run { c.tick() }
        assertEquals(LockState.UNLOCKED, snap().state)
        assertEquals(LockVia.APP, snap().sessions.single().via)
        assertEquals(at(2, 22, 0), snap().sessions.single().startMillis)
    }

    @Test fun scheduledLockCannotBeEndedFromTheApp() {
        withNightSchedule(lastTick = at(2, 21, 0))
        now = at(2, 22, 0)
        run { c.tick() }
        assertEquals(Reason.TIMED_LOCK, denied(run { c.unlockFromApp() }).reason)
    }

    @Test fun cardEndsAScheduledLockWithoutAsking() {
        withNightSchedule(lastTick = at(2, 21, 0))
        now = at(2, 22, 0)
        run { c.tick() }
        now = at(2, 23, 0)
        assertEquals(LockState.UNLOCKED, (run { c.tapCard(CARD) } as Outcome.Success).value)
    }

    @Test fun anEndedScheduleDoesNotLockAgainInTheSameWindow() {
        withNightSchedule(lastTick = at(2, 21, 0))
        now = at(2, 22, 0)
        run { c.tick() }
        now = at(2, 23, 0)
        run { c.tapCard(CARD) }
        now = at(2, 23, 30)
        run { c.tick() }
        assertEquals(LockState.UNLOCKED, snap().state)
    }

    @Test fun tickCatchesUpAStartMissedWhileOff() {
        withNightSchedule(lastTick = at(2, 20, 0))
        now = at(2, 23, 30) // phone was off at 22:00
        run { c.tick() }
        assertEquals(LockState.LOCKED_APP, snap().state)
        assertEquals(at(3, 7, 0), snap().lockEndsAtMillis)
    }

    @Test fun tickDoesNotLockForAWindowThatAlreadyEnded() {
        withNightSchedule(lastTick = at(2, 20, 0))
        now = at(3, 8, 0)
        run { c.tick() }
        assertEquals(LockState.UNLOCKED, snap().state)
    }

    @Test fun firstTickNeverCatchesUp() {
        withNightSchedule(lastTick = null)
        now = at(2, 23, 30)
        run { c.tick() }
        assertEquals(LockState.UNLOCKED, snap().state)
        assertEquals(now, snap().lastTickMillis)
    }

    @Test fun scheduleDoesNotOverrideALockAlreadyOn() {
        withNightSchedule(lastTick = at(2, 21, 0))
        run { c.tapCard(CARD) }
        now = at(2, 22, 0)
        run { c.tick() }
        assertEquals(LockState.LOCKED_NFC, snap().state)
        assertNull(snap().lockEndsAtMillis)
    }

    @Test fun scheduleDoesNotOverrideAManualAppLock() {
        withNightSchedule(lastTick = at(2, 21, 0))
        now = at(2, 21, 30)
        run { c.lockFromApp() }
        now = at(2, 22, 0)
        run { c.tick() }
        assertEquals(LockOrigin.MANUAL, snap().lockOrigin)
        assertNull(snap().lockEndsAtMillis)
    }

    @Test fun scheduleOnAProfileWithoutAppsLocksNothing() {
        run { c.createProfile("Empty") }
        val id = snap().profiles.last().id
        run { c.setProfileSchedule(id, night) }
        store.snapshot = snap().copy(lastTickMillis = at(2, 21, 0))
        now = at(2, 22, 0)
        run { c.tick() }
        assertEquals(LockState.UNLOCKED, snap().state)
    }

    @Test fun clockGoingBackwardsDoesNotReplayOldStarts() {
        withNightSchedule(lastTick = at(5, 12, 0))
        now = at(2, 23, 0)
        run { c.tick() }
        assertEquals(LockState.UNLOCKED, snap().state)
        assertEquals(now, snap().lastTickMillis)
    }

    // --- when to wake up next ---

    @Test fun nextWakeIsTheNextScheduleStart() {
        withNightSchedule()
        assertEquals(at(2, 22, 0), Timeline.nextWake(snap(), now, utc))
    }

    @Test fun nextWakeIsTheLockEndWhenThatComesFirst() {
        withNightSchedule()
        run { c.lockFromApp(durationMillis = hour) }
        assertEquals(now + hour, Timeline.nextWake(snap(), now, utc))
    }

    @Test fun nextWakeIsNullWithNothingToDo() {
        assertNull(Timeline.nextWake(snap(), now, utc))
    }
}
