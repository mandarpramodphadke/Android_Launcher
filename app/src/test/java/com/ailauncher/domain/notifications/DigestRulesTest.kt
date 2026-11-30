package com.ailauncher.domain.notifications

import com.ailauncher.domain.model.LauncherSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DigestRulesTest {

    private val chosen = LauncherSettings(digestRetentionHours = 6, digestPaused = false, digestBlockedApps = setOf("com.bank"))

    @Test
    fun followsTheUsersChoicesWhenTheControlsAreOn() {
        val rules = chosen.digestRules(controls = true)
        assertThat(rules.retentionMillis).isEqualTo(6 * 3_600_000L)
        assertThat(rules.records("com.whatsapp")).isTrue()
        assertThat(rules.records("com.bank")).isFalse()
    }

    @Test
    fun pausingStopsRecordingFromEveryApp() {
        val rules = chosen.copy(digestPaused = true).digestRules(controls = true)
        assertThat(rules.records("com.whatsapp")).isFalse()
        assertThat(rules.records("com.bank")).isFalse()
        // What is already stored still expires on time.
        assertThat(rules.retentionMillis).isEqualTo(6 * 3_600_000L)
    }

    @Test
    fun withoutTheControlsEverythingIsKeptForADayAsBefore() {
        // The Play version for now: a backup from the full version must not change its behaviour.
        val rules = chosen.copy(digestPaused = true).digestRules(controls = false)
        assertThat(rules).isEqualTo(DigestRules())
        assertThat(rules.retentionMillis).isEqualTo(24 * 3_600_000L)
        assertThat(rules.records("com.bank")).isTrue()
    }

    @Test
    fun anUnknownRetentionFallsBackToADay() {
        assertThat(LauncherSettings(digestRetentionHours = 5).digestRules(controls = true).retentionMillis).isEqualTo(24 * 3_600_000L)
        assertThat(LauncherSettings(digestRetentionHours = 72).digestRules(controls = true).retentionMillis).isEqualTo(72 * 3_600_000L)
    }
}
