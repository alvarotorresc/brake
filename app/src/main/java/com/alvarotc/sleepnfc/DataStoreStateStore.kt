package com.alvarotc.sleepnfc

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alvarotc.sleepnfc.core.HashedSecret
import com.alvarotc.sleepnfc.core.LockState
import com.alvarotc.sleepnfc.core.Snapshot
import com.alvarotc.sleepnfc.core.StateStore
import kotlinx.coroutines.flow.first

private val Context.sleepDataStore: DataStore<Preferences> by preferencesDataStore(name = "sleepnfc")

class DataStoreStateStore(context: Context) : StateStore {
    private val ds = context.applicationContext.sleepDataStore

    override suspend fun load(): Snapshot {
        val p = ds.data.first()
        return Snapshot(
            state = p[STATE]?.let { runCatching { LockState.valueOf(it) }.getOrNull() } ?: LockState.UNLOCKED,
            blocked = p[BLOCKED] ?: emptySet(),
            card = p[CARD]?.let(HashedSecret::decode),
            codes = (p[CODES] ?: emptySet()).mapNotNull(HashedSecret::decode),
            hardening = p[HARDENING] ?: false,
            repairAllowed = p[REPAIR] ?: false,
            failedPackages = (p[FAILED] ?: emptySet()).sorted(),
        )
    }

    override suspend fun save(snapshot: Snapshot) {
        ds.edit { p ->
            p[STATE] = snapshot.state.name
            p[BLOCKED] = snapshot.blocked
            val card = snapshot.card
            if (card != null) p[CARD] = card.encode() else p.remove(CARD)
            p[CODES] = snapshot.codes.map { it.encode() }.toSet()
            p[HARDENING] = snapshot.hardening
            p[REPAIR] = snapshot.repairAllowed
            p[FAILED] = snapshot.failedPackages.toSet()
        }
    }

    private companion object {
        val STATE = stringPreferencesKey("state")
        val BLOCKED = stringSetPreferencesKey("blocked")
        val CARD = stringPreferencesKey("card_hash")
        val CODES = stringSetPreferencesKey("code_hashes")
        val HARDENING = booleanPreferencesKey("hardening")
        val REPAIR = booleanPreferencesKey("repair_allowed")
        val FAILED = stringSetPreferencesKey("failed_packages")
    }
}
