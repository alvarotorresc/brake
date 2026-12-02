package com.alvarotc.brake.core

import com.alvarotc.brake.R
import java.time.ZoneId

/** What a tap on a quick-lock surface (tile or widget button) does. */
enum class QuickAction { LOCK, UNLOCK, OPEN_APP }

data class TileModel(val active: Boolean, val subtitle: UiText, val action: QuickAction)

/** What the home-screen widget shows. [button] is null when only the card can act. */
data class WidgetModel(
    val locked: Boolean,
    val title: UiText,
    val profile: String,
    /** Epoch millis the chronometer counts from; null hides it. */
    val timerStartMillis: Long?,
    val hint: UiText?,
    val button: QuickAction?,
    val buttonLabel: UiText?,
)

/** Pure decisions for the Quick Settings tile and the widget. Android calls live elsewhere. */
object QuickLock {
    private fun label(state: LockState) = when (state) {
        LockState.UNLOCKED -> uiText(R.string.quick_unlocked)
        LockState.LOCKED_APP -> uiText(R.string.quick_locked_app)
        LockState.LOCKED_NFC -> uiText(R.string.quick_locked_key)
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
            subtitle = if (end != null) uiText(R.string.quick_until, StatsFormat.until(end, nowMillis, zone)) else label(state),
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
            buttonLabel = uiText(R.string.quick_lock_now),
        )
        LockState.LOCKED_APP -> {
            val end = timedEnd(s.state, s.lockEndsAtMillis, nowMillis)
            if (end != null) {
                lockedWidget(
                    s, hint = uiText(R.string.quick_until, StatsFormat.until(end, nowMillis, zone)), button = null, buttonLabel = null,
                    title = uiText(R.string.quick_timed_lock),
                )
            } else {
                lockedWidget(s, hint = null, button = QuickAction.UNLOCK, buttonLabel = uiText(R.string.quick_unlock))
            }
        }
        LockState.LOCKED_NFC -> lockedWidget(s, hint = uiText(R.string.quick_tap_key), button = null, buttonLabel = null)
    }

    private fun lockedWidget(
        s: Snapshot, hint: UiText?, button: QuickAction?, buttonLabel: UiText?, title: UiText = label(s.state),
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
    fun message(outcome: Outcome<LockState>): UiText? = when (outcome) {
        is Outcome.Success -> {
            val n = outcome.failedPackages.size
            when {
                n == 0 -> null
                outcome.value == LockState.UNLOCKED -> uiPlural(R.plurals.quick_msg_restore_failed, n, n)
                else -> uiPlural(R.plurals.quick_msg_pause_failed, n, n)
            }
        }
        is Outcome.NeedsConfirmation -> uiText(R.string.quick_msg_only_key)
        is Outcome.Denied -> when (outcome.reason) {
            Reason.TIMED_LOCK -> uiText(R.string.quick_msg_timed)
            Reason.EMPTY_LIST -> uiText(R.string.quick_msg_empty)
            Reason.NEEDS_CARD_OR_CODE -> uiText(R.string.quick_msg_key_or_code)
            Reason.UNLOCK_FAILED -> uiText(R.string.quick_msg_unlock_failed)
            Reason.UNKNOWN_PROFILE -> uiText(R.string.msg_unknown_profile)
            else -> uiText(R.string.quick_msg_nothing_changed)
        }
    }

    /** Text for an exception thrown by a lock/unlock request; the state was not touched. */
    fun failure(e: Exception): UiText =
        if (e is EnforcerUnavailableException) e.text else uiText(R.string.msg_failure)
}
