package com.alvarotc.brake.core

import java.time.ZoneId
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
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val mutex = Mutex()

    suspend fun snapshot(): Snapshot = mutex.withLock { store.load() }

    /** Whether a card could be paired now: same rules as [pairCard], checked before a tag is written. */
    suspend fun canPair(): Outcome<Unit> = mutex.withLock {
        val s = store.load()
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.card != null && !s.repairAllowed) return Outcome.Denied(Reason.PAIRING_NOT_ALLOWED)
        Outcome.Success(Unit)
    }

    /** The user saved the codes shown after pairing or regenerating: the plaintext is dropped. */
    suspend fun confirmCodes() = mutex.withLock {
        val s = store.load()
        if (s.unconfirmedCodes.isNotEmpty()) store.save(s.copy(unconfirmedCodes = emptyList()))
    }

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
                unconfirmedCodes = if (firstCard) newCodes else s.unconfirmedCodes,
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

    /**
     * Card tap: locks (via NFC) when unlocked, unlocks when locked. A lock with a chosen duration that is still
     * running is not ended here: the answer is [Outcome.NeedsConfirmation] and [confirmEarlyUnlock] finishes it.
     */
    suspend fun tapCard(cardSecret: ByteArray): Outcome<LockState> = mutex.withLock {
        val s = store.load()
        if (!cardMatches(s, cardSecret)) return Outcome.Denied(cardFailure(s))
        if (!s.state.isLocked) return lockLocked(s, LockState.LOCKED_NFC)
        val end = s.lockEndsAtMillis
        val left = if (end != null && s.lockOrigin == LockOrigin.DURATION) end - clock() else 0L
        if (left > 0) return Outcome.NeedsConfirmation(left, end!! - (s.lockedAtMillis ?: (end - left)))
        unlockLocked(s)
    }

    /** Second step of an early unlock: the card is checked again, so nothing but the card's secret is ever needed. */
    suspend fun confirmEarlyUnlock(cardSecret: ByteArray): Outcome<LockState> = mutex.withLock {
        val s = store.load()
        if (!cardMatches(s, cardSecret)) return Outcome.Denied(cardFailure(s))
        if (!s.state.isLocked) return Outcome.Denied(Reason.NOT_LOCKED)
        unlockLocked(s)
    }

    /**
     * Lock from the app button, for [profileId] (the default profile when null), optionally for [durationMillis]
     * (D39): the lock then ends by itself and the app button cannot end it early.
     * Never downgrades LOCKED_NFC (stricter wins) and never restarts a lock that is already on.
     */
    suspend fun lockFromApp(profileId: String? = null, durationMillis: Long? = null): Outcome<LockState> = mutex.withLock {
        val s = store.load()
        if (durationMillis != null && durationMillis !in MIN_DURATION..MAX_DURATION) return Outcome.Denied(Reason.INVALID_DURATION)
        if (s.state == LockState.LOCKED_NFC) return Outcome.Success(LockState.LOCKED_NFC)
        if (s.state == LockState.LOCKED_APP) return Outcome.Success(LockState.LOCKED_APP)
        lockLocked(
            s, LockState.LOCKED_APP, profileId,
            endsAt = durationMillis?.let { clock() + it },
            origin = if (durationMillis != null) LockOrigin.DURATION else LockOrigin.MANUAL,
        )
    }

    /** Unlock from the app button: only possible for LOCKED_APP, and not while a timed or scheduled lock is running. */
    suspend fun unlockFromApp(): Outcome<LockState> = mutex.withLock {
        val s = store.load()
        when (s.state) {
            LockState.UNLOCKED -> Outcome.Denied(Reason.NOT_LOCKED)
            LockState.LOCKED_NFC -> Outcome.Denied(Reason.NEEDS_CARD_OR_CODE)
            LockState.LOCKED_APP -> {
                val left = s.lockEndsAtMillis?.let { it - clock() } ?: 0L
                if (left > 0) Outcome.Denied(Reason.TIMED_LOCK, left) else unlockLocked(s)
            }
        }
    }

    /**
     * The 5-minute pause: the apps the lock suspended open for [PAUSE_MILLIS], then are suspended again. The lock
     * itself (start, end, origin, history) is untouched. One per local day, any kind of lock, never in strict mode.
     */
    suspend fun startPause(): Outcome<Long> = mutex.withLock {
        val s = store.load()
        val now = clock()
        PauseRules.denial(s, now, zone())?.let { return Outcome.Denied(it.first, it.second) }
        val restore = toRestore(s)
        val failed = enforcer.setLocked(false, restore)
        if (changedNothing(restore, failed)) {
            store.save(s.copy(failedPackages = failed))
            return Outcome.Denied(Reason.UNLOCK_FAILED)
        }
        val until = now + PAUSE_MILLIS
        store.save(
            s.copy(
                pauseUntilMillis = until,
                lastPauseDay = PauseRules.dayOf(now, zone()),
                suspended = restore,
                failedPackages = failed,
            ),
        )
        Outcome.Success(until, failed)
    }

    /**
     * Strict mode (D40): for [durationMillis] emergency codes do not unlock; the card still works.
     * It can be extended, never shortened or turned off early.
     */
    suspend fun setStrict(durationMillis: Long): Outcome<Unit> = mutex.withLock {
        val s = store.load()
        if (durationMillis !in MIN_DURATION..MAX_STRICT) return Outcome.Denied(Reason.INVALID_DURATION)
        val now = clock()
        val until = now + durationMillis
        val current = s.strictUntilMillis
        if (current != null && current > now && until <= current) return Outcome.Denied(Reason.STRICT_ACTIVE, current - now)
        store.save(s.copy(strictUntilMillis = until))
        Outcome.Success(Unit)
    }

    /**
     * Processes what time did since the last call (alarm, boot, app start): ends a lock whose time is up, then
     * starts the schedule whose window began after the last call and has not ended. Never overrides a lock that is on.
     * A timed unlock that changed nothing answers [Reason.UNLOCK_FAILED] and keeps the lock, so the caller retries.
     * A pause that is over suspends the locked apps again; if that changed nothing the answer is
     * [Reason.PAUSE_RESUME_FAILED] and the expired pause stays marked, so the next tick retries.
     */
    suspend fun tick(): Outcome<LockState> = mutex.withLock {
        val now = clock()
        var s = store.load()
        var result: Outcome<LockState> = Outcome.Success(s.state)
        val end = s.lockEndsAtMillis
        if (s.state.isLocked && end != null && end <= now) {
            result = unlockLocked(s)
            s = store.load()
        }
        if (s.state.isLocked && s.pauseUntilMillis?.let { it <= now } == true) {
            resumeLocked(s).let { if (it is Outcome.Denied) result = it }
            s = store.load()
        }
        if (!s.state.isLocked) {
            dueSchedule(s, from = minOf(s.lastTickMillis ?: now, now), now)?.let { (profile, end) ->
                lockLocked(s, LockState.LOCKED_APP, profile.id, endsAt = end, origin = LockOrigin.SCHEDULE)
                s = store.load()
                result = Outcome.Success(s.state, s.failedPackages)
            }
        }
        store.save(s.copy(lastTickMillis = now))
        result
    }

    /** The profile (and end time) of the latest schedule window that began in (from, now] and is still open. */
    private fun dueSchedule(s: Snapshot, from: Long, now: Long): Pair<Profile, Long>? {
        val z = zone()
        var best: Triple<Profile, Long, Long>? = null
        for (p in s.profiles) {
            val schedule = p.schedule ?: continue
            var after = from
            repeat(8) {
                val start = ScheduleRules.nextStart(schedule, after, z) ?: return@repeat
                if (start > now) return@repeat
                val end = ScheduleRules.endOf(schedule, start, z)
                if (end > now && (best == null || start > best!!.third)) best = Triple(p, end, start)
                after = start
            }
        }
        return best?.let { it.first to it.second }
    }

    /** Sets or clears (null) the profile's weekly lock window. Not while locked, like every profile edit. */
    suspend fun setPauseAllowed(id: String, allowed: Boolean): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { ProfileRules.setPauseAllowed(it, id, allowed) }
    }

    suspend fun setProfileSchedule(id: String, schedule: Schedule?): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { ProfileRules.setSchedule(it, id, schedule) }
    }

    /**
     * Emergency code: consumed on success, unlocks any lock and allows pairing a new card (lost card).
     * Valid in any state; wrong codes change nothing.
     */
    suspend fun unlockWithCode(code: String): Outcome<LockState> = mutex.withLock {
        val s = store.load()
        val strictLeft = s.strictUntilMillis?.let { it - clock() } ?: 0L
        // Checked before the code itself, so a denied code is never consumed or even looked at.
        if (s.state.isLocked && strictLeft > 0) return Outcome.Denied(Reason.STRICT_MODE, strictLeft)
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
        store.save(
            s.copy(codes = codes.map { SecretHasher.hash(EmergencyCodes.normalize(it)) }, unconfirmedCodes = codes),
        )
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

    /** The profile as [deleteProfile] is about to remove it (read before deleting, to offer Undo). */
    suspend fun deletedProfile(id: String): ProfileRules.Deleted? = mutex.withLock { ProfileRules.deleted(store.load(), id) }

    suspend fun restoreProfile(d: ProfileRules.Deleted): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { ProfileRules.restore(it, d) }
    }

    suspend fun setDefaultProfile(id: String): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { ProfileRules.setDefault(it, id) }
    }

    suspend fun setProfileApps(id: String, packages: Set<String>): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { ProfileRules.setApps(it, id, packages, protectedPackages) }
    }

    suspend fun setProfileSections(id: String, sections: Set<Section>): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { ProfileRules.setSections(it, id, sections) }
    }

    suspend fun setProfileDomains(id: String, domains: Set<String>): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { ProfileRules.setDomains(it, id, domains) }
    }

    suspend fun setAlwaysSections(sections: Set<Section>): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { GuardRules.setAlwaysSections(it, sections) }
    }

    suspend fun setAlwaysDomains(domains: Set<String>): Outcome<Unit> = mutex.withLock {
        edit(store.load()) { GuardRules.setAlwaysDomains(it, domains) }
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
        // A pause in progress keeps the apps open; one that is over (or was missed) is re-suspended here.
        val paused = s.isPaused(clock())
        val restore = if (s.state.isLocked) toRestore(s) else s.blocked
        val failed = if (paused) s.failedPackages else enforcer.setLocked(s.state.isLocked, restore)
        enforcer.setHardening(s.hardening)
        val resumed = s.state.isLocked && !paused && s.pauseUntilMillis != null && !changedNothing(restore, failed)
        store.save(s.copy(failedPackages = failed, pauseUntilMillis = if (resumed) null else s.pauseUntilMillis))
        Outcome.Success(Unit, failed)
    }

    /** The card always locks the default profile; the app locks the chosen one. */
    private suspend fun lockLocked(
        s: Snapshot, target: LockState, profileId: String? = null,
        endsAt: Long? = null, origin: LockOrigin = LockOrigin.MANUAL,
    ): Outcome<LockState> {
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
                lockEndsAtMillis = endsAt,
                lockOrigin = origin,
                pauseUntilMillis = null,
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

    /** Suspends exactly what the lock suspended, after a pause. Changed nothing: the pause stays marked for a retry. */
    private suspend fun resumeLocked(s: Snapshot): Outcome<LockState> {
        val restore = toRestore(s)
        val failed = enforcer.setLocked(true, restore)
        if (changedNothing(restore, failed)) {
            store.save(s.copy(failedPackages = failed))
            return Outcome.Denied(Reason.PAUSE_RESUME_FAILED)
        }
        store.save(s.copy(pauseUntilMillis = null, failedPackages = failed))
        return Outcome.Success(s.state, failed)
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
        lockEndsAtMillis = null,
        lockOrigin = LockOrigin.MANUAL,
        pauseUntilMillis = null,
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
        const val MIN_DURATION = 60_000L
        const val MAX_DURATION = 24 * 3_600_000L
        const val PAUSE_MILLIS = 5 * 60_000L
        const val MAX_STRICT = 30 * 24 * 3_600_000L
    }
}
