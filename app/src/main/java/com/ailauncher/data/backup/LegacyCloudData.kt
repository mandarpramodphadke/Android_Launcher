package com.ailauncher.data.backup

import android.content.Context
import java.io.File

/**
 * 1.9 removed Google sign-in, Firebase and the cloud backup. What they left on phones that used
 * them goes too: the signed-in profile (name, email, photo link), Firebase Auth's saved sign-in,
 * its installation ID and heartbeat, and Firestore's offline cache.
 */
internal object LegacyCloudData {

    private const val PROFILE_STORE = "datastore/user_profile.preferences_pb"
    private val SHARED_PREF_PREFIXES = listOf("com.google.firebase", "com.google.android.gms", "FirebaseHeartBeat", "FirebaseAppHeartBeat")
    private val FILE_PREFIXES = listOf("PersistedInstallation", "generatefid.lock")
    private val DATABASE_PREFIXES = listOf("firestore.")

    fun isLegacySharedPrefs(fileName: String): Boolean = SHARED_PREF_PREFIXES.any(fileName::startsWith)

    fun isLegacyFile(fileName: String): Boolean = FILE_PREFIXES.any(fileName::startsWith)

    fun isLegacyDatabase(fileName: String): Boolean = DATABASE_PREFIXES.any(fileName::startsWith)

    /** Deletes it all; cheap when there is nothing left (a few directory listings). */
    fun delete(context: Context) {
        File(context.filesDir, PROFILE_STORE).delete()
        context.filesDir.listFiles()?.filter { isLegacyFile(it.name) }?.forEach { it.deleteRecursively() }
        File(context.applicationInfo.dataDir, "shared_prefs").listFiles()
            ?.filter { it.name.endsWith(".xml") && isLegacySharedPrefs(it.name) }
            ?.forEach { context.deleteSharedPreferences(it.name.removeSuffix(".xml")) }
        context.databaseList()
            .filter { isLegacyDatabase(it) && !it.endsWith("-journal") && !it.endsWith("-wal") && !it.endsWith("-shm") }
            .forEach { context.deleteDatabase(it) }
    }
}
