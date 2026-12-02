package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DndPolicyTest {
    private fun decide(
        enabled: Boolean = true,
        locked: Boolean = true,
        access: Boolean = true,
        current: DndFilter = DndFilter.OFF,
        ours: Boolean = false,
    ) = DndPolicy.decide(enabled, locked, access, current, ours)

    @Test fun turnsOnWhenLockedAndDndIsOff() {
        assertEquals(DndAction.TURN_ON, decide())
    }

    @Test fun leavesAnExistingDndAlone() {
        assertEquals(DndAction.NONE, decide(current = DndFilter.PRIORITY))
        assertEquals(DndAction.NONE, decide(current = DndFilter.OTHER))
    }

    @Test fun doesNothingWhenTheSettingIsOffOrAccessIsMissing() {
        assertEquals(DndAction.NONE, decide(enabled = false))
        assertEquals(DndAction.NONE, decide(access = false))
        assertEquals(DndAction.NONE, decide(locked = false))
    }

    @Test fun doesNotTurnOnTwiceOrFightTheUser() {
        assertEquals(DndAction.NONE, decide(current = DndFilter.PRIORITY, ours = true))
        // The user switched DND off during the lock: respect it.
        assertEquals(DndAction.NONE, decide(current = DndFilter.OFF, ours = true))
    }

    @Test fun turnsOffOnUnlockOnlyWhenOursAndStillPriority() {
        assertEquals(DndAction.TURN_OFF, decide(locked = false, current = DndFilter.PRIORITY, ours = true))
        assertEquals(DndAction.NONE, decide(locked = false, current = DndFilter.PRIORITY, ours = false))
    }

    @Test fun forgetsTheFlagWhenTheUserChangedTheFilter() {
        assertEquals(DndAction.FORGET, decide(locked = false, current = DndFilter.OFF, ours = true))
        assertEquals(DndAction.FORGET, decide(locked = false, current = DndFilter.OTHER, ours = true))
    }

    @Test fun turnsOffWhenTheSettingIsSwitchedOffDuringALock() {
        assertEquals(DndAction.TURN_OFF, decide(enabled = false, current = DndFilter.PRIORITY, ours = true))
    }

    @Test fun keepsTheFlagWhenAccessWasRevoked() {
        assertEquals(DndAction.NONE, decide(locked = false, access = false, current = DndFilter.PRIORITY, ours = true))
    }
}
