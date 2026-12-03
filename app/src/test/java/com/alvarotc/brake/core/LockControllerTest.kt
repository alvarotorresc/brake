package com.alvarotc.brake.core

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LockControllerTest {
    private lateinit var store: InMemoryStore
    private lateinit var enforcer: FakeEnforcer
    private lateinit var c: LockController
    private var codes: List<String> = emptyList()
    private var now = 0L
    private var ids = 0

    @Before
    fun setUp() {
        store = InMemoryStore()
        enforcer = FakeEnforcer()
        now = 1_000L
        ids = 0
        c = LockController(
            store, enforcer, protectedPackages = setOf("com.alvarotc.brake"),
            clock = { now }, newId = { "p${++ids}" },
        )
    }

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    /** Card paired, two apps selected. */
    private fun ready() = run {
        val r = c.pairCard(CARD) as Outcome.Success
        codes = r.value
        c.setBlocked(setOf("a.insta", "b.tiktok"))
    }

    private fun state() = store.snapshot.state

    private fun denied(o: Outcome<*>): Reason = (o as Outcome.Denied).reason

    // --- pairing ---

    @Test fun firstPairingIssuesThreeCodesAndStoresOnlyHashes() {
        val r = run { c.pairCard(CARD) } as Outcome.Success
        assertEquals(3, r.value.size)
        assertEquals(3, store.snapshot.codes.size)
        assertTrue(store.snapshot.card != null)
        assertTrue(r.value.all { Regex("[2-9A-HJKMNP-Z]{4}-[2-9A-HJKMNP-Z]{4}-[2-9A-HJKMNP-Z]{4}").matches(it) })
    }

    // --- canPair: the tag must never be written when pairing is not allowed ---

    @Test fun canPairIsAllowedWithoutCard() {
        assertTrue(run { c.canPair() } is Outcome.Success)
    }

    @Test fun canPairIsDeniedOnceACardIsPaired() {
        ready()
        assertEquals(Reason.PAIRING_NOT_ALLOWED, denied(run { c.canPair() }))
    }

    @Test fun canPairIsAllowedAfterRepairAuthorization() {
        ready()
        run { c.authorizeRepair(CARD) }
        assertTrue(run { c.canPair() } is Outcome.Success)
    }

    @Test fun canPairIsDeniedWhileLocked() {
        ready()
        run { c.tapCard(CARD) }
        assertEquals(Reason.LOCKED, denied(run { c.canPair() }))
    }

    @Test fun canPairChangesNothing() {
        ready()
        val before = store.snapshot
        run { c.canPair() }
        assertEquals(before, store.snapshot)
    }

    // --- unconfirmed codes: kept until the user says they saved them ---

    @Test fun firstPairingKeepsPlaintextCodesUntilConfirmed() {
        val r = run { c.pairCard(CARD) } as Outcome.Success
        assertEquals(r.value, store.snapshot.unconfirmedCodes)
        run { c.confirmCodes() }
        assertTrue(store.snapshot.unconfirmedCodes.isEmpty())
        assertEquals(3, store.snapshot.codes.size)
    }

    @Test fun replacementPairingKeepsNoCodes() {
        ready()
        run { c.confirmCodes() }
        run { c.authorizeRepair(CARD) }
        run { c.pairCard(OTHER_CARD) }
        assertTrue(store.snapshot.unconfirmedCodes.isEmpty())
    }

    @Test fun regeneratedCodesStayUntilConfirmed() {
        ready()
        run { c.confirmCodes() }
        val r = run { c.regenerateCodes(CARD) } as Outcome.Success
        assertEquals(r.value, store.snapshot.unconfirmedCodes)
    }

    @Test fun deniedPairingLeavesUnconfirmedCodesAlone() {
        ready()
        val kept = store.snapshot.unconfirmedCodes
        run { c.pairCard(OTHER_CARD) }
        assertEquals(kept, store.snapshot.unconfirmedCodes)
    }

    @Test fun pairingRejectsShortSecret() {
        assertEquals(Reason.INVALID_SECRET, denied(run { c.pairCard(ByteArray(4)) }))
    }

    @Test fun secondPairingWithoutAuthorizationDenied() {
        ready()
        assertEquals(Reason.PAIRING_NOT_ALLOWED, denied(run { c.pairCard(OTHER_CARD) }))
    }

    @Test fun pairingNewCardInvalidatesOldSecret() {
        ready()
        run { c.authorizeRepair(CARD) }
        val r = run { c.pairCard(OTHER_CARD) } as Outcome.Success
        assertTrue(r.value.isEmpty())
        assertEquals(Reason.WRONG_CARD, denied(run { c.tapCard(CARD) }))
        assertEquals(LockState.LOCKED_NFC, (run { c.tapCard(OTHER_CARD) } as Outcome.Success).value)
    }

    @Test fun repairAuthorizationIsSingleUse() {
        ready()
        run { c.authorizeRepair(CARD) }
        run { c.pairCard(OTHER_CARD) }
        assertEquals(Reason.PAIRING_NOT_ALLOWED, denied(run { c.pairCard(CARD) }))
    }

    @Test fun authorizeRepairNeedsCorrectCard() {
        ready()
        assertEquals(Reason.WRONG_CARD, denied(run { c.authorizeRepair(OTHER_CARD) }))
        assertFalse(store.snapshot.repairAllowed)
    }

    @Test fun lostCardFlowEmergencyCodeAllowsPairingNewCard() {
        ready()
        run { c.tapCard(CARD) }
        assertEquals(LockState.LOCKED_NFC, state())
        assertTrue(run { c.unlockWithCode(codes[0]) } is Outcome.Success)
        assertEquals(LockState.UNLOCKED, state())
        assertTrue(run { c.pairCard(OTHER_CARD) } is Outcome.Success)
        assertEquals(Reason.WRONG_CARD, denied(run { c.tapCard(CARD) }))
        assertTrue(run { c.tapCard(OTHER_CARD) } is Outcome.Success)
    }

    @Test fun pairingWhileLockedDenied() {
        ready()
        run { c.lockFromApp() }
        assertEquals(Reason.LOCKED, denied(run { c.pairCard(OTHER_CARD) }))
    }

    // --- transitions ---

    @Test fun cardTapLocksViaNfcThenUnlocks() {
        ready()
        assertEquals(LockState.LOCKED_NFC, (run { c.tapCard(CARD) } as Outcome.Success).value)
        assertEquals(LockState.LOCKED_NFC, state())
        assertEquals(LockState.UNLOCKED, (run { c.tapCard(CARD) } as Outcome.Success).value)
    }

    @Test fun wrongCardChangesNothing() {
        ready()
        assertEquals(Reason.WRONG_CARD, denied(run { c.tapCard(OTHER_CARD) }))
        assertEquals(LockState.UNLOCKED, state())
        run { c.tapCard(CARD) }
        assertEquals(Reason.WRONG_CARD, denied(run { c.tapCard(OTHER_CARD) }))
        assertEquals(LockState.LOCKED_NFC, state())
    }

    @Test fun tapWithoutPairedCardDenied() {
        assertEquals(Reason.NO_CARD, denied(run { c.tapCard(CARD) }))
    }

    @Test fun appLockThenAppUnlock() {
        ready()
        assertEquals(LockState.LOCKED_APP, (run { c.lockFromApp() } as Outcome.Success).value)
        assertEquals(LockState.UNLOCKED, (run { c.unlockFromApp() } as Outcome.Success).value)
    }

    @Test fun appLockUnlockableByCard() {
        ready()
        run { c.lockFromApp() }
        assertEquals(LockState.UNLOCKED, (run { c.tapCard(CARD) } as Outcome.Success).value)
    }

    @Test fun nfcLockCannotBeUnlockedFromApp() {
        ready()
        run { c.tapCard(CARD) }
        assertEquals(Reason.NEEDS_CARD_OR_CODE, denied(run { c.unlockFromApp() }))
        assertEquals(LockState.LOCKED_NFC, state())
    }

    @Test fun appLockRequestNeverDowngradesNfcLock() {
        ready()
        run { c.tapCard(CARD) }
        assertEquals(LockState.LOCKED_NFC, (run { c.lockFromApp() } as Outcome.Success).value)
        assertEquals(LockState.LOCKED_NFC, state())
        assertEquals(Reason.NEEDS_CARD_OR_CODE, denied(run { c.unlockFromApp() }))
    }

    @Test fun unlockFromAppWhenUnlockedDenied() {
        ready()
        assertEquals(Reason.NOT_LOCKED, denied(run { c.unlockFromApp() }))
    }

    @Test fun lockNeedsNonEmptyList() {
        run { c.pairCard(CARD) }
        assertEquals(Reason.EMPTY_LIST, denied(run { c.lockFromApp() }))
        assertEquals(Reason.EMPTY_LIST, denied(run { c.tapCard(CARD) }))
        assertEquals(LockState.UNLOCKED, state())
    }

    @Test fun appLockWorksWithoutPairedCard() {
        run { c.setBlocked(setOf("a.insta")) }
        assertEquals(LockState.LOCKED_APP, (run { c.lockFromApp() } as Outcome.Success).value)
        assertEquals(setOf("a.insta"), enforcer.suspended)
        assertEquals(LockState.UNLOCKED, (run { c.unlockFromApp() } as Outcome.Success).value)
        assertTrue(enforcer.suspended.isEmpty())
    }

    @Test fun appLockWithoutCardStillNeedsNonEmptyList() {
        assertEquals(Reason.EMPTY_LIST, denied(run { c.lockFromApp() }))
    }

    @Test fun nfcPathsStillNeedPairedCard() {
        run { c.setBlocked(setOf("a.insta")) }
        assertEquals(Reason.NO_CARD, denied(run { c.tapCard(CARD) }))
        assertEquals(LockState.UNLOCKED, state())
    }

    // --- emergency codes ---

    @Test fun codeUnlocksNfcLockAndIsConsumed() {
        ready()
        run { c.tapCard(CARD) }
        assertTrue(run { c.unlockWithCode(codes[0]) } is Outcome.Success)
        assertEquals(LockState.UNLOCKED, state())
        assertEquals(2, store.snapshot.codes.size)
        run { c.lockFromApp() }
        assertEquals(Reason.WRONG_CODE, denied(run { c.unlockWithCode(codes[0]) }))
        assertEquals(LockState.LOCKED_APP, state())
    }

    @Test fun codeUnlocksAppLock() {
        ready()
        run { c.lockFromApp() }
        assertTrue(run { c.unlockWithCode(codes[1]) } is Outcome.Success)
        assertEquals(LockState.UNLOCKED, state())
    }

    @Test fun codeFormattingIsForgiving() {
        ready()
        run { c.lockFromApp() }
        assertTrue(run { c.unlockWithCode(codes[2].lowercase().replace("-", " ")) } is Outcome.Success)
    }

    @Test fun threeCodesWorkOnceEachAndFourthFails() {
        ready()
        for (code in codes) {
            run { c.lockFromApp() }
            assertTrue(run { c.unlockWithCode(code) } is Outcome.Success)
        }
        assertTrue(store.snapshot.codes.isEmpty())
        run { c.lockFromApp() }
        assertEquals(Reason.WRONG_CODE, denied(run { c.unlockWithCode(codes[0]) }))
    }

    @Test fun wrongCodeChangesNothing() {
        ready()
        run { c.tapCard(CARD) }
        assertEquals(Reason.WRONG_CODE, denied(run { c.unlockWithCode("AAAA-AAAA-AAAA") }))
        assertEquals(LockState.LOCKED_NFC, state())
        assertEquals(3, store.snapshot.codes.size)
    }

    @Test fun regenerateInvalidatesOldCodes() {
        ready()
        val old = codes
        val fresh = (run { c.regenerateCodes(CARD) } as Outcome.Success).value
        assertEquals(3, fresh.size)
        assertTrue(fresh.intersect(old.toSet()).isEmpty())
        run { c.lockFromApp() }
        assertEquals(Reason.WRONG_CODE, denied(run { c.unlockWithCode(old[0]) }))
        assertTrue(run { c.unlockWithCode(fresh[0]) } is Outcome.Success)
    }

    @Test fun regenerateRequiresCard() {
        ready()
        assertEquals(Reason.WRONG_CARD, denied(run { c.regenerateCodes(OTHER_CARD) }))
        assertEquals(3, store.snapshot.codes.size)
    }

    @Test fun regenerateWorksWhileLockedWithCard() {
        ready()
        run { c.tapCard(CARD) }
        assertTrue(run { c.regenerateCodes(CARD) } is Outcome.Success)
        assertEquals(LockState.LOCKED_NFC, state())
    }

    // --- list / hardening ---

    @Test fun listEditAllowedWhenUnlocked() {
        ready()
        assertTrue(run { c.setBlocked(setOf("x")) } is Outcome.Success)
        assertEquals(setOf("x"), store.snapshot.blocked)
    }

    @Test fun listEditBlockedWhileLocked() {
        ready()
        run { c.lockFromApp() }
        assertEquals(Reason.LOCKED, denied(run { c.setBlocked(setOf("x")) }))
        run { c.unlockFromApp() }
        run { c.tapCard(CARD) }
        assertEquals(Reason.LOCKED, denied(run { c.setBlocked(emptySet()) }))
        assertEquals(setOf("a.insta", "b.tiktok"), store.snapshot.blocked)
    }

    @Test fun ownPackageCannotBeBlocked() {
        assertEquals(Reason.PROTECTED_PACKAGE, denied(run { c.setBlocked(setOf("com.alvarotc.brake")) }))
    }

    @Test fun hardeningToggleOnlyWhenUnlocked() {
        ready()
        assertTrue(run { c.setHardening(true) } is Outcome.Success)
        assertTrue(enforcer.hardeningOn)
        assertTrue(store.snapshot.hardening)
        run { c.lockFromApp() }
        assertEquals(Reason.LOCKED, denied(run { c.setHardening(false) }))
        assertTrue(enforcer.hardeningOn)
        run { c.unlockFromApp() }
        run { c.setHardening(false) }
        assertFalse(enforcer.hardeningOn)
    }

    @Test fun hardeningIsOffByDefault() {
        assertFalse(store.snapshot.hardening)
    }

    // --- uninstall gating ---

    @Test fun removeOwnerNeedsUnlockedAndCard() {
        ready()
        assertEquals(Reason.WRONG_CARD, denied(run { c.removeDeviceOwner(OTHER_CARD) }))
        assertFalse(enforcer.released)
        run { c.lockFromApp() }
        assertEquals(Reason.NOT_UNLOCKED, denied(run { c.removeDeviceOwner(CARD) }))
        assertFalse(enforcer.released)
        run { c.unlockFromApp() }
        assertTrue(run { c.removeDeviceOwner(CARD) } is Outcome.Success)
        assertTrue(enforcer.released)
        assertEquals(Snapshot(), store.snapshot)
    }

    @Test fun removeOwnerWithNoCardDenied() {
        assertEquals(Reason.NO_CARD, denied(run { c.removeDeviceOwner(CARD) }))
        assertFalse(enforcer.released)
    }

    // --- enforcement ---

    @Test fun lockAndUnlockCallEnforcer() {
        ready()
        run { c.lockFromApp() }
        assertEquals(setOf("a.insta", "b.tiktok"), enforcer.suspended)
        assertTrue(enforcer.installBlocked)
        run { c.unlockFromApp() }
        assertTrue(enforcer.suspended.isEmpty())
        assertFalse(enforcer.installBlocked)
    }

    @Test fun failedToSuspendListIsSurfaced() {
        ready()
        enforcer.failing = setOf("b.tiktok")
        val r = run { c.lockFromApp() } as Outcome.Success
        assertEquals(listOf("b.tiktok"), r.failedPackages)
        assertEquals(listOf("b.tiktok"), store.snapshot.failedPackages)
        assertEquals(LockState.LOCKED_APP, state())
        enforcer.failing = emptySet()
        val u = run { c.unlockFromApp() } as Outcome.Success
        assertTrue(u.failedPackages.isEmpty())
        assertTrue(store.snapshot.failedPackages.isEmpty())
    }

    @Test fun failedUnsuspendIsSurfacedToo() {
        ready()
        run { c.lockFromApp() }
        enforcer.failing = setOf("a.insta")
        val u = run { c.unlockFromApp() } as Outcome.Success
        assertEquals(listOf("a.insta"), u.failedPackages)
        assertEquals(listOf("a.insta"), store.snapshot.failedPackages)
    }

    @Test fun unlockThatChangesNothingStaysLockedSoTheCardCanRetry() {
        ready()
        run { c.tapCard(CARD) }
        enforcer.failing = setOf("a.insta", "b.tiktok")
        assertEquals(Outcome.Denied(Reason.UNLOCK_FAILED), run { c.tapCard(CARD) })
        assertEquals(LockState.LOCKED_NFC, state())
        assertEquals(listOf("a.insta", "b.tiktok"), store.snapshot.failedPackages)
        enforcer.failing = emptySet()
        assertEquals(LockState.UNLOCKED, (run { c.tapCard(CARD) } as Outcome.Success).value)
        assertTrue(enforcer.suspended.isEmpty())
        assertTrue(store.snapshot.failedPackages.isEmpty())
    }

    @Test fun appUnlockThatChangesNothingStaysLocked() {
        ready()
        run { c.lockFromApp() }
        enforcer.failing = setOf("a.insta", "b.tiktok")
        assertEquals(Outcome.Denied(Reason.UNLOCK_FAILED), run { c.unlockFromApp() })
        assertEquals(LockState.LOCKED_APP, state())
    }

    @Test fun emergencyCodeIsKeptWhenTheUnlockChangesNothing() {
        ready()
        run { c.tapCard(CARD) }
        enforcer.failing = setOf("a.insta", "b.tiktok")
        assertEquals(Outcome.Denied(Reason.UNLOCK_FAILED), run { c.unlockWithCode(codes[0]) })
        assertEquals(LockState.LOCKED_NFC, state())
        assertEquals(EmergencyCodes.COUNT, store.snapshot.codes.size)
        assertFalse(store.snapshot.repairAllowed)
        enforcer.failing = emptySet()
        assertEquals(LockState.UNLOCKED, (run { c.unlockWithCode(codes[0]) } as Outcome.Success).value)
    }

    @Test fun enforcementExceptionLeavesStateUntouched() {
        ready()
        enforcer.throwOnLock = true
        try {
            run { c.lockFromApp() }
            throw AssertionError("expected exception")
        } catch (e: SecurityException) {
            // expected
        }
        assertEquals(LockState.UNLOCKED, state())
    }

    @Test fun reapplyRestoresLockedStateAndHardening() {
        ready()
        run { c.setHardening(true) }
        run { c.tapCard(CARD) }
        enforcer.suspended = emptySet()
        enforcer.installBlocked = false
        enforcer.hardeningOn = false
        run { c.reapply() }
        assertEquals(setOf("a.insta", "b.tiktok"), enforcer.suspended)
        assertTrue(enforcer.installBlocked)
        assertTrue(enforcer.hardeningOn)
        assertEquals(LockState.LOCKED_NFC, state())
    }

    @Test fun lockClearsRepairAuthorization() {
        ready()
        run { c.authorizeRepair(CARD) }
        run { c.lockFromApp() }
        assertFalse(store.snapshot.repairAllowed)
    }

    // --- sessions ---

    @Test fun cardUnlockRecordsACardSession() {
        ready()
        now = 5_000L
        run { c.tapCard(CARD) }
        now = 9_000L
        run { c.tapCard(CARD) }
        assertEquals(listOf(LockSession(5_000L, 9_000L, LockVia.CARD, DEFAULT_PROFILE_NAME)), store.snapshot.sessions)
    }

    @Test fun appUnlockRecordsAnAppSessionWithTheLockedProfileName() {
        ready()
        val id = (run { c.createProfile("Night") } as Outcome.Success).value
        run { c.setProfileApps(id, setOf("c.x")) }
        now = 2_000L
        run { c.lockFromApp(id) }
        now = 4_000L
        run { c.unlockFromApp() }
        assertEquals(listOf(LockSession(2_000L, 4_000L, LockVia.APP, "Night")), store.snapshot.sessions)
    }

    @Test fun emergencyCodeUnlockRecordsASessionVia() {
        ready()
        now = 2_000L
        run { c.tapCard(CARD) }
        now = 3_000L
        run { c.unlockWithCode(codes[0]) }
        assertEquals(listOf(LockSession(2_000L, 3_000L, LockVia.CARD, DEFAULT_PROFILE_NAME)), store.snapshot.sessions)
    }

    @Test fun codeWhileUnlockedRecordsNothing() {
        ready()
        run { c.unlockWithCode(codes[0]) }
        assertTrue(store.snapshot.sessions.isEmpty())
    }

    @Test fun partialUnlockStillRecordsASession() {
        ready()
        run { c.lockFromApp() }
        enforcer.failing = setOf("a.insta")
        now = 7_000L
        run { c.unlockFromApp() }
        assertEquals(1, store.snapshot.sessions.size)
    }

    @Test fun refusedUnlockRecordsNothing() {
        ready()
        run { c.tapCard(CARD) }
        enforcer.failing = setOf("a.insta", "b.tiktok")
        run { c.tapCard(CARD) }
        run { c.unlockWithCode(codes[0]) }
        assertTrue(store.snapshot.sessions.isEmpty())
    }

    @Test fun legacyLockWithoutTimestampRecordsNothing() {
        ready()
        run { c.lockFromApp() }
        store.snapshot = store.snapshot.copy(lockedAtMillis = null)
        run { c.unlockFromApp() }
        assertTrue(store.snapshot.sessions.isEmpty())
    }

    @Test fun sessionsAccumulateWithoutCap() {
        ready()
        val total = 205
        repeat(total) { i ->
            now = i * 10L
            run { c.lockFromApp() }
            now = i * 10L + 5
            run { c.unlockFromApp() }
        }
        val list = store.snapshot.sessions
        assertEquals(total, list.size)
        assertEquals(0L, list.first().startMillis)
        assertEquals((total - 1) * 10L, list.last().startMillis)
    }
}
