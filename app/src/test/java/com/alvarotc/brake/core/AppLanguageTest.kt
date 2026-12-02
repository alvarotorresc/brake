package com.alvarotc.brake.core

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test fun noStoredLocaleMeansSystem() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTags(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTags(null))
    }

    @Test fun knownLanguagesMapWhateverTheRegion() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTags("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTags("en-GB"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromTags("es"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromTags("es-ES"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromTags("es_MX"))
    }

    @Test fun onlyTheFirstOfSeveralTagsCounts() {
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromTags("es-ES,en"))
    }

    @Test fun anUnsupportedLanguageFallsBackToSystem() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTags("fr"))
    }

    @Test fun tagsRoundTrip() {
        AppLanguage.entries.forEach { assertEquals(it, AppLanguage.fromTags(it.tag)) }
    }

    @Test fun everyShippedLanguageIsDeclaredInTheLocaleConfig() {
        val config = java.io.File("src/main/res/xml/locales_config.xml").readText()
        AppLanguage.entries.filter { it.tag.isNotEmpty() }.forEach {
            assertEquals(it.tag, true, config.contains("android:name=\"${it.tag}\""))
        }
    }
}
