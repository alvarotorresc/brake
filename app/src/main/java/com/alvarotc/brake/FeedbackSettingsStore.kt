package com.alvarotc.brake

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.alvarotc.brake.core.FeedbackSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Sounds and Haptics switches, in the same DataStore file as the lock state ([brakeDataStore]). They use their own
 * keys, and the state store only edits its own, so neither touches the other. Both default to on.
 */
class FeedbackSettingsStore(private val ds: DataStore<Preferences>) {
    val settings: Flow<FeedbackSettings> = ds.data.map(::decode)

    suspend fun setSounds(enabled: Boolean) {
        ds.edit { it[SOUNDS] = enabled }
    }

    suspend fun setHaptics(enabled: Boolean) {
        ds.edit { it[HAPTICS] = enabled }
    }

    companion object {
        internal val SOUNDS = booleanPreferencesKey("feedback_sounds")
        internal val HAPTICS = booleanPreferencesKey("feedback_haptics")

        fun decode(p: Preferences) = FeedbackSettings(
            soundsEnabled = p[SOUNDS] ?: true,
            hapticsEnabled = p[HAPTICS] ?: true,
        )
    }
}
