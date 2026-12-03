package com.alvarotc.brake.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackMapTest {
    private fun cue(e: FeedbackEvent) = FeedbackMap.cue(e)

    @Test fun onlyFiveMomentsMakeSound() {
        val withSound = FeedbackEvent.entries.filter { cue(it).sound != null }.toSet()
        assertEquals(
            setOf(
                FeedbackEvent.LOCK_WITH_KEY, FeedbackEvent.LOCK_FROM_APP, FeedbackEvent.UNLOCK_WITH_KEY,
                FeedbackEvent.UNLOCK_FROM_APP, FeedbackEvent.KEY_PAIRED, FeedbackEvent.CONNECTION_ESTABLISHED,
                FeedbackEvent.KEY_REJECTED,
            ),
            withSound,
        )
        assertEquals(FeedbackSound.entries.toSet(), withSound.mapNotNull { cue(it).sound }.toSet())
    }

    @Test fun lockAndUnlockShareTheirSoundWhateverTheOrigin() {
        assertEquals(FeedbackSound.LOCK, cue(FeedbackEvent.LOCK_WITH_KEY).sound)
        assertEquals(FeedbackSound.LOCK, cue(FeedbackEvent.LOCK_FROM_APP).sound)
        assertEquals(FeedbackSound.UNLOCK, cue(FeedbackEvent.UNLOCK_WITH_KEY).sound)
        assertEquals(FeedbackSound.UNLOCK, cue(FeedbackEvent.UNLOCK_FROM_APP).sound)
    }

    @Test fun lockWithKeyIsStrongerThanLockFromApp() {
        val key = cue(FeedbackEvent.LOCK_WITH_KEY).haptic!!
        val app = cue(FeedbackEvent.LOCK_FROM_APP).haptic!!
        assertEquals(listOf(1.0f, 0.7f), key.steps.map { it.scale })
        assertEquals(listOf(0.8f, 0.5f), app.steps.map { it.scale })
        assertEquals(HapticFallback.HEAVY_CLICK, key.fallback)
    }

    @Test fun hapticOnlyMomentsHaveNoSound() {
        listOf(
            FeedbackEvent.CODE_REJECTED, FeedbackEvent.PAUSE_START, FeedbackEvent.PAUSE_END, FeedbackEvent.STRICT_ON,
            FeedbackEvent.GUARD_BLOCKED, FeedbackEvent.TOGGLE_ON, FeedbackEvent.TOGGLE_OFF,
        ).forEach {
            assertNull("$it", cue(it).sound)
            assertNotNull("$it", cue(it).haptic)
        }
    }

    @Test fun silentMomentsAreSilent() {
        listOf(FeedbackEvent.SCHEDULED_LOCK, FeedbackEvent.SCHEDULED_UNLOCK, FeedbackEvent.CONNECTION_LOST, FeedbackEvent.ERROR)
            .forEach { assertTrue("$it", cue(it).isSilent) }
    }

    @Test fun rejectedCodeFeelsLikeRejectedKey() {
        assertEquals(cue(FeedbackEvent.KEY_REJECTED).haptic, cue(FeedbackEvent.CODE_REJECTED).haptic)
    }

    @Test fun strictModeIsTheHardestSingleBlow() {
        val steps = cue(FeedbackEvent.STRICT_ON).haptic!!.steps
        assertEquals(HapticStep(HapticPrimitive.THUD, 1.0f), steps.single())
    }

    @Test fun everyPatternHasSaneValues() {
        FeedbackEvent.entries.mapNotNull { cue(it).haptic }.forEach { p ->
            assertTrue(p.steps.isNotEmpty())
            p.steps.forEach { assertTrue(it.scale > 0f && it.scale <= 1f && it.delayMillis >= 0) }
        }
    }
}

class FeedbackPlannerTest {
    private var now = 0L
    private val planner = FeedbackPlanner { now }
    private val on = FeedbackEnv()

    @Test fun everythingOnPlaysSoundAndHaptic() {
        val c = planner.plan(FeedbackEvent.LOCK_WITH_KEY, on)
        assertEquals(FeedbackSound.LOCK, c.sound)
        assertNotNull(c.haptic)
    }

    @Test fun soundsOffKeepsTheHaptic() {
        val c = planner.plan(FeedbackEvent.LOCK_WITH_KEY, on.copy(settings = FeedbackSettings(soundsEnabled = false)))
        assertNull(c.sound)
        assertNotNull(c.haptic)
    }

    @Test fun hapticsOffKeepsTheSound() {
        val c = planner.plan(FeedbackEvent.LOCK_WITH_KEY, on.copy(settings = FeedbackSettings(hapticsEnabled = false)))
        assertEquals(FeedbackSound.LOCK, c.sound)
        assertNull(c.haptic)
    }

    @Test fun silentOrVibrateRingerMutesSoundOnly() {
        val c = planner.plan(FeedbackEvent.UNLOCK_WITH_KEY, on.copy(ringerNormal = false))
        assertNull(c.sound)
        assertNotNull(c.haptic)
    }

    @Test fun alarmsOnlyAndTotalSilenceMuteSound() {
        for (dnd in listOf(DndLevel.ALARMS_ONLY, DndLevel.TOTAL_SILENCE)) {
            assertNull("$dnd", planner.plan(FeedbackEvent.KEY_PAIRED, on.copy(dnd = dnd)).sound)
        }
        assertEquals(FeedbackSound.PAIR, planner.plan(FeedbackEvent.KEY_PAIRED, on.copy(dnd = DndLevel.PRIORITY)).sound)
    }

