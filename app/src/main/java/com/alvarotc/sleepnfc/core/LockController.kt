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
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { java.util.UUID.randomUUID().toString() },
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

    /**
     * Lock from the app button, for [profileId] (the default profile when null).
     * Never downgrades LOCKED_NFC (stricter wins) and never restarts a lock that is already on.
     */
    suspend fun lockFromApp(profileId: String? = null): Outcome<LockState> = mutex.withLock {
        val s = store.load()
        if (s.state == LockState.LOCKED_NFC) return Outcome.Success(LockState.LOCKED_NFC)
        if (s.state == LockState.LOCKED_APP) return Outcome.Success(LockState.LOCKED_APP)
        lockLocked(s, LockState.LOCKED_APP, profileId)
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
            val restore = toRestore(s)
            val failed = enforcer.setLocked(false, restore)
            // Nothing unlocked: keep the code, it is the only way out of an NFC lock without the card.
            if (changedNothing(restore, failed)) return stayLocked(s, failed)
            store.save(unlockedCopy(s, failed).copy(codes = remaining, repairAllowed = true))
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

    /** Edits the apps of the default profile. Not while locked (D15). */
    suspend fun setBlocked(packages: Set<String>): Outcome<Unit> = mutex.withLock {
        val s = store.load()
        edit(s) { ProfileRules.setApps(it, it.defaultProfileId, packages, protectedPackages) }
    }

    /** Profiles can only change while unlocked (same rule as the app list, D15). Returns the new profile id. */
    suspend fun createProfile(name: String): Outcome<String> = mutex.withLock {
        val s = store.load()
        val id = newId()
        when (val r = ProfileRules.create(s, id, name)) {
            is Outcome.Denied -> r
            is Outcome.NeedsConfirmation -> r
            is Outcome.Success -> { store.save(r.value); Outcome.Success(id) }
        }
    }

    suspend fun renameProfile(id: String, name: String): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { ProfileRules.rename(it, id, name) }
    }

    suspend fun deleteProfile(id: String): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { ProfileRules.delete(it, id) }
    }

    suspend fun setDefaultProfile(id: String): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { ProfileRules.setDefault(it, id) }
    }

    suspend fun setProfileApps(id: String, packages: Set<String>): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { ProfileRules.setApps(it, id, packages, protectedPackages) }
    }

    private suspend fun edit(s: Snapshot, rule: (Snapshot) -> Outcome<Snapshot>): Outcome<Unit> =
        when (val r = rule(s)) {
            is Outcome.Denied -> r
            is Outcome.NeedsConfirmation -> r
            is Outcome.Success -> { store.save(r.value); Outcome.Success(Unit) }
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
        val failed = enforcer.setLocked(s.state.isLocked, if (s.state.isLocked) toRestore(s) else s.blocked)
        enforcer.setHardening(s.hardening)
        store.save(s.copy(failedPackages = failed))
        Outcome.Success(Unit, failed)
    }

    /** The card always locks the default profile; the app locks the chosen one. */
    private suspend fun lockLocked(s: Snapshot, target: LockState, profileId: String? = null): Outcome<LockState> {
        if (target == LockState.LOCKED_NFC && s.card == null) return Outcome.Denied(Reason.NO_CARD)
        val profile = when {
            target == LockState.LOCKED_NFC || profileId == null -> s.defaultProfile
            else -> s.profile(profileId) ?: return Outcome.Denied(Reason.UNKNOWN_PROFILE)
        }
        if (profile.apps.isEmpty()) return Outcome.Denied(Reason.EMPTY_LIST)
        val failed = enforcer.setLocked(true, profile.apps)
        store.save(
            s.copy(
                state = target,
                lockedProfileId = profile.id,
                lockedAtMillis = clock(),
                // Leftovers from a failed unsuspend ride along so the next unlock retries them.
                suspended = s.suspended + profile.apps,
                repairAllowed = false,
                failedPackages = failed,
            ),
        )
        return Outcome.Success(target, failed)
    }

    private suspend fun unlockLocked(s: Snapshot): Outcome<LockState> {
        val restore = toRestore(s)
        val failed = enforcer.setLocked(false, restore)
        if (changedNothing(restore, failed)) return stayLocked(s, failed)
        store.save(unlockedCopy(s, failed))
        return Outcome.Success(LockState.UNLOCKED, failed)
    }

    /** True when an unlock call left every locked app suspended. A partial unlock still unlocks. */
    private fun changedNothing(restore: Set<String>, failed: List<String>): Boolean =
        restore.isNotEmpty() && failed.containsAll(restore)

    private suspend fun stayLocked(s: Snapshot, failed: List<String>): Outcome<LockState> {
        store.save(s.copy(failedPackages = failed))
        return Outcome.Denied(Reason.UNLOCK_FAILED)
    }

    /** What unlock must restore: the persisted set, or (a lock saved before it existed) the locked profile's apps. */
    private fun toRestore(s: Snapshot): Set<String> = s.suspended.ifEmpty { s.blocked }

    /** The unlocked state, with the lock that just ended appended to the history (skipped for a legacy lock). */
    private fun unlockedCopy(s: Snapshot, failed: List<String>): Snapshot = s.copy(
        sessions = withSession(s),
        state = LockState.UNLOCKED,
        lockedProfileId = null,
        lockedAtMillis = null,
        suspended = failed.toSet(),
        failedPackages = failed,
    )

    private fun withSession(s: Snapshot): List<LockSession> {
        val start = s.lockedAtMillis ?: return s.sessions
        val via = if (s.state == LockState.LOCKED_NFC) LockVia.CARD else LockVia.APP
        return s.sessions + LockSession(start, clock(), via, s.activeProfile.name)
    }

    private fun cardMatches(s: Snapshot, secret: ByteArray): Boolean =
        s.card?.let { SecretHasher.verify(secret, it) } ?: false

    private fun cardFailure(s: Snapshot): Reason = if (s.card == null) Reason.NO_CARD else Reason.WRONG_CARD

    companion object {
        const val MIN_SECRET_SIZE = 16
    }
}
