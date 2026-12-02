package com.alvarotc.brake.core

import androidx.annotation.StringRes
import com.alvarotc.brake.R

enum class MessageKind { INFO, ERROR }

/** The one optional button a toast can carry. */
enum class MessageAction(@StringRes val label: Int) {
    UNDO(R.string.msg_action_undo),
    TRY_AGAIN(R.string.msg_action_try_again),
    PAIR_CARD(R.string.msg_action_pair_key),
}

/** A transient message: shown for a moment at the bottom, never needs a tap to go away. */
data class UiMessage(val text: UiText, val kind: MessageKind = MessageKind.INFO, val action: MessageAction? = null) {
    /** 4 s; 6 s when the message carries an action or reports an error. */
    val baseDurationMillis: Long get() = if (action != null || kind == MessageKind.ERROR) 6_000L else 4_000L
}

/** How long [message] stays up, never less than what the accessibility services recommend (millis in, millis out). */
fun toastDurationMillis(message: UiMessage, recommended: (Int) -> Int): Long {
    val base = message.baseDurationMillis
    return recommended(base.toInt()).toLong().coerceAtLeast(base)
}

/** Where a persistent error is drawn, so it sits in the screen the user is looking at. */
enum class ErrorScope { HOME, CONNECTION }

/** A problem that asks for a decision. Lives inline in its screen until it is resolved. */
data class BlockingError(
    val title: UiText,
    val body: UiText,
    val scope: ErrorScope = ErrorScope.HOME,
    val retry: Boolean = false,
)

/** What the user is told about something that just happened (or was refused). */
sealed interface Notice {
    /** Floats for a moment. */
    data class Toast(val message: UiMessage) : Notice

    /** Persistent block in its screen until resolved. */
    data class Blocking(val error: BlockingError) : Notice

    /** Persistent note in Settings, Protection, until the screen is left. */
    data class ProtectionNote(val text: UiText) : Notice

    /** Error under the emergency code field. */
    data class CodeError(val text: UiText) : Notice

    /** The change is already visible on screen: say nothing. */
    data object Silent : Notice
}

/** Every successful action the view model reports. Each maps to a [Notice] in [Messages.success]. */
enum class Done {
    LIST_UPDATED, SECTIONS_UPDATED, WEBSITES_UPDATED,
    PROFILE_CREATED, PROFILE_RENAMED, PROFILE_DELETED, PROFILE_RESTORED, DEFAULT_PROFILE_SET,
    LOCKED, UNLOCKED, PAUSE_STARTED, PAUSE_ALLOWED, PAUSE_OFF,
    STRICT_SET, SCHEDULE_SAVED, SCHEDULE_REMOVED,
    HARDENING_ON, HARDENING_OFF, OWNER_REMOVED,
    CODE_ACCEPTED, CODES_REGENERATED, CARD_PAIRED, CARD_ACCEPTED, CONNECTED,
}

/** The treatment of every message of the app (design B2): toast, inline or removed. Pure, so it is testable. */
object Messages {
    private fun toast(text: UiText, kind: MessageKind = MessageKind.INFO, action: MessageAction? = null): Notice =
        Notice.Toast(UiMessage(text, kind, action))

    private fun toast(@StringRes id: Int, kind: MessageKind = MessageKind.INFO, action: MessageAction? = null): Notice =
        toast(uiText(id), kind, action)

    /** [name] is the profile involved, [durationMillis] the strict-mode length. */
    fun success(done: Done, name: String? = null, durationMillis: Long? = null): Notice = when (done) {
        Done.PROFILE_DELETED -> toast(R.string.msg_profile_deleted, action = MessageAction.UNDO)
        Done.DEFAULT_PROFILE_SET ->
            toast(if (name != null) uiText(R.string.msg_default_set_named, name) else uiText(R.string.msg_default_set))
        Done.STRICT_SET ->
            toast(if (durationMillis != null) uiText(R.string.msg_strict_set_for, StatsFormat.remaining(durationMillis)) else uiText(R.string.msg_strict_set))
        Done.SCHEDULE_SAVED -> toast(R.string.msg_schedule_saved)
        Done.SCHEDULE_REMOVED -> toast(R.string.msg_schedule_removed)
        Done.CODE_ACCEPTED -> toast(R.string.msg_code_accepted, action = MessageAction.PAIR_CARD)
        Done.OWNER_REMOVED -> Notice.ProtectionNote(uiText(R.string.msg_owner_removed))
        Done.LIST_UPDATED, Done.SECTIONS_UPDATED, Done.WEBSITES_UPDATED,
        Done.PROFILE_CREATED, Done.PROFILE_RENAMED, Done.PROFILE_RESTORED,
        Done.LOCKED, Done.UNLOCKED, Done.PAUSE_STARTED, Done.PAUSE_ALLOWED, Done.PAUSE_OFF,
        Done.HARDENING_ON, Done.HARDENING_OFF,
        Done.CODES_REGENERATED, Done.CARD_PAIRED, Done.CARD_ACCEPTED, Done.CONNECTED,
        -> Notice.Silent
    }

