package com.alvarotc.sleepnfc.core

enum class LockState { UNLOCKED, LOCKED_NFC, LOCKED_APP }

val LockState.isLocked: Boolean get() = this != LockState.UNLOCKED

/** Everything the app persists. */
data class Snapshot(
    val state: LockState = LockState.UNLOCKED,
    val blocked: Set<String> = emptySet(),
    val card: HashedSecret? = null,
    val codes: List<HashedSecret> = emptyList(),
    val hardening: Boolean = false,
    /** Set by an emergency code or a card tap; lets exactly one new card be paired. Cleared on lock. */
    val repairAllowed: Boolean = false,
    /** Packages the last lock/unlock call could not (un)suspend. Surfaced in the UI. */
    val failedPackages: List<String> = emptyList(),
)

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
