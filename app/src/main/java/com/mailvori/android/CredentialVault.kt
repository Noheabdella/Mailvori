package com.mailvori.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.mailvori.model.CredentialEnvelope
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Local encrypted credential storage. No plaintext files, backups or logging.
 * Call on an I/O worker. Callers must erase returned secret byte arrays.
 * This vault does not persist email bodies, drafts or account configuration.
 */
class CredentialVault(context: Context) {
    private val directory = File(context.applicationContext.noBackupFilesDir, "credentials-v1")

    private fun identifier(accountId: String): String {
        require(accountId.length in 1..256 && accountId.isNotBlank() &&
            accountId.none { it.isISOControl() })
        return MessageDigest.getInstance("SHA-256")
            .digest(accountId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    // android.util.AtomicFile does not expose exists() in the public SDK.
    // A legacy backup is also a committed record; openRead restores it.
    private fun hasEnvelope(file: AtomicFile): Boolean =
        file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()

    private fun key(alias: String, create: Boolean): SecretKey {
        val store = keyStore()
        val existing = store.getKey(alias, null)
        if (existing != null) return existing as? SecretKey ?: error("Unexpected key type")
        check(create) { "Credential key unavailable; remove account and reconfigure" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build())
        }.generateKey()
    }

    fun save(accountId: String, secret: ByteArray) = synchronized(lock) {
        require(secret.size in 1..CredentialEnvelope.MAX_SECRET_BYTES)
        val id = identifier(accountId)
        check(directory.isDirectory || directory.mkdirs()) { "Credential directory unavailable" }
        val file = AtomicFile(File(directory, id))
        val alias = "mailvori.credential.v1." + id
        val envelope = CredentialEnvelope.seal(accountId, key(alias, !hasEnvelope(file)), secret)
        val stream = file.startWrite()
        try {
            stream.write(envelope)
            file.finishWrite(stream)
        } catch (failure: Throwable) {
            file.failWrite(stream)
            throw failure
        }
    }

    fun read(accountId: String): ByteArray? = synchronized(lock) {
        val id = identifier(accountId)
        val file = AtomicFile(File(directory, id))
        if (!hasEnvelope(file)) return@synchronized null
        val envelope = file.openRead().use { stream ->
            val buffer = ByteArray(CredentialEnvelope.MAX_ENVELOPE_BYTES + 1)
            var size = 0
            while (size < buffer.size) {
                val count = stream.read(buffer, size, buffer.size - size)
                if (count < 0) break
                size += count
            }
            require(size <= CredentialEnvelope.MAX_ENVELOPE_BYTES) { "Credential envelope too large" }
            buffer.copyOf(size)
        }
        CredentialEnvelope.open(accountId, key("mailvori.credential.v1." + id, false), envelope)
    }

    fun remove(accountId: String) = synchronized(lock) {
        val id = identifier(accountId)
        // Delete key first, so residual ciphertext cannot be decrypted.
        keyStore().deleteEntry("mailvori.credential.v1." + id)
        AtomicFile(File(directory, id)).delete()
    }

    private companion object {
        val lock = Any()
    }
}
