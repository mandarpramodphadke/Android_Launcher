package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CloneRulesTest {

    private val own = "com.ailauncher"

    private fun app(pkg: String, label: String, activity: String = "$pkg.Main") = AppInfo(
        componentKey = "$pkg/$activity",
        packageName = pkg,
        activityName = activity,
        systemLabel = label,
        customLabel = null,
        category = null,
        categorySource = null,
        isHidden = false,
        dockPosition = null,
        launchCount = 0,
        lastLaunchedAt = 0,
        isSystemApp = false,
        installedAt = 0,
        updatedAt = 0,
    )

    private fun clone(pkg: String, label: String) = ProfileApp(pkg, "$pkg.Main", label, profile = 10)

    @Test
    fun offersAppsNotYetClonedAndNeverItself() {
        val apps = listOf(
            app("com.whatsapp", "WhatsApp"),
            app("com.instagram.android", "instagram"),
            app(own, "AI Launcher"),
            app("com.google.android.youtube", "YouTube"),
            // Two launcher icons of one app: offered once.
            app("com.google.android.youtube", "YouTube Shorts", "com.google.android.youtube.Shorts"),
        )
        val space = OtherProfile(10, ProfileKind.CLONE_SPACE, paused = false, apps = listOf(clone("com.whatsapp", "WhatsApp"), clone(own, "AI Launcher")))
        assertThat(CloneRules.candidates(apps, space, own).map { it.packageName })
            .containsExactly("com.instagram.android", "com.google.android.youtube").inOrder()
        assertThat(CloneRules.candidates(apps, null, own).map { it.packageName })
            .containsExactly("com.instagram.android", "com.whatsapp", "com.google.android.youtube").inOrder()
    }

    @Test
    fun hidesItsOwnHelperInTheCloneSpace() {
        val space = OtherProfile(10, ProfileKind.CLONE_SPACE, paused = false, apps = listOf(clone("com.zeta", "zeta"), clone(own, "AI Launcher"), clone("com.alpha", "Alpha")))
        assertThat(CloneRules.shown(space, own).map { it.packageName }).containsExactly("com.alpha", "com.zeta").inOrder()
    }

    @Test
    fun appKeysDifferByProfile() {
        assertThat(ProfileApp("a", "a.Main", "A", 10).key).isNotEqualTo(ProfileApp("a", "a.Main", "A", 11).key)
    }

    @Test
    fun outcomesAndCommandsReadBackFromTheirCodes() {
        CloneOutcome.entries.forEach { assertThat(CloneOutcome.of(it.code)).isEqualTo(it) }
        assertThat(CloneOutcome.of(null)).isEqualTo(CloneOutcome.FAILED)
        assertThat(CloneOutcome.of("something new")).isEqualTo(CloneOutcome.FAILED)
        CloneCommand.entries.forEach { assertThat(CloneCommand.of(it.code)).isEqualTo(it) }
        assertThat(CloneCommand.of("format_phone")).isNull()
        assertThat(CloneCommand.of(null)).isNull()
    }

    @Test
    fun everyOutcomeHasAMessage() {
        CloneOutcome.entries.forEach { outcome ->
            assertThat(CloneRules.cloneMessage(outcome, "WhatsApp")).isNotEmpty()
            assertThat(CloneRules.removeMessage(outcome, "WhatsApp")).isNotEmpty()
        }
        assertThat(CloneRules.cloneMessage(CloneOutcome.DONE, "WhatsApp")).contains("WhatsApp")
        assertThat(CloneRules.removeMessage(CloneOutcome.DONE, "WhatsApp")).contains("original stays")
    }
}
