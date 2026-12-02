package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainsTest {
    // --- normalize ---

    @Test fun normalizeStripsSchemeWwwPathAndCase() {
        assertEquals("instagram.com", Domains.normalize("https://www.Instagram.com/reels/"))
    }

    @Test fun normalizeKeepsPlainDomains() {
        assertEquals("x.com", Domains.normalize("x.com"))
        assertEquals("m.youtube.com", Domains.normalize("m.youtube.com"))
    }

    @Test fun normalizeStripsHttpSchemeQueryFragmentPortAndTrailingDot() {
        assertEquals("x.com", Domains.normalize("http://x.com?q=1"))
        assertEquals("x.com", Domains.normalize("x.com#top"))
        assertEquals("x.com", Domains.normalize("x.com:8080/a"))
        assertEquals("x.com", Domains.normalize("x.com."))
        assertEquals("x.com", Domains.normalize("  X.com/  "))
    }

    @Test fun normalizeOnlyDropsOneWww() {
        assertEquals("www.x.com", Domains.normalize("www.www.x.com"))
    }

    @Test fun normalizeRejectsNonHostnames() {
        assertNull(Domains.normalize("hola"))
        assertNull(Domains.normalize(""))
        assertNull(Domains.normalize("   "))
        assertNull(Domains.normalize("www.com"))
        assertNull(Domains.normalize("a..b"))
        assertNull(Domains.normalize(".x.com"))
        assertNull(Domains.normalize("x_y.com"))
        assertNull(Domains.normalize("-x.com"))
        assertNull(Domains.normalize("x-.com"))
        assertNull(Domains.normalize("ñandu.com"))
        assertNull(Domains.normalize("gatos negros"))
    }

    @Test fun normalizeLimitsHostsTo253Chars() {
        val label = "a".repeat(63)
        val tooLong = "$label.$label.$label.${"a".repeat(63)}.com" // 259 chars
        assertNull(Domains.normalize(tooLong))
        val justFits = "$label.$label.$label.${"a".repeat(57)}.com" // 253 chars
        assertEquals(253, justFits.length)
        assertEquals(justFits, Domains.normalize(justFits))
    }

    // --- hostOf ---

    @Test fun hostOfReadsWhatBrowsersShow() {
        assertEquals("es.wikipedia.org", Domains.hostOf("es.wikipedia.org/wiki/Wikipedia:Portada"))
        assertEquals("x.com", Domains.hostOf("https://x.com/home"))
        assertEquals("x.com", Domains.hostOf("x.com"))
    }

    @Test fun hostOfIsNullForSearchQueries() {
        assertNull(Domains.hostOf("gatos negros"))
        assertNull(Domains.hostOf("gatos"))
        assertNull(Domains.hostOf("Search or type URL"))
        assertNull(Domains.hostOf(""))
    }

    // --- isBlocked ---

    @Test fun isBlockedMatchesExactDomainAndSubdomains() {
        val blocked = setOf("youtube.com")
        assertTrue(Domains.isBlocked("youtube.com", blocked))
        assertTrue(Domains.isBlocked("m.youtube.com", blocked))
        assertTrue(Domains.isBlocked("a.b.youtube.com", blocked))
    }

    @Test fun isBlockedDoesNotMatchLookalikesOrParents() {
        val blocked = setOf("youtube.com")
        assertFalse(Domains.isBlocked("notyoutube.com", blocked))
        assertFalse(Domains.isBlocked("youtube.com.evil.net", blocked))
        assertFalse(Domains.isBlocked("com", blocked))
        assertFalse(Domains.isBlocked("x.com", blocked))
    }

    @Test fun isBlockedIsFalseForEmptySet() {
        assertFalse(Domains.isBlocked("x.com", emptySet()))
    }

    // --- firefoxUrlFromDescription ---

    @Test fun firefoxDescriptionYieldsFirstTokenWithoutTrailingDot() {
        assertEquals(
            "es.wikipedia.org/wiki/Wikipedia:Portada",
            Domains.firefoxUrlFromDescription(" es.wikipedia.org/wiki/Wikipedia:Portada. Search or enter address"),
        )
    }

    @Test fun firefoxDescriptionDropsOnlyOneTrailingDot() {
        assertEquals("x.com.", Domains.firefoxUrlFromDescription("x.com.. Search"))
    }

    @Test fun firefoxDescriptionIsNullWhenBlank() {
        assertNull(Domains.firefoxUrlFromDescription(""))
        assertNull(Domains.firefoxUrlFromDescription("   "))
        assertNull(Domains.firefoxUrlFromDescription("."))
    }
}
