package com.mailvori.model

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Versioned, bounded AES-GCM credential envelope.
 * Caller owns the key and must wipe secret byte arrays when finished.
 * Account identity is authenticated, preventing envelope substitution.
 */
object CredentialEnvelope {
    const val MAX_SECRET_BYTES = 4096
    private const val VERSION: Byte = 1
    private const val IV_BYTES = 12
    private const val TAG_BYTES = 16
    private const val HEADER_BYTES = 1 + IV_BYTES
    const val MAX_ENVELOPE_BYTES = HEADER_BYTES + MAX_SECRET_BYTES + TAG_BYTES

    private fun associatedData(accountId: String): ByteArray {
        require(accountId.length in 1..256 && accountId.isNotBlank() &&
            accountId.none { it.isISOControl() })
        return ("mailvori/credential/v1:" + accountId).toByteArray(StandardCharsets.UTF_8)
    }

    fun seal(accountId: String, key: SecretKey, secret: ByteArray): ByteArray {
        require(secret.size in 1..MAX_SECRET_BYTES)
        val aad = associatedData(accountId)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        check(iv.size == IV_BYTES) { "Unexpected GCM IV length" }
        cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(secret)
        return ByteBuffer.allocate(HEADER_BYTES + ciphertext.size)
            .put(VERSION).put(iv).put(ciphertext).array()
    }

    fun open(accountId: String, key: SecretKey, envelope: ByteArray): ByteArray {
        require(envelope.size in (HEADER_BYTES + TAG_BYTES + 1)..MAX_ENVELOPE_BYTES)
        require(envelope[0] == VERSION) { "Unsupported credential envelope" }
        val aad = associatedData(accountId)
        val iv = envelope.copyOfRange(1, HEADER_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BYTES * 8, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(envelope, HEADER_BYTES, envelope.size - HEADER_BYTES)
    }
}
