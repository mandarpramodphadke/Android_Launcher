package com.ailauncher.data.backup

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LegacyCloudDataTest {

    @Test
    fun picksOnlyWhatFirebaseAndSignInLeftBehind() {
        assertThat(LegacyCloudData.isLegacySharedPrefs("com.google.firebase.auth.api.Store.W0RFRkFVTFRd.xml")).isTrue()
        assertThat(LegacyCloudData.isLegacySharedPrefs("FirebaseHeartBeatW0RFRkFVTFRd.xml")).isTrue()
        assertThat(LegacyCloudData.isLegacyFile("PersistedInstallation.W0RFRkFVTFRd.json")).isTrue()
        assertThat(LegacyCloudData.isLegacyDatabase("firestore.%5BDEFAULT%5D.ai-launcher.%28default%29")).isTrue()
    }

    @Test
    fun leavesTheLaunchersOwnDataAlone() {
        // WorkManager, Room and the models must survive the cleanup.
        assertThat(LegacyCloudData.isLegacySharedPrefs("androidx.work.util.preferences.xml")).isFalse()
        assertThat(LegacyCloudData.isLegacyDatabase("ai_launcher.db")).isFalse()
        assertThat(LegacyCloudData.isLegacyDatabase("androidx.work.workdb")).isFalse()
        assertThat(LegacyCloudData.isLegacyFile("models")).isFalse()
        assertThat(LegacyCloudData.isLegacyFile("datastore")).isFalse()
    }
}
