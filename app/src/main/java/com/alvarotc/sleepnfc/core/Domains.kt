package com.alvarotc.sleepnfc.core

/** Hostname rules for the blocked-websites list and for reading the browser address bar. */
object Domains {
    private const val MAX_LENGTH = 253
    private val scheme = Regex("^https?://")
    private val whitespace = Regex("\\s+")
    private val label = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?$")

    /**
     * What the user types into the list: "https://www.Instagram.com/reels/" becomes "instagram.com".
     * Null when the result is not a plausible hostname.
     */
    fun normalize(raw: String): String? {
        val host = raw.trim().lowercase()
            .replace(scheme, "")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .removeSuffix(".")
            .removePrefix("www.")
        return host.takeIf(::isHostname)
    }

    /** The host a browser shows in its address bar, or null for a search query or any other non-URL text. */
    fun hostOf(barText: String): String? = normalize(barText)

    /** True when [host] is one of [blocked] or a subdomain of one. [blocked] must hold normalized domains. */
    fun isBlocked(host: String, blocked: Set<String>): Boolean =
        blocked.any { host == it || host.endsWith(".$it") }

    /** Firefox shows the URL first in its content description: "es.wikipedia.org/wiki/X. Search or enter address". */
    fun firefoxUrlFromDescription(desc: String): String? =
        desc.trim().split(whitespace).firstOrNull()?.removeSuffix(".")?.takeIf { it.isNotEmpty() }

    private fun isHostname(host: String): Boolean =
        host.length <= MAX_LENGTH && host.contains('.') && host.split('.').all { label.matches(it) }
}
