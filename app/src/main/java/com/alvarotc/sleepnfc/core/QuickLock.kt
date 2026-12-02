package com.alvarotc.sleepnfc.core

import java.time.ZoneId

/** What a tap on a quick-lock surface (tile or widget button) does. */
enum class QuickAction { LOCK, UNLOCK, OPEN_APP }

data class TileModel(val active: Boolean, val subtitle: String, val action: QuickAction)

/** What the home-screen widget shows. [button] is null when only the card can act. */
data class WidgetModel(
    val locked: Boolean,
    val title: String,
    val profile: String,
    /** Epoch millis the chronometer counts from; null hides it. */
    val timerStartMillis: Long?,
    val hint: String?,
    val button: QuickAction?,
    val buttonLabel: String?,
)

/** Pure decisions for the Quick Settings tile and the widget. Android calls live elsewhere. */
object QuickLock {
    private fun label(state: LockState) = when (state) {
        LockState.UNLOCKED -> "Unlocked"
        LockState.LOCKED_APP -> "Locked from app"
        LockState.LOCKED_NFC -> "Locked by card"
    }

    /** End of a timed or scheduled app lock that is still running; the app button cannot end it, so neither can a tap here. */
    fun timedEnd(state: LockState, endsAtMillis: Long?, nowMillis: Long): Long? =
        endsAtMillis?.takeIf { state == LockState.LOCKED_APP && it > nowMillis }

    fun tile(
        state: LockState,
        endsAtMillis: Long? = null,
        nowMillis: Long = 0L,
        zone: ZoneId = ZoneId.systemDefault(),
    ): TileModel {
        val end = timedEnd(state, endsAtMillis, nowMillis)
        return TileModel(
            active = state.isLocked,
            subtitle = if (end != null) "Until ${StatsFormat.until(end, nowMillis, zone)}" else label(state),
            action = when {
                end != null -> QuickAction.OPEN_APP
                state == LockState.UNLOCKED -> QuickAction.LOCK
                state == LockState.LOCKED_APP -> QuickAction.UNLOCK
                else -> QuickAction.OPEN_APP
            },
        )
    }

    fun widget(s: Snapshot, nowMillis: Long = 0L, zone: ZoneId = ZoneId.systemDefault()): WidgetModel = when (s.state) {
        LockState.UNLOCKED -> WidgetModel(
            locked = false,
            title = label(s.state),
            profile = s.defaultProfile.name,
            timerStartMillis = null,
            hint = null,
            button = QuickAction.LOCK,
            buttonLabel = "Lock now",
        )
        LockState.LOCKED_APP -> {
            val end = timedEnd(s.state, s.lockEndsAtMillis, nowMillis)
            if (end != null) {
                lockedWidget(s, hint = "Until ${StatsFormat.until(end, nowMillis, zone)}", button = null, buttonLabel = null, title = "Timed lock")
            } else {
                lockedWidget(s, hint = null, button = QuickAction.UNLOCK, buttonLabel = "Unlock")
            }
        }
        LockState.LOCKED_NFC -> lockedWidget(s, hint = "Tap your card to unlock", button = null, buttonLabel = null)
    }

    private fun lockedWidget(
        s: Snapshot, hint: String?, button: QuickAction?, buttonLabel: String?, title: String = label(s.state),
    ) = WidgetModel(
        locked = true,
        title = title,
        profile = s.activeProfile.name,
        timerStartMillis = s.lockedAtMillis,
        hint = hint,
        button = button,
        buttonLabel = buttonLabel,
    )

    /** Base for Chronometer (SystemClock.elapsedRealtime timeline) so it reads the time since [startMillis]. */
    fun chronometerBase(startMillis: Long, nowMillis: Long, elapsedRealtime: Long): Long =
        elapsedRealtime - (nowMillis - startMillis).coerceAtLeast(0L)

    /** Text for a toast after a lock/unlock request; null when it went through cleanly. */
    fun message(outcome: Outcome<LockState>): String? = when (outcome) {
        is Outcome.Success -> {
            val n = outcome.failedPackages.size
            val apps = if (n == 1) "1 app" else "$n apps"
            when {
                n == 0 -> null
                outcome.value == LockState.UNLOCKED -> "Unlocked, but $apps could not be restored."
                else -> "Locked, but $apps could not be paused."
            }
        }
        is Outcome.NeedsConfirmation -> "Only your card can end this lock early."
        is Outcome.Denied -> when (outcome.reason) {
            Reason.TIMED_LOCK -> "This lock ends on its own. Open the app to see when."
            Reason.EMPTY_LIST -> "Pick apps to block first."
            Reason.NEEDS_CARD_OR_CODE -> "Locked by card. Tap your card to unlock."
            Reason.UNLOCK_FAILED -> "Could not unlock. Still locked, try again."
            Reason.UNKNOWN_PROFILE -> "That profile no longer exists."
            else -> "Nothing changed."
        }
    }

    /** Text for an exception thrown by a lock/unlock request; the state was not touched. */
    fun failure(e: Exception): String =
        if (e is EnforcerUnavailableException) e.message ?: "Not available." else "Something went wrong. Nothing changed."
}