    /**
     * A refused request. Most reasons are already prevented inline by the screen (disabled row, field error),
     * so the toast is the safety net. [canRetry]: a "Try again" can repeat the request.
     */
    fun denied(reason: Reason, remainingMillis: Long? = null, canRetry: Boolean = false): Notice {
        fun withLeft(@StringRes plain: Int, @StringRes left: Int): UiText =
            if (remainingMillis != null) uiText(left, StatsFormat.remaining(remainingMillis)) else uiText(plain)
        return when (reason) {
            Reason.WRONG_CODE -> Notice.CodeError(uiText(R.string.msg_wrong_code))
            Reason.UNLOCK_FAILED -> Notice.Blocking(
                BlockingError(uiText(R.string.msg_unlock_failed_title), uiText(R.string.msg_unlock_failed_body), retry = canRetry),
            )
            Reason.PAUSE_RESUME_FAILED -> Notice.Blocking(
                BlockingError(uiText(R.string.msg_resume_failed_title), uiText(R.string.msg_resume_failed_body), retry = canRetry),
            )
            Reason.WRONG_CARD -> toast(R.string.msg_wrong_key, MessageKind.ERROR)
            Reason.INVALID_SECRET -> toast(R.string.msg_invalid_secret, MessageKind.ERROR)
            Reason.NO_CARD -> toast(R.string.msg_no_key)
            Reason.LOCKED -> toast(R.string.msg_locked)
            Reason.NOT_LOCKED -> toast(R.string.msg_not_locked)
            Reason.NOT_UNLOCKED -> toast(R.string.msg_not_unlocked)
            Reason.NEEDS_CARD_OR_CODE -> toast(R.string.msg_needs_key_or_code)
            Reason.EMPTY_LIST -> toast(R.string.msg_empty_list)
            Reason.PROTECTED_PACKAGE -> toast(R.string.msg_protected_package)
            Reason.PAIRING_NOT_ALLOWED -> toast(R.string.msg_pairing_not_allowed)
            Reason.UNKNOWN_PROFILE -> toast(R.string.msg_unknown_profile)
            Reason.INVALID_NAME -> toast(R.string.msg_invalid_name)
            Reason.NAME_TAKEN -> toast(R.string.msg_name_taken)
            Reason.LAST_PROFILE -> toast(R.string.msg_last_profile)
            Reason.INVALID_SCHEDULE -> toast(R.string.msg_invalid_schedule)
            Reason.INVALID_DURATION -> toast(R.string.msg_invalid_duration)
            Reason.TIMED_LOCK -> toast(withLeft(R.string.msg_timed_lock, R.string.msg_timed_lock_left))
            Reason.STRICT_MODE -> toast(withLeft(R.string.msg_strict_mode, R.string.msg_strict_mode_left))
            Reason.PAUSE_NOT_ALLOWED -> toast(R.string.msg_pause_not_allowed)
            Reason.PAUSE_USED_TODAY -> toast(R.string.msg_pause_used_today)
            Reason.PAUSE_ACTIVE -> toast(R.string.msg_pause_active)
            Reason.STRICT_ACTIVE -> toast(withLeft(R.string.msg_strict_active, R.string.msg_strict_active_left))
        }
    }

    /** The text of a refusal, for a field error that sits under its input instead of floating. */
    fun reasonText(reason: Reason): UiText = when (val n = denied(reason)) {
        is Notice.Toast -> n.message.text
        is Notice.CodeError -> n.text
        is Notice.Blocking -> n.error.body
        else -> UiText.Raw("")
    }

    /**
     * The enforcement connection is down. On Home (a lock, unlock or pause) it is an inline block; from anywhere
     * else it is a toast with the retry, so it is never drawn in a screen the user is not looking at.
     */
    fun unavailable(text: UiText, canRetry: Boolean, onHome: Boolean): Notice =
        if (onHome) Notice.Blocking(BlockingError(uiText(R.string.msg_not_connected_title), text, retry = canRetry))
        else toast(text, MessageKind.ERROR, MessageAction.TRY_AGAIN.takeIf { canRetry })

    /** Unexpected exception: no technical text, nothing changed. */
    fun failure(canRetry: Boolean): Notice =
        toast(uiText(R.string.msg_failure), MessageKind.ERROR, MessageAction.TRY_AGAIN.takeIf { canRetry })

    /** Applying policies failed while opening the app: block under Settings, Connection. */
    fun policiesFailed(reason: String?): Notice = Notice.Blocking(
        BlockingError(
            uiText(R.string.msg_policies_failed_title),
            reason?.let(::uiRaw) ?: uiText(R.string.msg_try_again),
            ErrorScope.CONNECTION,
            retry = true,
        ),
    )

    val notBrakeCard: Notice = toast(R.string.msg_not_brake_key, MessageKind.ERROR)
    fun cannotWrite(result: Any): Notice = toast(uiText(R.string.msg_cannot_write, result.toString()), MessageKind.ERROR)
    fun shizukuPermission(reason: String?): Notice =
        toast(uiText(R.string.msg_shizuku_permission, reason.orEmpty()), MessageKind.ERROR)
    fun connectionFailed(text: UiText): Notice =
        Notice.Blocking(BlockingError(uiText(R.string.msg_connection_failed_title), text, ErrorScope.CONNECTION, retry = true))
}
