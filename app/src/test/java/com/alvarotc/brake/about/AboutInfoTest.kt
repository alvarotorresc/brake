package com.alvarotc.brake.about

import com.alvarotc.brake.i18n.en
import com.alvarotc.brake.i18n.stringEn
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutInfoTest {
    private val folder = File("src/main/assets/${LicenseCatalog.FOLDER}")

    @Test fun versionLineShowsNameAndBuild() {
        assertEquals("1.4.0 (build 52)", AppVersion.format("1.4.0", 52).en())
        assertEquals("0.1.0 (build 1)", AppVersion.format("0.1.0", 1).en())
    }

    @Test fun parsesEntriesAndSkipsCommentsBlanksAndBrokenLines() {
        val text = """
            # a comment

            Phosphor Icons | MIT | phosphor.txt
              Okio|Apache-2.0|apache-2.0.txt
            only two | parts
            empty | | file.txt
            four | a | b | c
        """.trimIndent()
        assertEquals(
            listOf(LicenseEntry("Phosphor Icons", "MIT", "phosphor.txt"), LicenseEntry("Okio", "Apache-2.0", "apache-2.0.txt")),
            LicenseCatalog.parse(text),
        )
    }

    @Test fun realIndexListsTheFontsLibrariesAndSounds() {
        val entries = LicenseCatalog.parse(File(folder, LicenseCatalog.INDEX).readText())
        val names = entries.map { it.name }
        listOf("Phosphor Icons", "Fraunces", "Figtree", "Martian Mono", "Shizuku API", "libadb-android", "Conscrypt", "Sounds").forEach {
            assertTrue("missing $it", it in names)
        }
        assertTrue(names.any { it.startsWith("AndroidX") })
        assertTrue(names.any { it.startsWith("Jetpack Compose") })
        assertEquals(names.size, names.toSet().size)
    }

    @Test fun everyListedLicenceFileExistsAndIsNotEmpty() {
        for (e in LicenseCatalog.parse(File(folder, LicenseCatalog.INDEX).readText())) {
            val f = File(folder, e.file)
            assertTrue("${e.name}: ${e.file} is missing", f.isFile)
            assertTrue("${e.name}: ${e.file} is empty", f.length() > 200)
        }
    }

    @Test fun everyLicenceFileIsListed() {
        val listed = LicenseCatalog.parse(File(folder, LicenseCatalog.INDEX).readText()).map { it.file }.toSet()
        val onDisk = folder.listFiles().orEmpty().map { it.name }.filter { it != LicenseCatalog.INDEX }.toSet()
        assertEquals(emptySet<String>(), onDisk - listed)
    }

    @Test fun whatsNewIsShortAndPlain() {
        assertTrue(WhatsNew.items.size in 1..6)
        WhatsNew.items.map { stringEn(it) }.forEach {
            assertFalse(it.contains('—'))
            assertFalse(Regex("\\bcards?\\b", RegexOption.IGNORE_CASE).containsMatchIn(it))
        }
    }

    @Test fun linksAreHttps() {
        assertTrue(AboutLinks.WEBSITE.startsWith("https://"))
        assertTrue(AboutLinks.GITHUB.startsWith("https://"))
    }
}
