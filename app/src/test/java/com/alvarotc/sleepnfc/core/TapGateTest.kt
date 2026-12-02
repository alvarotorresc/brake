package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TapGateTest {
    private var t = 1_000L
    private val gate = TapGate({ t })

    @Test fun firstTapIsAccepted() {
        assertTrue(gate.tryStart())
    }

    @Test fun tapWhileProcessingIsIgnored() {
        assertTrue(gate.tryStart())
        t += 10_000
        assertFalse(gate.tryStart())
    }

    @Test fun tapRightAfterFinishIsIgnored() {
        assertTrue(gate.tryStart())
        t += 5_000 // processing took long: the window counts from the end
        gate.finish()
        t += 1_000
        assertFalse(gate.tryStart())
    }

    @Test fun tapAfterTheWindowIsAccepted() {
        assertTrue(gate.tryStart())
        gate.finish()
        t += 3_000
        assertTrue(gate.tryStart())
    }

    @Test fun ignoredTapDoesNotExtendTheWindow() {
        assertTrue(gate.tryStart())
        gate.finish()
        t += 2_000
        assertFalse(gate.tryStart())
        t += 1_000
        assertTrue(gate.tryStart())
    }
}
