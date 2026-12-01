package com.alvarotc.sleepnfc

import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import java.io.IOException

/** NDEF record with a custom MIME type carrying a 32-byte secret. Tags are never made read-only. */
object NfcCodec {
    const val MIME = "application/vnd.com.alvarotc.sleepnfc"
    const val SECRET_SIZE = 32

    enum class WriteResult { OK, READ_ONLY, TOO_SMALL, UNSUPPORTED, IO_ERROR, VERIFY_FAILED }

    fun message(secret: ByteArray): NdefMessage = NdefMessage(arrayOf(NdefRecord.createMime(MIME, secret)))

    fun secretFrom(message: NdefMessage?): ByteArray? {
        val record = message?.records?.firstOrNull {
            it.tnf == NdefRecord.TNF_MIME_MEDIA && String(it.type, Charsets.US_ASCII) == MIME
        } ?: return null
        return record.payload.takeIf { it.size == SECRET_SIZE }
    }

    /** Blocking. Returns null for non-NDEF tags, other formats or I/O errors. */
    fun read(tag: Tag): ByteArray? {
        val ndef = Ndef.get(tag) ?: return null
        return try {
            ndef.connect()
            secretFrom(ndef.ndefMessage ?: ndef.cachedNdefMessage)
        } catch (e: IOException) {
            null
        } catch (e: FormatException) {
            null
        } finally {
            try {
                ndef.close()
            } catch (_: IOException) {
            }
        }
    }

    /** Blocking. Writes [secret] and reads it back to verify. */
    fun write(tag: Tag, secret: ByteArray): WriteResult {
        val msg = message(secret)
        return try {
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.use {
                    it.connect()
                    if (!it.isWritable) return WriteResult.READ_ONLY
                    if (it.maxSize < msg.byteArrayLength) return WriteResult.TOO_SMALL
                    it.writeNdefMessage(msg)
                }
            } else {
                val fmt = NdefFormatable.get(tag) ?: return WriteResult.UNSUPPORTED
                fmt.use {
                    it.connect()
                    it.format(msg)
                }
            }
            val back = read(tag)
            if (back != null && back.contentEquals(secret)) WriteResult.OK else WriteResult.VERIFY_FAILED
        } catch (e: IOException) {
            WriteResult.IO_ERROR
        } catch (e: FormatException) {
            WriteResult.IO_ERROR
        }
    }
}
