package com.alvarotc.brake.core

enum class MessageKind { INFO, ERROR }

/** The one optional button a toast can carry. */
enum class MessageAction(val label: String) {
    UNDO("Undo"),
    TRY_AGAIN("Try again"),
    PAIR_CARD("Pair a card"),
}

/** A transient message: shown for a moment at the bottom, never needs a tap to go away. */
data class UiMessage(val text: String, val kind: MessageKind = MessageKind.INFO, val action: MessageAction? = null) {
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
    val title: String,
    val body: String,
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
    data class ProtectionNote(val text: String) : Notice

    /** Error under the emergency code field. */
    data class CodeError(val text: String) : Notice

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
    private fun toast(text: String, kind: MessageKind = MessageKind.INFO, action: MessageAction? = null): Notice =
        Notice.Toast(UiMessage(text, kind, action))

    /** [name] is the profile involved, [durationMillis] the strict-mode length. */
    fun success(done: Done, name: String? = null, durationMillis: Long? = null): Notice = when (done) {
        Done.PROFILE_DELETED -> toast("Profile deleted", action = MessageAction.UNDO)
        Done.DEFAULT_PROFILE_SET -> toast(if (name != null) "The card now locks $name." else "The card now locks this profile.")
        Done.STRICT_SET -> toast("Strict mode is on${durationMillis?.let { " for ${StatsFormat.remaining(it)}" } ?: ""}")
        Done.SCHEDULE_SAVED -> toast("Schedule saved")
        Done.SCHEDULE_REMOVED -> toast("Schedule removed")
        Done.CODE_ACCEPTED -> toast("Code accepted. You can pair a new card now.", action = MessageAction.PAIR_CARD)
        Done.OWNER_REMOVED -> Notice.ProtectionNote("Device owner removed. You can uninstall Brake now.")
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
        fun left() = remainingMillis?.let { ", ${StatsFormat.remaining(it)} left" } ?: ""
        return when (reason) {
            Reason.WRONG_CODE -> Notice.CodeError("Invalid or already used code.")
            Reason.UNLOCK_FAILED -> Notice.Blocking(
                BlockingError("Could not unlock", "Nothing changed. Still locked, try again.", retry = canRetry),
            )
            Reason.PAUSE_RESUME_FAILED -> Notice.Blocking(
                BlockingError("Could not lock the apps again", "Retrying shortly.", retry = canRetry),
            )
            Reason.WRONG_CARD -> toast("Wrong card. Nothing changed.", MessageKind.ERROR)
            Reason.INVALID_SECRET -> toast("Could not read the card. Nothing changed.", MessageKind.ERROR)
            Reason.NO_CARD -> toast("No card paired yet.")
            Reason.LOCKED -> toast("Not possible while locked.")
            Reason.NOT_LOCKED -> toast("Not locked.")
            Reason.NOT_UNLOCKED -> toast("Only possible while unlocked.")
            Reason.NEEDS_CARD_OR_CODE -> toast("Locked via NFC: only the card or an emergency code can unlock.")
            Reason.EMPTY_LIST -> toast("Select at least one app to block first.")
            Reason.PROTECTED_PACKAGE -> toast("That app cannot be blocked.")
            Reason.PAIRING_NOT_ALLOWED -> toast("A card is already paired. Tap the current card or use an emergency code to replace it.")
            Reason.UNKNOWN_PROFILE -> toast("That profile no longer exists.")
            Reason.INVALID_NAME -> toast("Give the profile a name.")
            Reason.NAME_TAKEN -> toast("Another profile already has that name.")
            Reason.LAST_PROFILE -> toast("You need at least one profile.")
            Reason.INVALID_SCHEDULE -> toast("Pick at least one day, and an end time different from the start.")
            Reason.INVALID_DURATION -> toast("Pick a duration between 1 minute and 24 hours.")
            Reason.TIMED_LOCK -> toast("This lock ends on its own${left()}. Only your card can end it early.")
            Reason.STRICT_MODE -> toast("Strict mode is on${left()}. Emergency codes and pauses are off, your card still works.")
            Reason.PAUSE_NOT_ALLOWED -> toast("This profile doesn't allow a pause.")
            Reason.PAUSE_USED_TODAY -> toast("You already used today's pause. It resets at midnight.")
            Reason.PAUSE_ACTIVE -> toast("A pause is already running.")
            Reason.STRICT_ACTIVE -> toast("Strict mode is on${left()}. It can't be turned off early.")
        }
    }

    /** The text of a refusal, for a field error that sits under its input instead of floating. */
    fun reasonText(reason: Reason): String = when (val n = denied(reason)) {
        is Notice.Toast -> n.message.text
        is Notice.CodeError -> n.text
        is Notice.Blocking -> n.error.body
        else -> ""
    }

    /**
     * The enforcement connection is down. On Home (a lock, unlock or pause) it is an inline block; from anywhere
     * else it is a toast with the retry, so it is never drawn in a screen the user is not looking at.
     */
    fun unavailable(text: String, canRetry: Boolean, onHome: Boolean): Notice =
        if (onHome) Notice.Blocking(BlockingError("Not connected", text, retry = canRetry))
        else toast(text, MessageKind.ERROR, MessageAction.TRY_AGAIN.takeIf { canRetry })

    /** Unexpected exception: no technical text, nothing changed. */
    fun failure(canRetry: Boolean): Notice =
        toast("Something went wrong. Nothing changed.", MessageKind.ERROR, MessageAction.TRY_AGAIN.takeIf { canRetry })

    /** Applying policies failed while opening the app: block under Settings, Connection. */
    fun policiesFailed(reason: String?): Notice =
        Notice.Blocking(BlockingError("Could not apply policies", reason ?: "Try again.", ErrorScope.CONNECTION, retry = true))

    val notBrakeCard: Notice = toast("Not a Brake card (or unreadable). Nothing changed.", MessageKind.ERROR)
    fun cannotWrite(result: Any): Notice = toast("Could not write the card: $result. Nothing changed; try again.", MessageKind.ERROR)
    fun shizukuPermission(reason: String?): Notice = toast("Cannot request Shizuku permission: $reason", MessageKind.ERROR)
    fun connectionFailed(text: String): Notice =
        Notice.Blocking(BlockingError("Could not connect", text, ErrorScope.CONNECTION, retry = true))
}
