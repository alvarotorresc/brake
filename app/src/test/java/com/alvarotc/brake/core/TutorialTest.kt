package com.alvarotc.brake.core

import com.alvarotc.brake.i18n.en
import com.alvarotc.brake.i18n.stringEn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialTest {
    @Test fun hasSixStepsWithTheirOwnPicture() {
        assertEquals(6, TutorialNav.steps.size)
        assertEquals(6, TutorialNav.steps.map { it.illustration }.toSet().size)
    }

    @Test fun everyStepHasCopy() {
        TutorialNav.steps.forEach {
            assertTrue(stringEn(it.title).isNotBlank())
            assertTrue(stringEn(it.body).isNotBlank())
        }
    }

    /** "card" is only one shape a key can take; the thing you tap is always "the key". */
    @Test fun callsTheTappedThingAKeyNotACard() {
        TutorialNav.steps.forEach {
            listOf("your card", "the card", "pair a card").forEach { phrase ->
                val body = stringEn(it.body)
                assertFalse(body, body.contains(phrase, ignoreCase = true))
            }
        }
    }

    @Test fun nextWalksForwardAndStopsAtTheLastStep() {
        assertEquals(1, TutorialNav.next(0))
        assertEquals(5, TutorialNav.next(4))
        assertNull(TutorialNav.next(5))
    }

    @Test fun backWalksBackwardAndStopsAtTheFirstStep() {
        assertNull(TutorialNav.back(0))
        assertEquals(0, TutorialNav.back(1))
        assertEquals(4, TutorialNav.back(5))
    }

    @Test fun outOfRangeIndexesAreClamped() {
        assertEquals(0, TutorialNav.clamp(-3))
        assertEquals(5, TutorialNav.clamp(40))
        assertNull(TutorialNav.next(40))
        assertNull(TutorialNav.back(-1))
    }

    @Test fun primaryButtonHandsOffOnTheLastStep() {
        assertEquals("Next", stringEn(TutorialNav.primaryLabel(0, connectionReady = false)))
        assertEquals("Next", stringEn(TutorialNav.primaryLabel(4, connectionReady = true)))
        assertEquals("Set up connection", stringEn(TutorialNav.primaryLabel(5, connectionReady = false)))
        assertEquals("Done", stringEn(TutorialNav.primaryLabel(5, connectionReady = true)))
    }

    @Test fun progressLabelIsOneBased() {
        assertEquals("Step 1 of 6", TutorialNav.progressLabel(0).en())
        assertEquals("Step 6 of 6", TutorialNav.progressLabel(5).en())
    }
}
