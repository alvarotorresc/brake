package com.alvarotc.brake

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.alvarotc.brake.core.FeedbackSettings
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class FeedbackSettingsStoreTest {
    @Test fun missingKeysDecodeToOn() {
        assertEquals(FeedbackSettings(true, true), FeedbackSettingsStore.decode(emptyPreferences()))
    }

    @Test fun storedValuesDecode() {
        val p = mutablePreferencesOf(FeedbackSettingsStore.SOUNDS to false)
        assertEquals(FeedbackSettings(soundsEnabled = false, hapticsEnabled = true), FeedbackSettingsStore.decode(p))
    }

    @Test fun switchesPersistIndependently() = runBlocking {
        val file = File.createTempFile("feedback", ".preferences_pb").also { it.delete(); it.deleteOnExit() }
        val store = FeedbackSettingsStore(PreferenceDataStoreFactory.create { file })
        assertEquals(FeedbackSettings(), store.settings.first())
        store.setHaptics(false)
        assertEquals(FeedbackSettings(soundsEnabled = true, hapticsEnabled = false), store.settings.first())
        store.setSounds(false)
        store.setHaptics(true)
        assertEquals(FeedbackSettings(soundsEnabled = false, hapticsEnabled = true), store.settings.first())
    }
}
