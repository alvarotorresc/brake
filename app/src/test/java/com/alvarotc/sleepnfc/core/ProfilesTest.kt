package com.alvarotc.sleepnfc.core

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ProfilesTest {
    private lateinit var store: InMemoryStore
    private lateinit var enforcer: FakeEnforcer
    private lateinit var c: LockController
    private var now = 5_000L
    private var ids = 0

    @Before fun setUp() {
        store = InMemoryStore()
        enforcer = FakeEnforcer()
        now = 5_000L
        ids = 0
        c = LockController(store, enforcer, setOf("com.alvarotc.sleepnfc"), clock = { now }, newId = { "p${++ids}" })
    }

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }
    private fun denied(o: Outcome<*>) = (o as Outcome.Denied).reason
    private fun snap() = store.snapshot

    /** Card paired, Default = {a, b}, Work = {c}. */
    private fun ready(): String {
        run { c.pairCard(CARD) }
        run { c.setBlocked(setOf("a", "b")) }
        val id = (run { c.createProfile("Work") } as Outcome.Success).value
        run { c.setProfileApps(id, setOf("c")) }
        return id
    }

    // --- migration ---

    @Test fun legacyListBecomesDefaultProfile() {
        val p = ProfileCodec.migrate(setOf("x", "y"), null)
        assertEquals(listOf(Profile(DEFAULT_PROFILE_ID, "Default", setOf("x", "y"))), p)
    }

    @Test fun storedProfilesWinOverLegacy() {
        val stored = ProfileCodec.encode(listOf(Profile("1", "Work", setOf("a")), Profile("2", "Night", emptySet())))
        val p = ProfileCodec.migrate(setOf("old"), stored)
        assertEquals(listOf("Work", "Night"), p.map { it.name })
        assertEquals(setOf("a"), p[0].apps)
    }

    @Test fun emptyEverythingStillGivesOneProfile() {
        assertEquals(1, ProfileCodec.migrate(emptySet(), "").size)
    }

    @Test fun codecRoundTrips() {
        val list = listOf(Profile("1", "Deep work", setOf("a.b", "c.d")), Profile("2", "Night", emptySet()))
        assertEquals(list, ProfileCodec.decode(ProfileCodec.encode(list)))
    }

    @Test fun codecRoundTripsTheGuardFields() {
        val list = listOf(
            Profile(
                "1", "Work", setOf("a.b"), Schedule(setOf(java.time.DayOfWeek.MONDAY), 60, 120),
                pauseAllowed = true, sections = setOf(Section.INSTAGRAM_REELS, Section.YOUTUBE_SHORTS), domains = setOf("x.com", "y.org"),
            ),
            Profile("2", "Bare", pauseAllowed = true),
            Profile("3", "Web", domains = setOf("z.net")),
        )
        assertEquals(list, ProfileCodec.decode(ProfileCodec.encode(list)))
    }

    @Test fun legacyRecordsDecodeUnchanged() {
        val f = "\u001f"
        val three = "1${f}Work${f}a.b,c.d"
        val four = "2${f}Night${f}x${f}${ScheduleCodec.encode(Schedule(setOf(java.time.DayOfWeek.FRIDAY), 0, 60))}"
        val p = ProfileCodec.decode("$three\u001e$four")
        assertEquals(Profile("1", "Work", setOf("a.b", "c.d")), p[0])
        assertEquals(Profile("2", "Night", setOf("x"), Schedule(setOf(java.time.DayOfWeek.FRIDAY), 0, 60)), p[1])
    }

    @Test fun profilesWithoutGuardFieldsStillEncodeAsBefore() {
        val f = "\u001f"
        assertEquals("1${f}Work${f}a", ProfileCodec.encode(listOf(Profile("1", "Work", setOf("a")))))
    }

    @Test fun unknownTagsAndSectionsAreIgnored() {
        val f = "\u001f"
        val rec = "1${f}Work${f}a${f}${f}future=zz${f}sec=NOPE,YOUTUBE_SHORTS${f}pause=1${f}garbage${f}dom=a.com,,b.com"
        assertEquals(
            Profile("1", "Work", setOf("a"), null, true, setOf(Section.YOUTUBE_SHORTS), setOf("a.com", "b.com")),
            ProfileCodec.decode(rec).single(),
        )
    }

    @Test fun domainsWithSeparatorsAreNotStored() {
        val list = listOf(Profile("1", "Work", domains = setOf("ok.com", "bad,com", "bad\u001fcom", " ")))
        assertEquals(setOf("ok.com"), ProfileCodec.decode(ProfileCodec.encode(list)).single().domains)
    }

    // --- rules ---

    @Test fun namesAreCleanedValidatedAndUnique() {
        assertEquals(Reason.INVALID_NAME, denied(run { c.createProfile("   ") }))
        assertEquals(Reason.NAME_TAKEN, denied(run { c.createProfile("default") }))
        run { c.createProfile("  Deep   work ") }
        assertEquals("Deep work", snap().profiles.last().name)
        assertEquals(ProfileRules.MAX_NAME, ProfileRules.cleanName("x".repeat(60)).length)
    }

    @Test fun renameKeepsAppsAndAllowsSameNameForItself() {
        val id = ready()
        assertTrue(run { c.renameProfile(id, "work") } is Outcome.Success)
        assertEquals("work", snap().profile(id)!!.name)
        assertEquals(setOf("c"), snap().profile(id)!!.apps)
        assertEquals(Reason.NAME_TAKEN, denied(run { c.renameProfile(id, "Default") }))
    }

    @Test fun cannotDeleteTheLastProfile() {
        assertEquals(Reason.LAST_PROFILE, denied(run { c.deleteProfile(DEFAULT_PROFILE_ID) }))
        assertEquals(1, snap().profiles.size)
    }

    @Test fun deletingTheDefaultHandsTheRoleOver() {
        val id = ready()
        run { c.deleteProfile(DEFAULT_PROFILE_ID) }
        assertEquals(id, snap().defaultProfileId)
        assertNull(snap().profile(DEFAULT_PROFILE_ID))
    }

    @Test fun defaultCanBeChangedAndUnknownIdsAreRefused() {
        val id = ready()
        run { c.setDefaultProfile(id) }
        assertEquals(id, snap().defaultProfileId)
        assertEquals(Reason.UNKNOWN_PROFILE, denied(run { c.setDefaultProfile("nope") }))
        assertEquals(Reason.UNKNOWN_PROFILE, denied(run { c.setProfileApps("nope", setOf("a")) }))
    }

    @Test fun protectedPackageRefusedInProfiles() {
        val id = ready()
        assertEquals(Reason.PROTECTED_PACKAGE, denied(run { c.setProfileApps(id, setOf("com.alvarotc.sleepnfc")) }))
    }

    @Test fun nothingEditableWhileLocked() {
        val id = ready()
        run { c.lockFromApp(id) }
        assertEquals(Reason.LOCKED, denied(run { c.createProfile("New") }))
        assertEquals(Reason.LOCKED, denied(run { c.renameProfile(id, "X") }))
        assertEquals(Reason.LOCKED, denied(run { c.deleteProfile(id) }))
        assertEquals(Reason.LOCKED, denied(run { c.setDefaultProfile(id) }))
        assertEquals(Reason.LOCKED, denied(run { c.setProfileApps(id, setOf("z")) }))
        assertEquals(setOf("c"), snap().profile(id)!!.apps)
    }

    // --- locking ---

    @Test fun appLockUsesTheChosenProfile() {
        val id = ready()
        run { c.lockFromApp(id) }
        assertEquals(setOf("c"), enforcer.suspended)
        assertEquals(id, snap().lockedProfileId)
        assertEquals(setOf("c"), snap().blocked)
    }

    @Test fun appLockWithoutChoiceUsesDefault() {
        ready()
        run { c.lockFromApp() }
        assertEquals(setOf("a", "b"), enforcer.suspended)
    }

    @Test fun cardLockAlwaysUsesTheDefaultProfile() {
        val id = ready()
        run { c.setDefaultProfile(id) }
        run { c.tapCard(CARD) }
        assertEquals(LockState.LOCKED_NFC, snap().state)
        assertEquals(setOf("c"), enforcer.suspended)
        assertEquals(id, snap().lockedProfileId)
    }

    @Test fun unknownProfileAndEmptyProfileAreRefused() {
        ready()
        assertEquals(Reason.UNKNOWN_PROFILE, denied(run { c.lockFromApp("nope") }))
        val empty = (run { c.createProfile("Empty") } as Outcome.Success).value
        assertEquals(Reason.EMPTY_LIST, denied(run { c.lockFromApp(empty) }))
        assertEquals(LockState.UNLOCKED, snap().state)
    }

    @Test fun unlockRestoresExactlyWhatWasSuspended() {
        val id = ready()
        run { c.lockFromApp(id) }
        assertEquals(setOf("c"), snap().suspended)
        run { c.unlockFromApp() }
        assertTrue(enforcer.suspended.isEmpty())
        assertTrue(snap().suspended.isEmpty())
        assertNull(snap().lockedProfileId)
    }

    @Test fun failedUnsuspendIsRememberedAndRetriedOnNextUnlock() {
        ready()
        run { c.lockFromApp() }
        enforcer.failing = setOf("a")
        run { c.unlockFromApp() }
        assertEquals(setOf("a"), snap().suspended)
        enforcer.failing = emptySet()
        run { c.lockFromApp() }
        run { c.unlockFromApp() }
        assertTrue(enforcer.suspended.isEmpty())
    }

    @Test fun lockSavedBeforeSuspendedSetExistedStillUnlocks() {
        store.snapshot = Snapshot(
            state = LockState.LOCKED_APP,
            profiles = listOf(Profile(DEFAULT_PROFILE_ID, "Default", setOf("a"))),
        )
        enforcer.suspended = setOf("a")
        run { c.unlockFromApp() }
        assertTrue(enforcer.suspended.isEmpty())
    }

    // --- lock start time ---

    @Test fun lockRecordsStartTimeForBothKinds() {
        ready()
        now = 7_000L
        run { c.lockFromApp() }
        assertEquals(7_000L, snap().lockedAtMillis)
        run { c.unlockFromApp() }
        now = 9_000L
        run { c.tapCard(CARD) }
        assertEquals(9_000L, snap().lockedAtMillis)
    }

    @Test fun refusedAppLockKeepsTheNfcLockTime() {
        ready()
        now = 7_000L
        run { c.tapCard(CARD) }
        now = 8_000L
        run { c.lockFromApp() }
        assertEquals(LockState.LOCKED_NFC, snap().state)
        assertEquals(7_000L, snap().lockedAtMillis)
    }

    @Test fun repeatedAppLockDoesNotRestartTheClock() {
        ready()
        now = 7_000L
        run { c.lockFromApp() }
        now = 8_000L
        run { c.lockFromApp() }
        assertEquals(7_000L, snap().lockedAtMillis)
    }

    @Test fun unlockClearsTheTimeByCardAppAndCode() {
        val codes = (run { c.pairCard(CARD) } as Outcome.Success).value
        run { c.setBlocked(setOf("a")) }
        run { c.lockFromApp() }
        run { c.unlockFromApp() }
        assertNull(snap().lockedAtMillis)
        run { c.tapCard(CARD) }
        run { c.tapCard(CARD) }
        assertNull(snap().lockedAtMillis)
        run { c.tapCard(CARD) }
        run { c.unlockWithCode(codes[0]) }
        assertNull(snap().lockedAtMillis)
        assertNull(snap().lockedProfileId)
        assertTrue(enforcer.suspended.isEmpty())
    }

    @Test fun lockWithoutRecordedTimeIsAllowedToStayUntimed() {
        store.snapshot = Snapshot(state = LockState.LOCKED_APP, profiles = listOf(Profile(DEFAULT_PROFILE_ID, "Default", setOf("a"))))
        assertNull(snap().lockedAtMillis)
        assertEquals(setOf("a"), snap().blocked)
    }
}
