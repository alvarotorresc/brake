package com.alvarotc.brake.help

import com.alvarotc.brake.i18n.stringEn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExplainersTest {
    private val all = Concept.entries.map { it to Explainers.of(it) }

    @Test fun everyConceptHasTitleBodyAndDiagram() {
        for ((concept, e) in all) {
            assertTrue("$concept title", stringEn(e.title).isNotBlank())
            assertTrue("$concept body", stringEn(e.body).length > 40)
            assertTrue("$concept diagram", e.diagram.groups.isNotEmpty())
            assertTrue("$concept has a label", e.diagram.labels.isNotEmpty())
        }
        assertEquals(14, Concept.entries.size)
    }

    @Test fun finalVocabularyAndNoPlaceholderOrDashes() {
        for ((concept, e) in all) {
            val text = listOfNotNull(e.title, e.body, e.helper).map { stringEn(it) } + e.diagram.labels.map { stringEn(it) }
            text.forEach {
                assertFalse("$concept says card: $it", Regex("\\bcards?\\b", RegexOption.IGNORE_CASE).containsMatchIn(it))
                assertFalse("$concept placeholder: $it", it.contains("AppName") || it.contains("Trabajo"))
                assertFalse("$concept dash: $it", it.contains('—') || it.contains('–'))
            }
        }
    }

    /** Captions wrap to two lines inside their column (about 90 dp for one tile, 190 dp for two, 13 sp text), so cap their length. */
    @Test fun diagramCaptionsFitTheirColumn() {
        for ((concept, e) in all) {
            val footer = e.diagram.footer
            if (footer != null) assertTrue("$concept footer too long", stringEn(footer).length <= 48)
            e.diagram.groups.forEach { g ->
                val limit = if (g.tileCount > 1) 40 else 26
                listOfNotNull(g.label, g.sub).forEach {
                    assertTrue("$concept caption too long (limit $limit): ${stringEn(it)}", stringEn(it).length <= limit)
                }
                assertTrue("$concept group without tile", g.tileCount > 0)
            }
        }
    }

    @Test fun diagramLabelsAreNeverBlankOrDuplicated() {
        for ((concept, e) in all) {
            val texts = e.diagram.labels.map { stringEn(it) }
            assertTrue("$concept blank label", texts.all { it.isNotBlank() && it == it.trim() && !it.contains("  ") && !it.contains("\n") })
            assertEquals("$concept duplicated labels", texts.size, texts.toSet().size)
        }
    }

    @Test fun diagramFitsOnTheSmallestCommonScreen() {
        // 360 dp screen (the common minimum) minus 20 dp margins and the 12 dp padding inside the panel; tiles and connectors must fit.
        val avail = 360 - 40 - 24
        for ((concept, e) in all) {
            val width = e.diagram.items.sumOf {
                when (it) {
                    is Group -> it.parts.sumOf { p -> if (p is Tile) DiagramCanvas.TILE else DiagramCanvas.CONNECTOR }
                    else -> DiagramCanvas.CONNECTOR
                }
            } + 4 * (e.diagram.items.size - 1)
            assertTrue("$concept needs $width dp, has $avail", width <= avail)
        }
    }

    @Test fun marigoldIsOnlyForTheKey() {
        for ((concept, e) in all) {
            e.diagram.groups.flatMap { it.parts }.filterIsInstance<Tile>().filter { it.style == TileStyle.KEY }.forEach {
                assertEquals("$concept marigold tile", Glyph.KEY, it.glyph)
            }
        }
    }

    @Test fun helpGroupsCoverEveryConceptExceptPrivacyOnce() {
        val listed = Explainers.helpGroups.flatMap { it.concepts }
        assertEquals(Concept.entries.filter { it != Concept.PRIVACY }.toSet(), listed.toSet())
        assertEquals(listed.size, listed.toSet().size)
    }

    @Test fun riskySwitchesHaveAHelperLine() {
        listOf(Concept.STRICT, Concept.PAUSE, Concept.DND, Concept.HARDEN, Concept.WEBSITES).forEach {
            assertTrue("$it helper", Explainers.of(it).helper?.let { h -> stringEn(h).isNotBlank() } == true)
        }
    }

    @Test fun privacyTextDoesNotOverclaim() {
        val body = stringEn(Explainers.of(Concept.PRIVACY).body)
        assertTrue(body.contains("no servers"))
        assertFalse(body.contains("Everything stays"))
    }

    @Test fun spokenDiagramIsTheLabelsInOrder() {
        assertEquals("Codes. Pause. Key works. Strict mode: only the key works", Explainers.of(Concept.STRICT).diagram.labels.joinToString(". ") { stringEn(it) })
    }
}
