package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackCooldownTest {
    private var now = 0L
    private val cooldown = BackCooldown(cooldownMillis = 1_500L, clock = { now })

    @Test fun firstActionForAKeyIsAllowed() {
        assertTrue(cooldown.tryAcquire("com.android.chrome"))
    }

    @Test fun actionsWithinTheCooldownAreRefused() {
        assertTrue(cooldown.tryAcquire("a"))
        now = 1_499L
        assertFalse(cooldown.tryAcquire("a"))
    }

    @Test fun actionIsAllowedAgainOnceTheCooldownHasPassed() {
        assertTrue(cooldown.tryAcquire("a"))
        now = 1_500L
        assertTrue(cooldown.tryAcquire("a"))
    }

    @Test fun refusedCallsDoNotRestartTheWindow() {
        assertTrue(cooldown.tryAcquire("a"))
        now = 1_000L
        assertFalse(cooldown.tryAcquire("a"))
        now = 1_500L
        assertTrue(cooldown.tryAcquire("a"))
    }

    @Test fun keysHaveIndependentCooldowns() {
        assertTrue(cooldown.tryAcquire("a"))
        assertTrue(cooldown.tryAcquire("b"))
        assertFalse(cooldown.tryAcquire("a"))
        assertFalse(cooldown.tryAcquire("b"))
    }
}
