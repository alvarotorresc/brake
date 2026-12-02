package com.alvarotc.sleepnfc.core

import java.net.URLDecoder
import java.net.URLEncoder

/** Plain-text storage for sessions: `start|end|VIA|name;...`. The name is URL-encoded, so it never holds `|` or `;`. */
object SessionCodec {
    private const val RECORD = ";"
    private const val FIELD = "|"

    fun encode(sessions: List<LockSession>): String = sessions.joinToString(RECORD) {
        listOf(it.startMillis, it.endMillis, it.via.name, URLEncoder.encode(it.profileName, "UTF-8")).joinToString(FIELD)
    }

    fun decode(encoded: String?): List<LockSession> {
        if (encoded.isNullOrEmpty()) return emptyList()
        return encoded.split(RECORD).mapNotNull { rec ->
            val f = rec.split(FIELD)
            if (f.size != 4) return@mapNotNull null
            val start = f[0].toLongOrNull() ?: return@mapNotNull null
            val end = f[1].toLongOrNull() ?: return@mapNotNull null
            val via = runCatching { LockVia.valueOf(f[2]) }.getOrNull() ?: return@mapNotNull null
            val name = runCatching { URLDecoder.decode(f[3], "UTF-8") }.getOrNull() ?: return@mapNotNull null
            LockSession(start, end, via, name)
        }
    }
}
