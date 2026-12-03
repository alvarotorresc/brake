package com.alvarotc.brake.ui

import com.alvarotc.brake.Pending
import com.alvarotc.brake.UiState
import com.alvarotc.brake.core.Snapshot
import com.alvarotc.brake.pairingFinished
import com.alvarotc.brake.pairingSucceeded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingStateTest {
    private val waiting = UiState(pending = Pending.PAIR)
    private val paired = Snapshot(unconfirmedCodes = listOf("AAAA-BBBB-CCCC", "DDDD-EEEE-FFFF"))

    @Test fun pendingLeavesPairTheMomentPairingSucceeds() {
        val s = waiting.pairingSucceeded(paired)
        assertEquals(Pending.NONE, s.pending)
        assertTrue(s.pairDone)
    }

    @Test fun codesAreAvailableAtSuccessAndAfterTheSuccessMoment() {
        val done = waiting.pairingSucceeded(paired)
        assertEquals(paired.unconfirmedCodes, done.newCodes)
        val after = done.pairingFinished()
        assertFalse(after.pairDone)
        assertEquals(paired.unconfirmedCodes, after.newCodes)
    }

    @Test fun noCodesMeansNoCodesSheet() {
        assertNull(waiting.pairingSucceeded(Snapshot()).newCodes)
    }

    @Test fun codesComeBackWithTheStoredStateAfterARestart() {
        assertEquals(paired.unconfirmedCodes, UiState(snapshot = paired).newCodes)
    }
}
