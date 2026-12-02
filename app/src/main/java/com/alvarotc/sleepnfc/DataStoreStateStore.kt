package com.alvarotc.sleepnfc

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alvarotc.sleepnfc.core.HashedSecret
import com.alvarotc.sleepnfc.core.LockState
import com.alvarotc.sleepnfc.core.ProfileCodec
import com.alvarotc.sleepnfc.core.SessionCodec
import com.alvarotc.sleepnfc.core.Snapshot
import com.alvarotc.sleepnfc.core.StateStore
import kotlinx.coroutines.flow.first

private val Context.sleepDataStore: DataStore<Preferences> by preferencesDataStore(name = "sleepnfc")

class DataStoreStateStore(context: Context) : StateStore {
    private val appContext = context.applicationContext
    private val ds = appContext.sleepDataStore

    override suspend fun load(): Snapshot {
        val p = ds.data.first()
        val profiles = ProfileCodec.migrate(p[BLOCKED] ?: emptySet(), p[PROFILES])
        return Snapshot(
            state = p[STATE]?.let { runCatching { LockState.valueOf(it) }.getOrNull() } ?: LockState.UNLOCKED,
            profiles = profiles,
            defaultProfileId = p[DEFAULT_PROFILE]?.takeIf { id -> profiles.any { it.id == id } } ?: profiles.first().id,
            lockedProfileId = p[LOCKED_PROFILE]?.takeIf { id -> profiles.any { it.id == id } },
            lockedAtMillis = p[LOCKED_AT],
            suspended = p[SUSPENDED] ?: emptySet(),
            card = p[CARD]?.let(HashedSecret::decode),
            codes = (p[CODES] ?: emptySet()).mapNotNull(HashedSecret::decode),
            hardening = p[HARDENING] ?: false,
            repairAllowed = p[REPAIR] ?: false,
            failedPackages = (p[FAILED] ?: emptySet()).sorted(),
            sessions = SessionCodec.decode(p[SESSIONS]),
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
            p[SUSPENDED] = snapshot.suspended
            val card = snapshot.card
            if (card != null) p[CARD] = card.encode() else p.remove(CARD)
            p[CODES] = snapshot.codes.map { it.encode() }.toSet()
            p[HARDENING] = snapshot.hardening
            p[REPAIR] = snapshot.repairAllowed
            p[FAILED] = snapshot.failedPackages.toSet()
            p[SESSIONS] = SessionCodec.encode(snapshot.sessions)
        }
        // The one place every state change passes through: keep the tile and widget in step.
        runCatching { QuickSurfaces.refresh(appContext, snapshot) }
    }

    private companion object {
        val STATE = stringPreferencesKey("state")
        /** Pre-profiles list, read once to migrate into the "Default" profile. */
        val BLOCKED = stringSetPreferencesKey("blocked")
        val PROFILES = stringPreferencesKey("profiles")
        val DEFAULT_PROFILE = stringPreferencesKey("default_profile")
        val LOCKED_PROFILE = stringPreferencesKey("locked_profile")
        val LOCKED_AT = longPreferencesKey("locked_at")
        val SUSPENDED = stringSetPreferencesKey("suspended")
        val CARD = stringPreferencesKey("card_hash")
        val CODES = stringSetPreferencesKey("code_hashes")
        val HARDENING = booleanPreferencesKey("hardening")
        val REPAIR = booleanPreferencesKey("repair_allowed")
        val SESSIONS = stringPreferencesKey("sessions")
        val FAILED = stringSetPreferencesKey("failed_packages")
    }
}
