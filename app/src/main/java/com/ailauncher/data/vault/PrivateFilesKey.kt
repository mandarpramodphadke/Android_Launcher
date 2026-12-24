package com.ailauncher.data.vault

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.IOException
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The phone's key store no longer has the key that Private Space files were locked with. */
class PrivateFilesKeyLost : IOException("The key for Private Space files is gone")

/**
 * The vault key: 32 random bytes that encrypt every private file (see VaultCipher). It is
 * stored in [keyFile] sealed with an AES key that lives in the phone's key store (secure
 * hardware where the phone has it) and can't be copied off the phone. The key store key needs
 * no fingerprint or PIN of its own: with that, removing the screen lock would destroy every
 * file. The launcher asks for the fingerprint or PIN before it shows the files.
 *
 * key file = version (1) | iv (12) | AES-GCM(vault key) (32 + 16)
 */
internal class PrivateFilesKey(private val keyFile: File) {

    /** The vault key, creating one the first time. */
    fun loadOrCreate(): ByteArray {
        if (keyFile.exists()) return load()
        val key = ByteArray(32).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKey(create = true))
        val sealed = cipher.doFinal(key)
        val iv = cipher.iv
        check(iv.size == IV_SIZE) { "Unexpected IV size" }
        keyFile.parentFile?.mkdirs()
        val tmp = File(keyFile.path + ".tmp")
        tmp.outputStream().use { out ->
            out.write(VERSION)
            out.write(iv)
            out.write(sealed)
            out.fd.sync()
        }
        if (!tmp.renameTo(keyFile)) throw IOException("Couldn't save the key")
        return key
    }

    private fun load(): ByteArray {
        val bytes = keyFile.readBytes()
        if (bytes.size != 1 + IV_SIZE + 32 + 16 || bytes[0].toInt() != VERSION) throw IOException("Unknown key file")
        val wrapping = wrappingKey(create = false) ?: throw PrivateFilesKeyLost()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, wrapping, GCMParameterSpec(128, bytes, 1, IV_SIZE))
        return cipher.doFinal(bytes, 1 + IV_SIZE, bytes.size - 1 - IV_SIZE)
    }

    private fun wrappingKey(create: Boolean): SecretKey? {
        val store = KeyStore.getInstance(KEY_STORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        if (!create) return null
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val KEY_STORE = "AndroidKeyStore"
        const val ALIAS = "ai_launcher_private_files_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val VERSION = 1
        const val IV_SIZE = 12
    }
}
