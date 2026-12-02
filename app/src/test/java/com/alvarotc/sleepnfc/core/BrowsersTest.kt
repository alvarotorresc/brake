package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowsersTest {
    private val chrome = Browsers.specs.getValue("com.android.chrome")
    private val firefox = Browsers.specs.getValue("org.mozilla.firefox")

    @Test fun knownBrowsersAreInTheTable() {
        assertEquals(BrowserSpec("com.android.chrome:id/url_bar", ReadFrom.TEXT), chrome)
        assertEquals(BrowserSpec("com.brave.browser:id/url_bar", ReadFrom.TEXT), Browsers.specs["com.brave.browser"])
        assertEquals(BrowserSpec("ADDRESSBAR_URL_BOX", ReadFrom.FIRST_TOKEN_OF_DESCRIPTION), firefox)
        assertNull(Browsers.specs["com.google.android.youtube"])
    }

    @Test fun chromeReadsTheTextAsShown() {
        assertEquals(
            "es.wikipedia.org/wiki/Wikipedia:Portada",
            Browsers.urlFrom(chrome, "es.wikipedia.org/wiki/Wikipedia:Portada", "ignored"),
        )
    }

    @Test fun chromeTrimsAndRejectsBlankText() {
        assertEquals("x.com", Browsers.urlFrom(chrome, "  x.com \n", null))
        assertNull(Browsers.urlFrom(chrome, "", null))
        assertNull(Browsers.urlFrom(chrome, "   ", null))
        assertNull(Browsers.urlFrom(chrome, null, "x.com"))
    }

    @Test fun firefoxReadsTheFirstTokenOfTheDescription() {
        assertEquals(
            "es.wikipedia.org/wiki/Wikipedia:Portada",
            Browsers.urlFrom(firefox, "ignored", " es.wikipedia.org/wiki/Wikipedia:Portada. Search or enter address"),
        )
    }

    @Test fun firefoxIgnoresTheTextAndNeedsADescription() {
        assertNull(Browsers.urlFrom(firefox, "x.com", null))
        assertNull(Browsers.urlFrom(firefox, "x.com", "   "))
    }
}
