import com.mailvori.model.CredentialEnvelope
import javax.crypto.KeyGenerator

fun checkCredentialEnvelope() {
    val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    val otherKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    val secret = "disposable fixture".toByteArray()
    val envelope = CredentialEnvelope.seal("a", key, secret)
    val decrypted = CredentialEnvelope.open("a", key, envelope)
    check(decrypted.contentEquals(secret))
    decrypted.fill(0)
    check(!envelope.contentEquals(secret))
    val second = CredentialEnvelope.seal("a", key, secret)
    check(!envelope.contentEquals(second))
    check(!envelope.copyOfRange(1, 13).contentEquals(second.copyOfRange(1, 13)))
    check(runCatching { CredentialEnvelope.open("b", key, envelope) }.isFailure)
    check(runCatching { CredentialEnvelope.open("a", otherKey, envelope) }.isFailure)
    for (offset in listOf(0, 1, 12, 13, envelope.lastIndex)) {
        val damaged = envelope.copyOf()
        damaged[offset] = (damaged[offset].toInt() xor 1).toByte()
        check(runCatching { CredentialEnvelope.open("a", key, damaged) }.isFailure)
    }
    check(runCatching { CredentialEnvelope.open("a", key, envelope.copyOf(12)) }.isFailure)
    check(runCatching { CredentialEnvelope.open("a", key, ByteArray(CredentialEnvelope.MAX_ENVELOPE_BYTES + 1)) }.isFailure)
    check(runCatching { CredentialEnvelope.seal("a", key, ByteArray(0)) }.isFailure)
    check(runCatching { CredentialEnvelope.seal("a", key, ByteArray(CredentialEnvelope.MAX_SECRET_BYTES + 1)) }.isFailure)
    check(runCatching { CredentialEnvelope.seal(" ", key, secret) }.isFailure)
    val max = ByteArray(CredentialEnvelope.MAX_SECRET_BYTES) { (it % 127).toByte() }
    val restored = CredentialEnvelope.open("a", key, CredentialEnvelope.seal("a", key, max))
    check(restored.contentEquals(max))
    restored.fill(0)
    max.fill(0)
    secret.fill(0)
    println("PASS credential envelope round-trip, randomized IV, account isolation, tampering and input bounds")
    println("NOT RUN: Android Keystore runtime and file persistence integration")
}
