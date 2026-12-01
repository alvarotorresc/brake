package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ModeTest {
    @Test fun deviceOwnerWinsOverShizuku() {
        assertEquals(Mode.DEVICE_OWNER, selectMode(true, true, true, true))
        assertEquals(Mode.DEVICE_OWNER, selectMode(true, false, false, false))
    }

    @Test fun shizukuNeedsInstalledRunningAndGranted() {
        assertEquals(Mode.SHIZUKU, selectMode(false, true, true, true))
        assertEquals(Mode.SHIZUKU_NEEDS_PERMISSION, selectMode(false, true, true, false))
        assertEquals(Mode.SHIZUKU_NOT_RUNNING, selectMode(false, true, false, false))
        assertEquals(Mode.SHIZUKU_NOT_INSTALLED, selectMode(false, false, false, false))
    }

    @Test fun onlyOwnerOwnAdbAndShizukuAreReady() {
        assertEquals(setOf(Mode.DEVICE_OWNER, Mode.OWN_ADB, Mode.SHIZUKU), Mode.entries.filter { it.ready }.toSet())
    }

    @Test fun ownAdbSitsBetweenOwnerAndShizuku() {
        assertEquals(Mode.DEVICE_OWNER, selectMode(true, true, true, true, ownAdbPaired = true))
        assertEquals(Mode.OWN_ADB, selectMode(false, true, true, true, ownAdbPaired = true))
        assertEquals(Mode.OWN_ADB, selectMode(false, false, false, false, ownAdbPaired = true))
        assertEquals(Mode.SHIZUKU, selectMode(false, true, true, true, ownAdbPaired = false))
    }

    @Test fun routesToOwnAdbEnforcer() {
        val owner = FakeEnforcer(); val shizuku = FakeEnforcer(); val adb = FakeEnforcer()
        ModeEnforcer({ Mode.OWN_ADB }, owner, shizuku, adb).setLocked(true, setOf("a"))
        assertEquals(1, adb.calls.size)
        assertTrue(owner.calls.isEmpty() && shizuku.calls.isEmpty())
    }

    private fun routed(mode: Mode): Triple<FakeEnforcer, FakeEnforcer, ModeEnforcer> {
        val owner = FakeEnforcer()
        val shizuku = FakeEnforcer()
        return Triple(owner, shizuku, ModeEnforcer({ mode }, owner, shizuku))
    }

    @Test fun routesToDeviceOwnerEnforcer() {
        val (owner, shizuku, e) = routed(Mode.DEVICE_OWNER)
        e.setLocked(true, setOf("a"))
        assertEquals(1, owner.calls.size)
        assertTrue(shizuku.calls.isEmpty())
    }

    @Test fun routesToShizukuEnforcer() {
        val (owner, shizuku, e) = routed(Mode.SHIZUKU)
        e.setLocked(true, setOf("a"))
        assertTrue(owner.calls.isEmpty())
        assertEquals(1, shizuku.calls.size)
    }

    @Test fun unavailableEnforcerThrowsAndTouchesNothing() {
        for (m in listOf(Mode.SHIZUKU_NOT_RUNNING, Mode.SHIZUKU_NEEDS_PERMISSION, Mode.SHIZUKU_NOT_INSTALLED)) {
            val (owner, shizuku, e) = routed(m)
            try {
                e.setLocked(false, setOf("a"))
                fail("expected exception for $m")
            } catch (_: EnforcerUnavailableException) {
            }
            assertTrue(owner.calls.isEmpty() && shizuku.calls.isEmpty())
        }
    }

    @Test fun unavailableEnforcerLeavesControllerStateUnchanged() {
        val store = InMemoryStore(Snapshot(state = LockState.LOCKED_APP, profiles = listOf(Profile(DEFAULT_PROFILE_ID, "Default", setOf("a")))))
        val c = LockController(store, ModeEnforcer({ Mode.SHIZUKU_NOT_RUNNING }, FakeEnforcer(), FakeEnforcer()))
        try {
            kotlinx.coroutines.runBlocking { c.unlockFromApp() }
            fail("expected exception")
        } catch (_: EnforcerUnavailableException) {
        }
        assertEquals(LockState.LOCKED_APP, store.snapshot.state)
    }

    // --- pm output parsing ---

    @Test fun pmSuccessParsing() {
        assertTrue(PmOutput.succeeded(0, "Package com.x new suspended state: true\n", true))
        assertTrue(PmOutput.succeeded(0, "Package com.x new suspended state: false\n", false))
        assertTrue(PmOutput.succeeded(0, "", true))
    }

    @Test fun pmFailureParsing() {
        assertFalse(PmOutput.succeeded(1, "Package com.x new suspended state: true", true))
        assertFalse(PmOutput.succeeded(0, "Failure [not installed for 0]", true))
        assertFalse(PmOutput.succeeded(0, "java.lang.SecurityException: nope", true))
        assertFalse(PmOutput.succeeded(0, "Package com.x new suspended state: false", true))
        assertFalse(PmOutput.succeeded(0, "Package com.x new suspended state: true", false))
    }
}

class PmEnabledOutputTest {
    @Test fun disableAndEnableSuccess() {
        assertTrue(PmOutput.enabledSucceeded(0, "Package com.android.vending new state: disabled-user\n", false))
        assertTrue(PmOutput.enabledSucceeded(0, "Package com.android.vending new state: enabled\n", true))
    }

    @Test fun wrongStateOrErrorsFail() {
        assertFalse(PmOutput.enabledSucceeded(0, "Package x new state: enabled", false))
        assertFalse(PmOutput.enabledSucceeded(0, "Package x new state: disabled-user", true))
        assertFalse(PmOutput.enabledSucceeded(1, "Package x new state: disabled-user", false))
        assertFalse(PmOutput.enabledSucceeded(0, "Error: java.lang.IllegalArgumentException: Unknown package: x", false))
        assertFalse(PmOutput.enabledSucceeded(0, "java.lang.SecurityException: Shell cannot change component state", false))
    }
}
