package com.alvarotc.sleepnfc.core

enum class LockState { UNLOCKED, LOCKED_NFC, LOCKED_APP }

val LockState.isLocked: Boolean get() = this != LockState.UNLOCKED

enum class LockVia { CARD, APP }

/** A finished lock: when it started and ended (epoch millis), how it started, and the profile it locked. */
data class LockSession(val startMillis: Long, val endMillis: Long, val via: LockVia, val profileName: String)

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
    /** Exactly the packages the last lock asked to suspend; unlock restores these, whatever the profiles say now. */
    val suspended: Set<String> = emptySet(),
    val card: HashedSecret? = null,
    val codes: List<HashedSecret> = emptyList(),
    val hardening: Boolean = false,
    /** Set by an emergency code or a card tap; lets exactly one new card be paired. Cleared on lock. */
    val repairAllowed: Boolean = false,
    /** Packages the last lock/unlock call could not (un)suspend. Surfaced in the UI. */
    val failedPackages: List<String> = emptyList(),
    /** Finished locks, oldest first. Capped by the controller. */
    val sessions: List<LockSession> = emptyList(),
) {
    val defaultProfile: Profile get() = profile(defaultProfileId) ?: profiles.first()

    /** The profile in force: the locked one while locked, else the default. */
    val activeProfile: Profile get() = lockedProfileId?.let(::profile) ?: defaultProfile

    /** Apps of the profile in force. */
    val blocked: Set<String> get() = activeProfile.apps

    fun profile(id: String): Profile? = profiles.firstOrNull { it.id == id }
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

    /** The unlock call changed none of the locked apps: the lock stays on so the card (or code) can retry. */
    UNLOCK_FAILED,
}

sealed interface Outcome<out T> {
    data class Success<T>(val value: T, val failedPackages: List<String> = emptyList()) : Outcome<T>
    data class Denied(val reason: Reason) : Outcome<Nothing>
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
