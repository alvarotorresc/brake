package com.alvarotc.brake.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StringResourcesTest {
    private val en = StringResources.english
    private val es = StringResources.spanish

    private fun translatable(r: StringResources) = r.strings.keys - r.untranslatable

    /** `%1$s`, `%2$d`: what the code passes in. Each translation has to ask for the same arguments. */
    private fun placeholders(text: String): List<String> =
        Regex("%(\\d+)\\$([a-z])").findAll(text).map { "${it.groupValues[1]}${it.groupValues[2]}" }.sorted().toList()

    @Test fun everyEnglishStringHasASpanishOneAndViceVersa() {
        assertEquals("only in English", emptySet<String>(), translatable(en) - translatable(es))
        assertEquals("only in Spanish", emptySet<String>(), translatable(es) - translatable(en))
    }

    @Test fun everyEnglishPluralHasASpanishOneAndViceVersa() {
        assertEquals("only in English", emptySet<String>(), en.plurals.keys - es.plurals.keys)
        assertEquals("only in Spanish", emptySet<String>(), es.plurals.keys - en.plurals.keys)
    }

    @Test fun translationsTakeTheSameArguments() {
        for (name in translatable(en)) {
            assertEquals("placeholders of $name", placeholders(en.strings.getValue(name)), placeholders(es.strings.getValue(name)))
        }
    }

    @Test fun pluralsTakeTheSameArgumentsInEveryQuantity() {
        for ((name, items) in en.plurals) {
            val expected = placeholders(items.getValue("other"))
            for ((quantity, text) in items) assertEquals("en $name/$quantity", expected, placeholders(text))
            for ((quantity, text) in es.plurals.getValue(name)) assertEquals("es $name/$quantity", expected, placeholders(text))
        }
    }

    @Test fun pluralsHaveTheQuantitiesOfTheirLanguage() {
        en.plurals.forEach { (name, items) -> assertEquals("en $name", setOf("one", "other"), items.keys) }
        es.plurals.forEach { (name, items) -> assertEquals("es $name", setOf("one", "many", "other"), items.keys) }
    }

    @Test fun placeholdersArePositional() {
        listOf(en, es).forEach { r ->
            val all = r.strings.values + r.plurals.values.flatMap { it.values }
            all.forEach { assertFalse("unnumbered placeholder: $it", Regex("%[sd]").containsMatchIn(it)) }
        }
    }

    /** The physical NFC object is "key". "card" stays only where it names one shape a key can take. */
    private val cardAllowed = mapOf(
        "tut_key_body" to "says a key can be a card, a sticker or a keychain",
        "pair_key_types" to "lists the kinds of NFC tag that work as a key",
    )

    @Test fun englishNeverCallsTheKeyACard() {
        val card = Regex("\\bcards?\\b", RegexOption.IGNORE_CASE)
        val offenders = en.strings.filter { card.containsMatchIn(it.value) && it.key !in cardAllowed }.keys +
            en.plurals.filter { (_, items) -> items.values.any(card::containsMatchIn) }.keys
        assertEquals("these still say card", emptySet<String>(), offenders)
        cardAllowed.keys.forEach { assertTrue("$it should still exist", it in en.strings) }
    }

    @Test fun spanishNeverCallsTheKeyATarjetaOrCard() {
        val offenders = es.strings.filter { Regex("\\bcards?\\b|\\btarjeta de acceso\\b", RegexOption.IGNORE_CASE).containsMatchIn(it.value) }.keys
        assertEquals(emptySet<String>(), offenders)
    }

    @Test fun noEmDashesAndNoBlankStrings() {
        listOf(en, es).forEach { r ->
            val all = r.strings + r.plurals.flatMap { (n, items) -> items.map { "$n/${it.key}" to it.value } }
            all.forEach { (name, text) ->
                assertTrue("$name is blank", text.isNotBlank())
                assertFalse("$name has an em dash", text.contains('—'))
            }
        }
    }

    @Test fun theAppNameIsNeverTranslated() {
        assertEquals("Brake", en.strings["app_name"])
        assertTrue("app_name" in en.untranslatable)
    }

    @Test fun everyResourceIdHasAString() {
        StringResources.stringNames.values.forEach { assertTrue("$it missing from values", it in en.strings) }
        StringResources.pluralNames.values.forEach { assertTrue("$it missing from values", it in en.plurals) }
    }
}
