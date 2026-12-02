package com.alvarotc.sleepnfc.core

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

    fun tile(state: LockState) = TileModel(
        active = state.isLocked,
        subtitle = label(state),
        action = when (state) {
            LockState.UNLOCKED -> QuickAction.LOCK
            LockState.LOCKED_APP -> QuickAction.UNLOCK
            LockState.LOCKED_NFC -> QuickAction.OPEN_APP
        },
    )

    fun widget(s: Snapshot): WidgetModel = when (s.state) {
        LockState.UNLOCKED -> WidgetModel(
            locked = false,
            title = label(s.state),
            profile = s.defaultProfile.name,
            timerStartMillis = null,
            hint = null,
            button = QuickAction.LOCK,
            buttonLabel = "Lock now",
        )
        LockState.LOCKED_APP -> lockedWidget(s, hint = null, button = QuickAction.UNLOCK, buttonLabel = "Unlock")
        LockState.LOCKED_NFC -> lockedWidget(s, hint = "Tap your card to unlock", button = null, buttonLabel = null)
    }

    private fun lockedWidget(s: Snapshot, hint: String?, button: QuickAction?, buttonLabel: String?) = WidgetModel(
        locked = true,
        title = label(s.state),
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
        is Outcome.Denied -> when (outcome.reason) {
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
