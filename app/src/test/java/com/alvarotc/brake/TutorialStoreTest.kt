package com.alvarotc.brake

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialStoreTest {
    private fun store() = File.createTempFile("tutorial", ".preferences_pb").also { it.delete(); it.deleteOnExit() }
        .let { file -> PreferenceDataStoreFactory.create { file } }

    @Test fun missingKeyMeansNotSeen() {
        assertFalse(TutorialStore.decode(emptyPreferences()))
    }

    @Test fun storedValueDecodes() {
        assertTrue(TutorialStore.decode(mutablePreferencesOf(TutorialStore.SEEN to true)))
    }

    @Test fun seenPersistsAndReplayResetsIt() = runBlocking {
        val tutorial = TutorialStore(store())
        assertFalse(tutorial.tutorialSeen.first())
        tutorial.setSeen(true)
        assertTrue(tutorial.tutorialSeen.first())
        tutorial.setSeen(false)
        assertFalse(tutorial.tutorialSeen.first())
    }

    @Test fun sharesTheFileWithFeedbackSwitchesWithoutTouchingThem() = runBlocking {
        val ds = store()
        val feedback = FeedbackSettingsStore(ds)
        val tutorial = TutorialStore(ds)
        feedback.setSounds(false)
        tutorial.setSeen(true)
        assertEquals(false, feedback.settings.first().soundsEnabled)
        assertTrue(tutorial.tutorialSeen.first())
    }
}
