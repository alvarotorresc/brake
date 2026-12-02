package com.alvarotc.brake.core

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ProfileUndoTest {
    private lateinit var store: InMemoryStore
    private lateinit var c: LockController
    private var ids = 0

    @Before fun setUp() {
        store = InMemoryStore()
        ids = 0
        c = LockController(store, FakeEnforcer(), setOf("com.alvarotc.brake"), clock = { 5_000L }, newId = { "p${++ids}" })
    }

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }
    private fun snap() = store.snapshot
    private fun create(name: String, apps: Set<String> = emptySet()): String {
        val id = (run { c.createProfile(name) } as Outcome.Success).value
        run { c.setProfileApps(id, apps) }
        return id
    }

    @Test fun restoringPutsTheProfileBackWhereItWasWithItsSettings() {
        val a = create("A", setOf("x"))
        val b = create("B", setOf("y", "z"))
        val d = run { c.deletedProfile(a) }!!
        run { c.deleteProfile(a) }
        assertNull(snap().profile(a))
        assertTrue(run { c.restoreProfile(d) } is Outcome.Success)
        assertEquals(listOf(DEFAULT_PROFILE_ID, a, b), snap().profiles.map { it.id })
        assertEquals(setOf("x"), snap().profile(a)!!.apps)
    }

    @Test fun restoringTheDefaultBringsTheRoleBack() {
        val a = create("A")
        run { c.setDefaultProfile(a) }
        val d = run { c.deletedProfile(a) }!!
        run { c.deleteProfile(a) }
        assertEquals(DEFAULT_PROFILE_ID, snap().defaultProfileId)
        run { c.restoreProfile(d) }
        assertEquals(a, snap().defaultProfileId)
    }

    @Test fun restoringIsRefusedWhenTheNameWasTakenMeanwhile() {
        val a = create("A")
        val d = run { c.deletedProfile(a) }!!
        run { c.deleteProfile(a) }
        create("a")
        val r = run { c.restoreProfile(d) }
        assertEquals(Reason.NAME_TAKEN, (r as Outcome.Denied).reason)
        assertEquals(2, snap().profiles.size)
    }

    @Test fun restoringIsRefusedWhileLocked() {
        val a = create("A", setOf("x"))
        val d = run { c.deletedProfile(a) }!!
        run { c.deleteProfile(a) }
        run { c.setProfileApps(DEFAULT_PROFILE_ID, setOf("q")) }
        run { c.lockFromApp() }
        assertEquals(Reason.LOCKED, (run { c.restoreProfile(d) } as Outcome.Denied).reason)
        assertNull(snap().profile(a))
    }

    @Test fun restoringTwiceDoesNotDuplicate() {
        val a = create("A")
        val d = run { c.deletedProfile(a) }!!
        run { c.deleteProfile(a) }
        run { c.restoreProfile(d) }
        assertTrue(run { c.restoreProfile(d) } is Outcome.Denied)
        assertEquals(1, snap().profiles.count { it.id == a })
    }

    @Test fun nothingToRestoreForAnUnknownId() {
        assertNull(run { c.deletedProfile("nope") })
    }

    @Test fun nameProblemTellsWhyBeforeSubmitting() {
        create("Work")
        val s = snap()
        assertEquals(Reason.INVALID_NAME, ProfileRules.nameProblem(s, "   "))
        assertEquals(Reason.NAME_TAKEN, ProfileRules.nameProblem(s, "work"))
        assertNull(ProfileRules.nameProblem(s, "Night"))
        assertNull(ProfileRules.nameProblem(s, "work", ignoring = s.profiles.first { it.name == "Work" }.id))
    }
}
