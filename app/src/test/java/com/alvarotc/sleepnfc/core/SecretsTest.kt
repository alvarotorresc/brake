package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretsTest {
    @Test fun hashVerifiesCorrectSecretOnly() {
        val h = SecretHasher.hash(CARD)
        assertTrue(SecretHasher.verify(CARD, h))
        assertFalse(SecretHasher.verify(OTHER_CARD, h))
        assertFalse(SecretHasher.verify(CARD.copyOf(31), h))
    }

    @Test fun hashIsSaltedAndDoesNotContainSecret() {
        val a = SecretHasher.hash(CARD)
        val b = SecretHasher.hash(CARD)
        assertNotEquals(a.salt, b.salt)
        assertNotEquals(a.hash, b.hash)
        assertEquals(64, a.hash.length)
        assertFalse(a.hash.contains(CARD.toHex()))
    }

    @Test fun knownSha256Vector() {
        val h = SecretHasher.hash("abc".toByteArray(), ByteArray(0))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", h.hash)
    }

    @Test fun malformedStoredHashNeverVerifies() {
        assertFalse(SecretHasher.verify(CARD, HashedSecret("zz", "00")))
        assertFalse(SecretHasher.verify(CARD, HashedSecret("00", "abc")))
    }

    @Test fun encodeDecodeRoundTrip() {
        val h = SecretHasher.hash(CARD)
        assertEquals(h, HashedSecret.decode(h.encode()))
        assertNull(HashedSecret.decode("garbage"))
        assertNotNull(HashedSecret.decode("aa:bb"))
    }

    @Test fun codesUseUnambiguousAlphabetAndAreUnique() {
        val set = (1..200).map { EmergencyCodes.generate() }
        assertTrue(set.all { it.length == 14 && it.count { ch -> ch == '-' } == 2 })
        assertTrue(set.none { code -> code.any { it in "01OIL" } })
        assertTrue(set.toSet().size > 190)
    }

    @Test fun normalizeIgnoresCaseDashesAndSpaces() {
        assertTrue(EmergencyCodes.normalize("abcd-efgh-jkmn").contentEquals(EmergencyCodes.normalize("ABCD EFGH JKMN")))
    }
}
