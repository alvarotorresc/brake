package com.alvarotc.brake.ui

import com.alvarotc.brake.R
import com.alvarotc.brake.core.EmptyState
import com.alvarotc.brake.core.Illustration
import com.alvarotc.brake.i18n.stringEn
import com.alvarotc.brake.ui.components.res
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IllustrationResTest {
    private val dir = File("src/main/res/drawable-nodpi")

    @Test fun everyIllustrationHasItsWebpFile() {
        Illustration.entries.forEach {
            assertTrue("${it.drawable}.webp", File(dir, "${it.drawable}.webp").isFile)
        }
    }

    @Test fun namesAreAsciiLowercaseWithUnderscores() {
        Illustration.entries.forEach { assertTrue(it.drawable, Regex("ill_[a-z0-9_]+").matches(it.drawable)) }
    }

    @Test fun everyIllustrationMapsToItsOwnResource() {
        val ids = Illustration.entries.map { it.res }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it != 0 })
        assertEquals(R.drawable.ill_pair_exito, Illustration.PAIR_SUCCESS.res)
    }

    @Test fun noStrayImagesWithoutAnIllustrationEntry() {
        val declared = Illustration.entries.map { "${it.drawable}.webp" }.toSet()
        val files = dir.listFiles { f -> f.name.startsWith("ill_") }.orEmpty().map { it.name }.toSet()
        assertEquals(declared, files)
    }

    @Test fun emptyStatesCoverTheFiveScreensWithDistinctPictures() {
        assertEquals(5, EmptyState.entries.size)
        assertEquals(5, EmptyState.entries.map { it.illustration }.toSet().size)
        EmptyState.entries.forEach {
            assertTrue(stringEn(it.title).isNotBlank() && stringEn(it.body).isNotBlank())
        }
    }
}
