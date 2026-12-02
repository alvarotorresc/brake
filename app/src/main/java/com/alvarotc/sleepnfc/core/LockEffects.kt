package com.alvarotc.sleepnfc.core

import java.time.ZoneId

/** Do Not Disturb as SleepNFC sees it: off, the priority-only filter it sets, or anything stricter the user chose. */
enum class DndFilter { OFF, PRIORITY, OTHER }

enum class DndAction { NONE, TURN_ON, TURN_OFF, FORGET }

/**
 * Decides what to do with Do Not Disturb for the current lock state. Meant to be called on every change,
 * so it is idempotent: it only ever undoes what SleepNFC itself turned on, and never overrides the user.
 */
object DndPolicy {
    fun decide(enabled: Boolean, locked: Boolean, accessGranted: Boolean, current: DndFilter, weTurnedItOn: Boolean): DndAction {
        if (enabled && locked) {
            return if (accessGranted && !weTurnedItOn && current == DndFilter.OFF) DndAction.TURN_ON else DndAction.NONE
        }
        if (!weTurnedItOn) return DndAction.NONE
        return when {
            current != DndFilter.PRIORITY -> DndAction.FORGET
            accessGranted -> DndAction.TURN_OFF
            else -> DndAction.NONE
        }
    }
}

/** What the ongoing "locked" notification says. */
data class LockNotice(val title: String, val text: String, val sinceMillis: Long?) {
    companion object {
        /** Null when nothing is locked. */
        fun of(s: Snapshot, nowMillis: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): LockNotice? {
            if (!s.state.isLocked) return null
            val end = s.lockEndsAtMillis?.takeIf { s.state == LockState.LOCKED_APP }
            val how = when {
                s.isPaused(nowMillis) -> "Paused until ${StatsFormat.clock(s.pauseUntilMillis!!, zone)}"
                s.state == LockState.LOCKED_NFC -> "Locked with the card"
                end != null -> "Locked until ${StatsFormat.until(end, nowMillis, zone)}"
                else -> "Locked from the app"
            }
            return LockNotice(s.activeProfile.name, how, s.lockedAtMillis)
        }
    }
}
