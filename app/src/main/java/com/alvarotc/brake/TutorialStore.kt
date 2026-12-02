package com.alvarotc.brake

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Whether the first-run tutorial has been shown ([brakeDataStore], its own key, like the feedback switches).
 * Defaults to not seen. Replaying the tutorial sets it back to false.
 */
class TutorialStore(private val ds: DataStore<Preferences>) {
    val tutorialSeen: Flow<Boolean> = ds.data.map(::decode)

    suspend fun setSeen(seen: Boolean) {
        ds.edit { it[SEEN] = seen }
    }

    companion object {
        internal val SEEN = booleanPreferencesKey("tutorial_seen")

        fun decode(p: Preferences): Boolean = p[SEEN] ?: false
    }
}
