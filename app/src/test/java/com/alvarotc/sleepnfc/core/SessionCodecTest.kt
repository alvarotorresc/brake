package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionCodecTest {
    private fun roundTrip(list: List<LockSession>) = SessionCodec.decode(SessionCodec.encode(list))

    @Test fun roundTripsSessions() {
        val list = listOf(
            LockSession(1L, 2L, LockVia.CARD, "Default"),
            LockSession(1_700_000_000_000L, 1_700_000_100_000L, LockVia.APP, "Night"),
        )
        assertEquals(list, roundTrip(list))
    }

    @Test fun namesWithSeparatorsAndUnicodeSurvive() {
        val list = listOf(
            LockSession(1L, 2L, LockVia.CARD, "a|b;c,d\n\\e%"),
            LockSession(3L, 4L, LockVia.APP, "Sueño 😴 夜"),
            LockSession(5L, 6L, LockVia.APP, "\u001e\u001f\u001d mixed"),
        )
        assertEquals(list, roundTrip(list))
    }

    @Test fun emptyAndMissingDecodeToEmpty() {
        assertTrue(SessionCodec.decode(null).isEmpty())
        assertTrue(SessionCodec.decode("").isEmpty())
        assertEquals("", SessionCodec.encode(emptyList()))
    }

    @Test fun malformedRecordsAreSkipped() {
        val good = SessionCodec.encode(listOf(LockSession(1L, 2L, LockVia.APP, "x")))
        val bad = "junk;1|2|NOPE|n;a|2|CARD|n"
        assertEquals(1, SessionCodec.decode("$bad;$good").size)
    }
}
