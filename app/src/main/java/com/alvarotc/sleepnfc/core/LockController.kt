package com.alvarotc.sleepnfc.core

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The lock state machine. Every mutating call enforces first and persists second,
 * so a failed enforcement call never leaves a state that was not actually applied.
 */
class LockController(
    private val store: StateStore,
    private val enforcer: Enforcer,
    private val protectedPackages: Set<String> = emptySet(),
) {
    private val mutex = Mutex()

    suspend fun snapshot(): Snapshot = mutex.withLock { store.load() }

    /** Pairs a card with [secret]. Allowed only with no card yet, or after a recovery/authorization. */
    suspend fun pairCard(secret: ByteArray): Outcome<List<String>> = mutex.withLock {
        val s = store.load()
        if (secret.size < MIN_SECRET_SIZE) return Outcome.Denied(Reason.INVALID_SECRET)
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.card != null && !s.repairAllowed) return Outcome.Denied(Reason.PAIRING_NOT_ALLOWED)
        val firstCard = s.card == null
        val newCodes = if (firstCard) List(EmergencyCodes.COUNT) { EmergencyCodes.generate() } else emptyList()
        store.save(
            s.copy(
                card = SecretHasher.hash(secret),
                codes = if (firstCard) newCodes.map { SecretHasher.hash(EmergencyCodes.normalize(it)) } else s.codes,
                repairAllowed = false,
            ),
        )
        Outcome.Success(newCodes)
    }

    /** Tap of the current card while unlocked authorizes pairing a replacement card. */
    suspend fun authorizeRepair(cardSecret: ByteArray): Outcome<Unit> = mutex.withLock {
        val s = store.load()
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (!cardMatches(s, cardSecret)) return Outcome.Denied(cardFailure(s))
        store.save(s.copy(repairAllowed = true))
        Outcome.Success(Unit)
    }

    /** Card tap: locks (via NFC) when unlocked, unlocks when locked. */
    suspend fun tapCard(cardSecret: ByteArray): Outcome<LockState> = mutex.withLock {
        val s = store.load()
        if (!cardMatches(s, cardSecret)) return Outcome.Denied(cardFailure(s))
        if (s.state.isLocked) unlockLocked(s) else lockLocked(s, LockState.LOCKED_NFC)
    }

    /** Lock from the app button. Never downgrades LOCKED_NFC (stricter wins). */
    suspend fun lockFromApp(): Outcome<LockState> = mutex.withLock {
        val s = store.load()
        if (s.state == LockState.LOCKED_NFC) return Outcome.Success(LockState.LOCKED_NFC)
        if (s.state == LockState.LOCKED_APP) return Outcome.Success(LockState.LOCKED_APP)
        lockLocked(s, LockState.LOCKED_APP)
    }

    /** Unlock from the app button: only possible for LOCKED_APP. */
    suspend fun unlockFromApp(): Outcome<LockState> = mutex.withLock {
        val s = store.load()
        when (s.state) {
            LockState.UNLOCKED -> Outcome.Denied(Reason.NOT_LOCKED)
            LockState.LOCKED_NFC -> Outcome.Denied(Reason.NEEDS_CARD_OR_CODE)
            LockState.LOCKED_APP -> unlockLocked(s)
        }
    }

    /**
     * Emergency code: consumed on success, unlocks any lock and allows pairing a new card (lost card).
     * Valid in any state; wrong codes change nothing.
     */
    suspend fun unlockWithCode(code: String): Outcome<LockState> = mutex.withLock {
        val s = store.load()
        val input = EmergencyCodes.normalize(code)
        // No early exit: compare against every stored code.
        var matchIndex = -1
        s.codes.forEachIndexed { i, c -> if (SecretHasher.verify(input, c) && matchIndex < 0) matchIndex = i }
        if (matchIndex < 0) return Outcome.Denied(Reason.WRONG_CODE)
        val remaining = s.codes.filterIndexed { i, _ -> i != matchIndex }
        if (s.state.isLocked) {
            val failed = enforcer.setLocked(false, s.blocked)
            store.save(
                s.copy(state = LockState.UNLOCKED, codes = remaining, repairAllowed = true, failedPackages = failed),
            )
            Outcome.Success(LockState.UNLOCKED, failed)
        } else {
            store.save(s.copy(codes = remaining, repairAllowed = true))
            Outcome.Success(LockState.UNLOCKED)
        }
    }

    /** Needs the card. Invalidates all previous codes and returns the new ones (shown once). */
    suspend fun regenerateCodes(cardSecret: ByteArray): Outcome<List<String>> = mutex.withLock {
        val s = store.load()
        if (!cardMatches(s, cardSecret)) return Outcome.Denied(cardFailure(s))
        val codes = List(EmergencyCodes.COUNT) { EmergencyCodes.generate() }
        store.save(s.copy(codes = codes.map { SecretHasher.hash(EmergencyCodes.normalize(it)) }))
        Outcome.Success(codes)
    }

    /** The blocked-app list cannot be edited while locked (D15). */
    suspend fun setBlocked(packages: Set<String>): Outcome<Unit> = mutex.withLock {
        val s = store.load()
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (packages.any { it in protectedPackages }) return Outcome.Denied(Reason.PROTECTED_PACKAGE)
        store.save(s.copy(blocked = packages))
        Outcome.Success(Unit)
    }

    /** The hardening toggle can only change while unlocked. */
    suspend fun setHardening(enabled: Boolean): Outcome<Unit> = mutex.withLock {
        val s = store.load()
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        enforcer.setHardening(enabled)
        store.save(s.copy(hardening = enabled))
        Outcome.Success(Unit)
    }

    /** Remove device owner (to uninstall): only unlocked and with the card (D17). Wipes persisted state. */
    suspend fun removeDeviceOwner(cardSecret: ByteArray): Outcome<Unit> = mutex.withLock {
        val s = store.load()
        if (s.state.isLocked) return Outcome.Denied(Reason.NOT_UNLOCKED)
        if (!cardMatches(s, cardSecret)) return Outcome.Denied(cardFailure(s))
        enforcer.release()
        store.save(Snapshot())
        Outcome.Success(Unit)
    }

    /** Re-applies the stored state to the system (boot, app start). */
    suspend fun reapply(): Outcome<Unit> = mutex.withLock {
        val s = store.load()
        val failed = enforcer.setLocked(s.state.isLocked, s.blocked)
        enforcer.setHardening(s.hardening)
        store.save(s.copy(failedPackages = failed))
        Outcome.Success(Unit, failed)
    }

    private suspend fun lockLocked(s: Snapshot, target: LockState): Outcome<LockState> {
        if (target == LockState.LOCKED_NFC && s.card == null) return Outcome.Denied(Reason.NO_CARD)
        if (s.blocked.isEmpty()) return Outcome.Denied(Reason.EMPTY_LIST)
        val failed = enforcer.setLocked(true, s.blocked)
        store.save(s.copy(state = target, repairAllowed = false, failedPackages = failed))
        return Outcome.Success(target, failed)
    }

    private suspend fun unlockLocked(s: Snapshot): Outcome<LockState> {
        val failed = enforcer.setLocked(false, s.blocked)
        store.save(s.copy(state = LockState.UNLOCKED, failedPackages = failed))
        return Outcome.Success(LockState.UNLOCKED, failed)
    }

    private fun cardMatches(s: Snapshot, secret: ByteArray): Boolean =
        s.card?.let { SecretHasher.verify(secret, it) } ?: false

    private fun cardFailure(s: Snapshot): Reason = if (s.card == null) Reason.NO_CARD else Reason.WRONG_CARD

    companion object {
        const val MIN_SECRET_SIZE = 16
    }
}
