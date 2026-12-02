package com.alvarotc.brake.ui

import com.alvarotc.brake.core.LockState
import com.alvarotc.brake.ui.components.HeroMotion
import com.alvarotc.brake.ui.components.eyeShape
import com.alvarotc.brake.ui.components.heroLocked
import com.alvarotc.brake.ui.components.heroShowsHint
import com.alvarotc.brake.ui.components.nfcFrame
import com.alvarotc.brake.ui.components.nfcPhase
import com.alvarotc.brake.ui.components.shackleDrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockHeroTest {
    @Test fun unlockedIsOpenAndBothLocksAreShut() {
        assertFalse(heroLocked(LockState.UNLOCKED, paused = false))
        assertTrue(heroLocked(LockState.LOCKED_APP, paused = false))
        assertTrue(heroLocked(LockState.LOCKED_NFC, paused = false))
    }

    @Test fun aPauseOpensThePadlock() {
        assertFalse(heroLocked(LockState.LOCKED_APP, paused = true))
        assertFalse(heroLocked(LockState.LOCKED_NFC, paused = true))
    }

    @Test fun theTapHintNeedsAKeyAndMotion() {
        assertTrue(heroShowsHint(locked = false, canTap = true, reduceMotion = false))
        assertFalse(heroShowsHint(locked = true, canTap = true, reduceMotion = false))
        assertFalse(heroShowsHint(locked = false, canTap = false, reduceMotion = false))
        assertFalse(heroShowsHint(locked = false, canTap = true, reduceMotion = true))
    }

    @Test fun lockIsSlowAndUnlockIsFast() {
        assertEquals(640, HeroMotion.LOCK_MS)
        assertEquals(320, HeroMotion.UNLOCK_MS)
    }

    @Test fun theEyeAndTheSettleFitInsideTheLock() {
        assertTrue(HeroMotion.EYE_CLOSE_DELAY > 0)
        assertTrue(HeroMotion.EYE_CLOSE_DELAY + HeroMotion.EYE_CLOSE_MS <= HeroMotion.LOCK_MS)
        assertTrue(HeroMotion.SETTLE_DELAY + HeroMotion.SETTLE_MS <= HeroMotion.LOCK_MS)
    }

    @Test fun theBlinkFitsItsPeriodAndStopsShortOfTheLid() {
        assertEquals(6000, HeroMotion.BLINK_PERIOD)
        assertTrue(HeroMotion.BLINK_CLOSE + HeroMotion.BLINK_OPEN < HeroMotion.BLINK_PERIOD)
        assertTrue(HeroMotion.BLINK_DEPTH < 1f)
    }

    @Test fun shackleDropStartsOpenHitsReboundsAndSeats() {
        assertEquals(0f, shackleDrop(0f), 0.0001f)
        assertEquals(1f, shackleDrop(1f), 0.0001f)
        // Contact at 275 ms of 640: nearly down; then it bounces back up before seating.
        val contact = shackleDrop(275f / 640f)
        assertTrue(contact > 0.9f)
        assertTrue(shackleDrop(390f / 640f) < contact)
        assertTrue(shackleDrop(0.25f) < shackleDrop(0.4f))
    }

    @Test fun shackleDropClampsOutsideTheRange() {
        assertEquals(0f, shackleDrop(-1f), 0f)
        assertEquals(1f, shackleDrop(2f), 0f)
    }

    @Test fun eyeShapeGoesFromOpenLensToLid() {
        val open = eyeShape(0f)
        assertEquals(1f, open.lensScaleY, 0.0001f)
        assertEquals(1f, open.openAlpha, 0.0001f)
        assertEquals(0f, open.lidAlpha, 0.0001f)
        val shut = eyeShape(1f)
        assertEquals(0.15f, shut.lensScaleY, 0.0001f)
        assertEquals(0f, shut.openAlpha, 0.0001f)
        assertEquals(1f, shut.lidAlpha, 0.0001f)
        assertEquals(eyeShape(1f), eyeShape(5f))
    }

    @Test fun nfcPulseFadesInHoldsAndFadesOut() {
        assertEquals(0f, nfcFrame(0f).alpha, 0.0001f)
        assertEquals(-3f, nfcFrame(0f).dx, 0.0001f)
        assertEquals(1f, nfcFrame(0.22f).alpha, 0.0001f)
        assertEquals(0f, nfcFrame(0.22f).dx, 0.0001f)
        assertEquals(1f, nfcFrame(0.5f).alpha, 0.0001f)
        assertEquals(0f, nfcFrame(0.999f).alpha, 0.01f)
    }

    @Test fun theSecondArcFollowsTheFirstBy220ms() {
        assertEquals(0f, nfcPhase(0f, 0), 0f)
        assertEquals(0f, nfcPhase(HeroMotion.NFC_STAGGER.toFloat(), 1), 0.0001f)
        // Phases wrap, so the second arc is simply behind, never negative.
        assertEquals(nfcFrame(1f - 220f / 2800f), nfcFrame(nfcPhase(0f, 1)))
    }
}
