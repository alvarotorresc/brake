package com.alvarotc.sleepnfc.core

object Domains {
    /** A bare lowercase host from what the user typed, or null when it cannot be a domain. */
    fun normalize(raw: String): String? {
        val host = raw.trim().lowercase()
            .substringAfter("://")
            .substringBefore('/').substringBefore('?').substringBefore('#')
            .removePrefix("www.")
        if (host.isEmpty() || '.' !in host || host.startsWith('.') || host.endsWith('.') || host.any { it.isWhitespace() }) return null
        return host
    }
}
