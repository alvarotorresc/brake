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
            assertTrue("$concept diagram", e.diagram.elements.isNotEmpty())
            assertTrue("$concept has a label", e.diagram.elements.any { it is Label })
        }
        assertEquals(14, Concept.entries.size)
    }

    @Test fun finalVocabularyAndNoPlaceholderOrDashes() {
        for ((concept, e) in all) {
            val text = listOfNotNull(e.title, e.body, e.helper).map { stringEn(it) } + e.diagram.elements.filterIsInstance<Label>().map { stringEn(it.text) }
            text.forEach {
                assertFalse("$concept says card: $it", Regex("\\bcards?\\b", RegexOption.IGNORE_CASE).containsMatchIn(it))
                assertFalse("$concept placeholder: $it", it.contains("AppName") || it.contains("Trabajo"))
                assertFalse("$concept dash: $it", it.contains('—') || it.contains('–'))
            }
        }
    }

    @Test fun everyElementSitsInsideTheCanvas() {
        val w = DiagramCanvas.WIDTH
        val h = DiagramCanvas.HEIGHT
        for ((concept, e) in all) {
            e.diagram.elements.forEach { el ->
                when (el) {
                    is Tile -> {
                        assertTrue("$concept tile $el", el.x >= 0 && el.y >= 0)
                        // The badge pokes out 11 dp past the tile's right edge minus its own radius.
                        assertTrue("$concept tile $el", el.x + DiagramCanvas.TILE + 4 <= w && el.y + DiagramCanvas.TILE <= h)
                    }
                    is Arrow -> assertTrue("$concept $el", el.x >= 0 && el.y >= 0 && el.x + 20 <= w && el.y + 20 <= h)
                    is Plus -> assertTrue("$concept $el", el.x >= 0 && el.y >= 0 && el.x + 20 <= w && el.y + 20 <= h)
                    is Label -> assertTrue("$concept $el", el.x in 0..w && el.y in 0..h)
                }
            }
        }
    }

    @Test fun tilesDoNotOverlapEachOther() {
        for ((concept, e) in all) {
            val tiles = e.diagram.elements.filterIsInstance<Tile>()
            for (a in tiles) for (b in tiles) {
                if (a === b) continue
                val apart = a.x + DiagramCanvas.TILE <= b.x || b.x + DiagramCanvas.TILE <= a.x ||
                    a.y + DiagramCanvas.TILE <= b.y || b.y + DiagramCanvas.TILE <= a.y
                assertTrue("$concept overlap $a $b", apart)
            }
        }
    }

    @Test fun marigoldIsOnlyForTheKey() {
        for ((concept, e) in all) {
            e.diagram.elements.filterIsInstance<Tile>().filter { it.style == TileStyle.KEY }.forEach {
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
