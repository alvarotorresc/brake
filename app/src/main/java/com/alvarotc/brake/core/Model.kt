package com.alvarotc.brake.core

enum class LockState { UNLOCKED, LOCKED_NFC, LOCKED_APP }

val LockState.isLocked: Boolean get() = this != LockState.UNLOCKED

enum class LockVia { CARD, APP }

/** How an app lock started. Timed and scheduled locks end by themselves; they count as APP in the history. */
enum class LockOrigin { MANUAL, DURATION, SCHEDULE }

/** A finished lock: when it started and ended (epoch millis), how it started, and the profile it locked. */
data class LockSession(val startMillis: Long, val endMillis: Long, val via: LockVia, val profileName: String)

/** In-app sections that can be blocked while the app itself stays usable. */
enum class Section { INSTAGRAM_REELS, YOUTUBE_SHORTS }

/** Everything the app persists. */
data class Snapshot(
    val state: LockState = LockState.UNLOCKED,
    val profiles: List<Profile> = listOf(Profile(DEFAULT_PROFILE_ID, DEFAULT_PROFILE_NAME)),
    /** The profile the card locks. */
    val defaultProfileId: String = DEFAULT_PROFILE_ID,
    /** Profile that was locked, set only while locked. */
    val lockedProfileId: String? = null,
    /** Epoch millis of the lock. Null when unlocked, or for a lock persisted before this was recorded. */
    val lockedAtMillis: Long? = null,
    /** When the lock ends by itself (duration or schedule). Null for a lock that stays until someone unlocks. */
    val lockEndsAtMillis: Long? = null,
    val lockOrigin: LockOrigin = LockOrigin.MANUAL,
    /** Strict mode lasts until this time: emergency codes do not unlock while it does. */
    val strictUntilMillis: Long? = null,
    /** Last time timed locks and schedules were processed; schedule starts after it and up to now still apply. */
    val lastTickMillis: Long? = null,
    /** Exactly the packages the last lock asked to suspend; unlock restores these, whatever the profiles say now. */
    val suspended: Set<String> = emptySet(),
    val card: HashedSecret? = null,
    val codes: List<HashedSecret> = emptyList(),
    /** Plaintext of freshly issued emergency codes, kept (app-private) until the user confirms they saved them. */
    val unconfirmedCodes: List<String> = emptyList(),
    val hardening: Boolean = false,
    /** Set by an emergency code or a card tap; lets exactly one new card be paired. Cleared on lock. */
    val repairAllowed: Boolean = false,
    /** Packages the last lock/unlock call could not (un)suspend. Surfaced in the UI. */
    val failedPackages: List<String> = emptyList(),
    /** Finished locks, oldest first. Capped by the controller. */
    val sessions: List<LockSession> = emptyList(),
    /** A 5-minute pause in progress ends at this time (epoch millis). */
    val pauseUntilMillis: Long? = null,
    /** ISO local date ("2026-12-02") of the last pause used: one pause per local calendar day. */
    val lastPauseDay: String? = null,
    /** Sections blocked at all times, even when unlocked. */
    val alwaysSections: Set<Section> = emptySet(),
    /** Domains blocked at all times, even when unlocked. */
    val alwaysDomains: Set<String> = emptySet(),
) {
    val defaultProfile: Profile get() = profile(defaultProfileId) ?: profiles.first()

    /** The profile in force: the locked one while locked, else the default. */
    val activeProfile: Profile get() = lockedProfileId?.let(::profile) ?: defaultProfile

    /** Apps of the profile in force. */
    val blocked: Set<String> get() = activeProfile.apps

    fun profile(id: String): Profile? = profiles.firstOrNull { it.id == id }

    /** True while a pause is running: the locked apps are open until [pauseUntilMillis]. */
    fun isPaused(nowMillis: Long): Boolean = state.isLocked && pauseUntilMillis?.let { nowMillis < it } == true
}

enum class Reason {
    WRONG_CARD,
    NO_CARD,
    WRONG_CODE,
    LOCKED,
    NOT_LOCKED,
    NOT_UNLOCKED,
    NEEDS_CARD_OR_CODE,
    EMPTY_LIST,
    PROTECTED_PACKAGE,
    PAIRING_NOT_ALLOWED,
    INVALID_SECRET,
    UNKNOWN_PROFILE,
    INVALID_NAME,
    NAME_TAKEN,
    LAST_PROFILE,
    INVALID_SCHEDULE,
    INVALID_DURATION,

    /** A timed or scheduled lock is on: the app button cannot end it. */
    TIMED_LOCK,

    /** Strict mode is on: emergency codes do not unlock. */
    STRICT_MODE,

    /** Strict mode cannot be shortened or turned off early. */
    STRICT_ACTIVE,

    /** The unlock call changed none of the locked apps: the lock stays on so the card (or code) can retry. */
    UNLOCK_FAILED,

    /** The locked profile does not allow the 5-minute pause. */
    PAUSE_NOT_ALLOWED,

    /** The one pause of the local day is already spent. */
    PAUSE_USED_TODAY,

    /** A pause is already running (or its end has not been applied yet). */
    PAUSE_ACTIVE,

    /** The pause ended but re-suspending changed nothing: the pause stays marked and the next tick retries. */
    PAUSE_RESUME_FAILED,
}

sealed interface Outcome<out T> {
    data class Success<T>(val value: T, val failedPackages: List<String> = emptyList()) : Outcome<T>
    /** [remainingMillis] is the time left on whatever refused the call (timed lock, strict mode). */
    data class Denied(val reason: Reason, val remainingMillis: Long? = null) : Outcome<Nothing>

    /** The card ends a timed lock early only after a confirmation; nothing changed yet. */
    data class NeedsConfirmation(val remainingMillis: Long, val plannedMillis: Long) : Outcome<Nothing>
}

/** Android-side enforcement, behind an interface so the state machine stays JVM-testable. */
interface Enforcer {
    /** Suspends/unsuspends [packages] and toggles DISALLOW_INSTALL_APPS. Returns packages that failed. */
    fun setLocked(locked: Boolean, packages: Set<String>): List<String>

    /** Applies or clears the D21 hardening restrictions. */
    fun setHardening(enabled: Boolean)

    /** Clears every restriction and gives up device owner. */
    fun release()
}

interface StateStore {
    suspend fun load(): Snapshot
    suspend fun save(snapshot: Snapshot)
}
