package com.alvarotc.brake

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alvarotc.brake.core.HashedSecret
import com.alvarotc.brake.core.LockOrigin
import com.alvarotc.brake.core.LockState
import com.alvarotc.brake.core.ProfileCodec
import com.alvarotc.brake.core.Section
import com.alvarotc.brake.core.SessionCodec
import com.alvarotc.brake.core.Snapshot
import com.alvarotc.brake.core.StateStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal val Context.brakeDataStore: DataStore<Preferences> by preferencesDataStore(name = "brake")

class DataStoreStateStore(context: Context) : StateStore {
    private val appContext = context.applicationContext
    private val ds = appContext.brakeDataStore

    override suspend fun load(): Snapshot = toSnapshot(ds.data.first())

    /** Every stored change as a snapshot, starting with the current one. */
    fun changes(): Flow<Snapshot> = ds.data.map(::toSnapshot)

    private fun toSnapshot(p: Preferences): Snapshot {
        val profiles = ProfileCodec.migrate(p[BLOCKED] ?: emptySet(), p[PROFILES])
        return Snapshot(
            state = p[STATE]?.let { runCatching { LockState.valueOf(it) }.getOrNull() } ?: LockState.UNLOCKED,
            profiles = profiles,
            defaultProfileId = p[DEFAULT_PROFILE]?.takeIf { id -> profiles.any { it.id == id } } ?: profiles.first().id,
            lockedProfileId = p[LOCKED_PROFILE]?.takeIf { id -> profiles.any { it.id == id } },
            lockedAtMillis = p[LOCKED_AT],
            lockEndsAtMillis = p[LOCK_ENDS_AT],
            lockOrigin = p[LOCK_ORIGIN]?.let { runCatching { LockOrigin.valueOf(it) }.getOrNull() } ?: LockOrigin.MANUAL,
            strictUntilMillis = p[STRICT_UNTIL],
            lastTickMillis = p[LAST_TICK],
            suspended = p[SUSPENDED] ?: emptySet(),
            card = p[CARD]?.let(HashedSecret::decode),
            codes = (p[CODES] ?: emptySet()).mapNotNull(HashedSecret::decode),
            unconfirmedCodes = p[UNCONFIRMED_CODES]?.split(',')?.filter { it.isNotEmpty() } ?: emptyList(),
            hardening = p[HARDENING] ?: false,
            repairAllowed = p[REPAIR] ?: false,
            failedPackages = (p[FAILED] ?: emptySet()).sorted(),
            sessions = SessionCodec.decode(p[SESSIONS]),
            pauseUntilMillis = p[PAUSE_UNTIL],
            lastPauseDay = p[LAST_PAUSE_DAY],
            alwaysSections = decodeSections(p[ALWAYS_SECTIONS]),
            alwaysDomains = p[ALWAYS_DOMAINS] ?: emptySet(),
        )
    }

    override suspend fun save(snapshot: Snapshot) {
        ds.edit { p ->
            p[STATE] = snapshot.state.name
            p.remove(BLOCKED)
            p[PROFILES] = ProfileCodec.encode(snapshot.profiles)
            p[DEFAULT_PROFILE] = snapshot.defaultProfileId
            snapshot.lockedProfileId?.let { p[LOCKED_PROFILE] = it } ?: p.remove(LOCKED_PROFILE)
            snapshot.lockedAtMillis?.let { p[LOCKED_AT] = it } ?: p.remove(LOCKED_AT)
            snapshot.lockEndsAtMillis?.let { p[LOCK_ENDS_AT] = it } ?: p.remove(LOCK_ENDS_AT)
            p[LOCK_ORIGIN] = snapshot.lockOrigin.name
            snapshot.strictUntilMillis?.let { p[STRICT_UNTIL] = it } ?: p.remove(STRICT_UNTIL)
            snapshot.lastTickMillis?.let { p[LAST_TICK] = it } ?: p.remove(LAST_TICK)
            p[SUSPENDED] = snapshot.suspended
            val card = snapshot.card
            if (card != null) p[CARD] = card.encode() else p.remove(CARD)
            p[CODES] = snapshot.codes.map { it.encode() }.toSet()
            if (snapshot.unconfirmedCodes.isEmpty()) p.remove(UNCONFIRMED_CODES)
            else p[UNCONFIRMED_CODES] = snapshot.unconfirmedCodes.joinToString(",")
            p[HARDENING] = snapshot.hardening
            p[REPAIR] = snapshot.repairAllowed
            p[FAILED] = snapshot.failedPackages.toSet()
            p[SESSIONS] = SessionCodec.encode(snapshot.sessions)
            snapshot.pauseUntilMillis?.let { p[PAUSE_UNTIL] = it } ?: p.remove(PAUSE_UNTIL)
            snapshot.lastPauseDay?.let { p[LAST_PAUSE_DAY] = it } ?: p.remove(LAST_PAUSE_DAY)
            p[ALWAYS_SECTIONS] = snapshot.alwaysSections.map { it.name }.toSet()
            p[ALWAYS_DOMAINS] = snapshot.alwaysDomains
        }
        // The one place every state change passes through: keep the tile and widget in step.
        runCatching { QuickSurfaces.refresh(appContext, snapshot) }
    }

    private companion object {
        fun decodeSections(names: Set<String>?): Set<Section> = Section.entries.filter { it.name in names.orEmpty() }.toSet()

        val STATE = stringPreferencesKey("state")
        /** Pre-profiles list, read once to migrate into the "Default" profile. */
        val BLOCKED = stringSetPreferencesKey("blocked")
        val PROFILES = stringPreferencesKey("profiles")
        val DEFAULT_PROFILE = stringPreferencesKey("default_profile")
        val LOCKED_PROFILE = stringPreferencesKey("locked_profile")
        val LOCKED_AT = longPreferencesKey("locked_at")
        val LOCK_ENDS_AT = longPreferencesKey("lock_ends_at")
        val LOCK_ORIGIN = stringPreferencesKey("lock_origin")
        val STRICT_UNTIL = longPreferencesKey("strict_until")
        val LAST_TICK = longPreferencesKey("last_tick")
        val SUSPENDED = stringSetPreferencesKey("suspended")
        val CARD = stringPreferencesKey("card_hash")
        val CODES = stringSetPreferencesKey("code_hashes")
        /** Codes look like "ABCD-EFGH-JKMN" (no commas), so a comma list is safe. */
        val UNCONFIRMED_CODES = stringPreferencesKey("unconfirmed_codes")
        val HARDENING = booleanPreferencesKey("hardening")
        val REPAIR = booleanPreferencesKey("repair_allowed")
        val SESSIONS = stringPreferencesKey("sessions")
        val FAILED = stringSetPreferencesKey("failed_packages")
        val PAUSE_UNTIL = longPreferencesKey("pause_until")
        val LAST_PAUSE_DAY = stringPreferencesKey("last_pause_day")
        val ALWAYS_SECTIONS = stringSetPreferencesKey("always_sections")
        val ALWAYS_DOMAINS = stringSetPreferencesKey("always_domains")
    }
}
