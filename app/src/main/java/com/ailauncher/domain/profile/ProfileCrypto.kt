package com.ailauncher.domain.profile

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * USER_PROFILE: an encrypted profile. PBKDF2-HMAC-SHA256 (600,000 iterations) turns the
 * passphrase and a random 16-byte salt into an AES-256 key; AES-GCM with a random 12-byte nonce
 * encrypts the JSON or XML file. The visible header (format, payload format, profile name, date,
 * schema, categories) is authenticated data: changing any of it makes decryption fail. The
 * passphrase is never stored anywhere.
 */
object ProfileCrypto {
    const val FORMAT = "ailauncher-profile-encrypted"
    const val VERSION = 1
    const val KDF = "PBKDF2WithHmacSHA256"
    const val CIPHER = "AES/GCM/NoPadding"
    const val DEFAULT_ITERATIONS = 600_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    /** Fewer would be too weak; more than this is a malicious file trying to hang the phone. */
    private val ITERATION_RANGE = 100_000..5_000_000

    @Serializable
    data class Header(
        @SerialName("profile_name") val profileName: String,
        @SerialName("exported_at") val exportedAt: String,
        @SerialName("schema_version") val schemaVersion: Int,
        val categories: List<String>,
    )

    @Serializable
    data class Envelope(
        val format: String = FORMAT,
        val version: Int = VERSION,
        /** "json" or "xml": what the ciphertext holds. */
        @SerialName("payload_format") val payloadFormat: String,
        val header: Header,
        val kdf: String = KDF,
        val iterations: Int,
        val cipher: String = CIPHER,
        val salt: String,
        val iv: String,
        val ciphertext: String,
    )

    class WrongPassphraseException : GeneralSecurityException("Wrong passphrase, or the file was changed or damaged.")

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun encrypt(plaintext: String, payloadFormat: ProfileFormat, header: Header, passphrase: CharArray, iterations: Int = DEFAULT_ITERATIONS): String {
        require(payloadFormat.importable) { "Only JSON and XML profiles can be encrypted" }
        require(passphrase.isNotEmpty()) { "The passphrase is empty" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val payload = payloadFormat.name.lowercase()
        val cipher = Cipher.getInstance(CIPHER).apply {
            init(Cipher.ENCRYPT_MODE, key(passphrase, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
            updateAAD(aad(payload, header))
        }
        val encoder = Base64.getEncoder()
        val envelope = Envelope(
            payloadFormat = payload,
            header = header,
            iterations = iterations,
            salt = encoder.encodeToString(salt),
            iv = encoder.encodeToString(iv),
            ciphertext = encoder.encodeToString(cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))),
        )
        return json.encodeToString(Envelope.serializer(), envelope)
    }

    fun readEnvelope(text: String): Envelope {
        val envelope = runCatching { json.decodeFromString(Envelope.serializer(), text) }.getOrElse { throw ProfileException("The encrypted profile is damaged.") }
        if (envelope.format != FORMAT) throw ProfileException("This isn't an encrypted AI Launcher profile.")
        if (envelope.version > VERSION) throw ProfileException("This profile was encrypted by a newer version of AI Launcher.")
        if (envelope.kdf != KDF || envelope.cipher != CIPHER) throw ProfileException("Unsupported encryption (${envelope.kdf}, ${envelope.cipher}).")
        if (envelope.iterations !in ITERATION_RANGE) throw ProfileException("The encrypted profile's settings look wrong.")
        if (envelope.payloadFormat !in setOf("json", "xml")) throw ProfileException("The encrypted profile holds an unknown format.")
        return envelope
    }

    /** The decrypted JSON or XML, and which it is. */
    fun decrypt(envelope: Envelope, passphrase: CharArray): Pair<ProfileFormat, String> {
        val decoder = Base64.getDecoder()
        val (salt, iv, data) = runCatching { Triple(decoder.decode(envelope.salt), decoder.decode(envelope.iv), decoder.decode(envelope.ciphertext)) }
            .getOrElse { throw ProfileException("The encrypted profile is damaged.") }
        if (salt.size != SALT_BYTES || iv.size != IV_BYTES) throw ProfileException("The encrypted profile is damaged.")
        val cipher = Cipher.getInstance(CIPHER).apply {
            init(Cipher.DECRYPT_MODE, key(passphrase, salt, envelope.iterations), GCMParameterSpec(TAG_BITS, iv))
            updateAAD(aad(envelope.payloadFormat, envelope.header))
        }
        val plain = try {
            cipher.doFinal(data)
        } catch (_: GeneralSecurityException) {
            throw WrongPassphraseException()
        }
        val format = if (envelope.payloadFormat == "xml") ProfileFormat.XML else ProfileFormat.JSON
        return format to plain.toString(Charsets.UTF_8)
    }

    private fun aad(payloadFormat: String, header: Header): ByteArray =
        "$FORMAT:v$VERSION:$payloadFormat:${Json.encodeToString(Header.serializer(), header)}".toByteArray(Charsets.UTF_8)

    private fun key(passphrase: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
        return try {
            SecretKeySpec(SecretKeyFactory.getInstance(KDF).generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
