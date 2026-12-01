package com.ailauncher.data.profile

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.ailauncher.domain.model.ModelFileState
import com.ailauncher.domain.profile.ProfileCodec
import com.ailauncher.domain.profile.ProfileFile
import com.ailauncher.domain.repository.ModelRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/** One recovery snapshot on the phone. */
data class SnapshotInfo(val name: String, val reason: String, val atMillis: Long, val sizeBytes: Long)

/** Encrypts snapshots at rest; the Keystore version on phones, a plain one in JVM tests. */
interface SnapshotCipher {
    fun encrypt(plain: ByteArray): ByteArray
    fun decrypt(data: ByteArray): ByteArray
}

/**
 * AES-256-GCM with a key that lives in the Android Keystore (it never leaves the secure hardware
 * where the phone has it, and is deleted with the app). The file is the 12-byte nonce, then the
 * ciphertext and tag.
 */
@Singleton
class KeystoreSnapshotCipher @Inject constructor() : SnapshotCipher {
    private fun key(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    override fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun decrypt(data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(0, 12))) }
        return cipher.doFinal(data, 12, data.size - 12)
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "ai_launcher_profile_snapshots"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

/**
 * USER_PROFILE: recovery snapshots, taken before every import and reset, in the app's no-backup
 * folder (never in Android's backup or a phone transfer), encrypted, newest [KEEP] kept.
 */
@Singleton
class ProfileSnapshotStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cipher: SnapshotCipher,
) {
    private val dir: File get() = File(context.noBackupFilesDir, "profile-snapshots").apply { mkdirs() }

    suspend fun save(reason: String, profile: ProfileFile, now: Long = System.currentTimeMillis()): String = withContext(Dispatchers.IO) {
        val name = "snapshot-$now-${reason.lowercase().replace(Regex("[^a-z]+"), "-").trim('-')}"
        File(dir, "$name.bin").writeBytes(cipher.encrypt(ProfileCodec.toJson(profile).toByteArray(Charsets.UTF_8)))
        list().drop(KEEP).forEach { delete(it.name) }
        name
    }

    suspend fun list(): List<SnapshotInfo> = withContext(Dispatchers.IO) {
        dir.listFiles { f -> f.name.startsWith("snapshot-") && f.name.endsWith(".bin") }.orEmpty().mapNotNull { f ->
            val name = f.name.removeSuffix(".bin")
            val parts = name.removePrefix("snapshot-").split('-', limit = 2)
            val at = parts.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
            SnapshotInfo(name, parts.getOrNull(1)?.replace('-', ' ')?.replaceFirstChar { it.uppercase() } ?: "Snapshot", at, f.length())
        }.sortedByDescending { it.atMillis }
    }

    /** Null when the snapshot is gone or can't be read (its key went with a previous install). */
    suspend fun load(name: String): ProfileFile? = withContext(Dispatchers.IO) {
        if (!name.matches(Regex("snapshot-[0-9]+-[a-z-]*"))) return@withContext null
        val file = File(dir, "$name.bin").takeIf { it.isFile } ?: return@withContext null
        runCatching { ProfileCodec.fromJson(cipher.decrypt(file.readBytes()).toString(Charsets.UTF_8)) }.getOrNull()
    }

    suspend fun delete(name: String) = withContext(Dispatchers.IO) {
        if (name.matches(Regex("snapshot-[0-9]+-[a-z-]*"))) File(dir, "$name.bin").delete()
    }

    private companion object {
        const val KEEP = 3
    }
}

/** USER_PROFILE: what is installed here, from the package manager and the model repository. */
@Singleton
class AndroidProfileEnvironment @Inject constructor(
    @ApplicationContext private val context: Context,
    private val models: ModelRepository,
) : ProfileEnvironment {
    override suspend fun installedPackages(): Set<String> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(intent, 0)
        }
        list.mapTo(HashSet()) { it.activityInfo.packageName }
    }

    override suspend fun iconPacks(): Set<String> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        ICON_PACK_ACTIONS.flatMapTo(HashSet()) { action ->
            val intent = Intent(action)
            val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            list.map { it.activityInfo.packageName }
        }
    }

    override suspend fun models(): Set<String> =
        models.options.first().filter { it.state is ModelFileState.Ready }.mapTo(HashSet()) { it.spec.id }

    private companion object {
        val ICON_PACK_ACTIONS = listOf("org.adw.launcher.THEMES", "com.gau.go.launcherex.theme", "com.novalauncher.THEME", "com.teslacoilsw.launcher.THEME", "app.lawnchair.icons.THEMED_ICON")
    }
}