    @Test fun totalSilenceAlsoMutesHaptics() {
        assertTrue(planner.plan(FeedbackEvent.LOCK_WITH_KEY, on.copy(dnd = DndLevel.TOTAL_SILENCE)).isSilent)
        assertNotNull(planner.plan(FeedbackEvent.LOCK_WITH_KEY, on.copy(dnd = DndLevel.ALARMS_ONLY)).haptic)
    }

    @Test fun backgroundOrScreenOffMutesSoundOnly() {
        for (env in listOf(on.copy(appVisible = false), on.copy(screenOn = false))) {
            val c = planner.plan(FeedbackEvent.LOCK_WITH_KEY, env)
            assertNull(c.sound)
            assertNotNull(c.haptic)
        }
    }

    @Test fun pauseEndOnlyVibratesWhileTheAppIsVisible() {
        assertNotNull(planner.plan(FeedbackEvent.PAUSE_END, on).haptic)
        assertTrue(planner.plan(FeedbackEvent.PAUSE_END, on.copy(appVisible = false)).isSilent)
    }

    @Test fun silentEventsStaySilentWithEverythingOn() {
        assertTrue(planner.plan(FeedbackEvent.SCHEDULED_LOCK, on).isSilent)
        assertTrue(planner.plan(FeedbackEvent.ERROR, on).isSilent)
    }

    @Test fun guardVibratesAtMostOnceEveryFiveSeconds() {
        assertNotNull(planner.plan(FeedbackEvent.GUARD_BLOCKED, on).haptic)
        now = 4_999
        assertNull(planner.plan(FeedbackEvent.GUARD_BLOCKED, on).haptic)
        now = 5_000
        assertNotNull(planner.plan(FeedbackEvent.GUARD_BLOCKED, on).haptic)
    }

    @Test fun guardCooldownIsNotSpentWhileHapticsAreOff() {
        val off = on.copy(settings = FeedbackSettings(hapticsEnabled = false))
        assertNull(planner.plan(FeedbackEvent.GUARD_BLOCKED, off).haptic)
        assertNotNull(planner.plan(FeedbackEvent.GUARD_BLOCKED, on).haptic)
    }

    @Test fun otherEventsAreNotRateLimited() {
        assertNotNull(planner.plan(FeedbackEvent.TOGGLE_ON, on).haptic)
        assertNotNull(planner.plan(FeedbackEvent.TOGGLE_ON, on).haptic)
    }

    @Test fun settingsDefaultToOn() {
        assertTrue(FeedbackSettings().soundsEnabled)
        assertTrue(FeedbackSettings().hapticsEnabled)
        assertFalse(FeedbackSettings(soundsEnabled = false).soundsEnabled)
    }
}

class FeedbackEventsTest {
    @Test fun cardTapMapsToLockUnlockOrRejection() {
        assertEquals(FeedbackEvent.LOCK_WITH_KEY, FeedbackEvents.forCardTap(Outcome.Success(LockState.LOCKED_NFC)))
        assertEquals(FeedbackEvent.UNLOCK_WITH_KEY, FeedbackEvents.forCardTap(Outcome.Success(LockState.UNLOCKED)))
        assertEquals(FeedbackEvent.KEY_REJECTED, FeedbackEvents.forCardTap(Outcome.Denied(Reason.WRONG_CARD)))
        assertEquals(FeedbackEvent.KEY_REJECTED, FeedbackEvents.forCardTap(Outcome.Denied(Reason.NO_CARD)))
    }

    @Test fun confirmationPendingAndGenericFailuresAreSilent() {
        assertNull(FeedbackEvents.forCardTap(Outcome.NeedsConfirmation(1, 2)))
        assertNull(FeedbackEvents.forCardTap(Outcome.Denied(Reason.UNLOCK_FAILED)))
        assertNull(FeedbackEvents.forDenial(Reason.LOCKED))
    }

    @Test fun wrongCodeOnlyVibrates() {
        assertEquals(FeedbackEvent.CODE_REJECTED, FeedbackEvents.forDenial(Reason.WRONG_CODE))
    }

    @Test fun pauseEndIsAPauseThatClearedWhileStillLocked() {
        val paused = Snapshot(state = LockState.LOCKED_APP, pauseUntilMillis = 100L)
        assertTrue(FeedbackEvents.pauseEnded(paused, paused.copy(pauseUntilMillis = null)))
        assertFalse(FeedbackEvents.pauseEnded(paused, paused))
        assertFalse(FeedbackEvents.pauseEnded(paused, paused.copy(state = LockState.UNLOCKED, pauseUntilMillis = null)))
        assertFalse(FeedbackEvents.pauseEnded(Snapshot(state = LockState.LOCKED_APP), Snapshot(state = LockState.LOCKED_APP)))
    }
}

class SafeDeliveryTest {
    private val cue = FeedbackCue(
        FeedbackSound.PAIR,
        HapticPattern(listOf(HapticStep(HapticPrimitive.CLICK, 0.5f)), HapticFallback.CLICK),
    )

    @Test fun aThrowingVibratorDoesNotStopTheCallerAndSoundStillPlays() {
        var sounds = 0
        val errors = mutableListOf<Throwable>()
        deliverSafely(cue, { sounds++ }, { throw SecurityException("no VIBRATE") }, errors::add)
        org.junit.Assert.assertEquals(1, sounds)
        org.junit.Assert.assertEquals(1, errors.size)
    }

    @Test fun aThrowingSoundDoesNotStopTheHaptic() {
        var haptics = 0
        deliverSafely(cue, { throw IllegalStateException("audio") }, { haptics++ }, {})
        org.junit.Assert.assertEquals(1, haptics)
    }
}
