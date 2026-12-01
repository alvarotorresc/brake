package com.alvarotc.sleepnfc.core

import java.security.MessageDigest
import java.security.SecureRandom

/** Salted SHA-256 of a secret. Only this is ever persisted, never the secret itself. */
data class HashedSecret(val salt: String, val hash: String) {
    fun encode(): String = "$salt:$hash"

    companion object {
        fun decode(value: String): HashedSecret? {
            val parts = value.split(":")
            return if (parts.size == 2 && parts.all { it.isNotEmpty() }) HashedSecret(parts[0], parts[1]) else null
        }
    }
}

object SecretHasher {
    private val rng = SecureRandom()

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { rng.nextBytes(it) }

    fun hash(secret: ByteArray, salt: ByteArray = randomBytes(SALT_SIZE)): HashedSecret =
        HashedSecret(salt.toHex(), digest(salt, secret).toHex())

    /** Constant-time comparison of the hash of [secret] against [stored]. */
    fun verify(secret: ByteArray, stored: HashedSecret): Boolean {
        val salt = stored.salt.fromHexOrNull() ?: return false
        val expected = stored.hash.fromHexOrNull() ?: return false
        return MessageDigest.isEqual(digest(salt, secret), expected)
    }

    private fun digest(salt: ByteArray, secret: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").apply {
            update(salt)
            update(secret)
        }.digest()

    private const val SALT_SIZE = 16
}

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

internal fun String.fromHexOrNull(): ByteArray? {
    if (length % 2 != 0) return null
    return try {
        ByteArray(length / 2) { substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    } catch (e: NumberFormatException) {
        null
    }
}

/** Emergency codes: 3 groups of 4 characters, no ambiguous characters (0/O, 1/I/L). */
object EmergencyCodes {
    const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
    const val COUNT = 3
    private const val GROUPS = 3
    private const val GROUP_SIZE = 4
    private val rng = SecureRandom()

    fun generate(): String =
        (0 until GROUPS).joinToString("-") {
            (0 until GROUP_SIZE).map { ALPHABET[rng.nextInt(ALPHABET.length)] }.joinToString("")
        }

    /** Bytes that get hashed: upper-cased, only alphabet characters (dashes and spaces ignored). */
    fun normalize(input: String): ByteArray =
        input.uppercase().filter { it in ALPHABET }.toByteArray(Charsets.US_ASCII)
}
