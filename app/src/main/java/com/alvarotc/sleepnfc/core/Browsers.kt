package com.alvarotc.sleepnfc.core

/** Where a browser keeps its URL inside the address bar node. */
enum class ReadFrom { TEXT, FIRST_TOKEN_OF_DESCRIPTION }

/** How to find a browser's address bar: its view id, and where the URL is read from. */
data class BrowserSpec(val urlBarViewId: String, val readFrom: ReadFrom)

/** Known browsers, keyed by package. Supporting a new browser is adding a row here. */
object Browsers {
    val specs: Map<String, BrowserSpec> = mapOf(
        "com.android.chrome" to BrowserSpec("com.android.chrome:id/url_bar", ReadFrom.TEXT),
        "com.brave.browser" to BrowserSpec("com.brave.browser:id/url_bar", ReadFrom.TEXT),
        "org.mozilla.firefox" to BrowserSpec("ADDRESSBAR_URL_BOX", ReadFrom.FIRST_TOKEN_OF_DESCRIPTION),
    )

    /** The raw URL text shown by the bar, or null when there is none. Parsing into a host is up to [Domains]. */
    fun urlFrom(spec: BrowserSpec, text: String?, description: String?): String? = when (spec.readFrom) {
        ReadFrom.TEXT -> text?.trim()?.takeIf { it.isNotEmpty() }
        ReadFrom.FIRST_TOKEN_OF_DESCRIPTION -> Domains.firefoxUrlFromDescription(description.orEmpty())
    }
}
