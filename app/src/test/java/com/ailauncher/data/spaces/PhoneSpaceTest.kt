package com.ailauncher.data.spaces

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.ailauncher.data.preferences.decodePhoneSpace
import com.ailauncher.data.preferences.toLauncherSettings
import com.ailauncher.data.preferences.writeLauncherSettings
import com.ailauncher.domain.model.FoundScreen
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.PersonalSections
import com.ailauncher.domain.model.SpaceEntry
import com.ailauncher.domain.model.SpaceMaker
import com.ailauncher.domain.model.SpaceRules
import com.ailauncher.domain.profile.ProfileSettingsMap
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** PHONE_SPACES (1.31): which screens are offered to open the phone maker's private space, and how the choice is kept. */
class PhoneSpaceTest {

    private fun screen(pkg: String, cls: String, label: String = "", exported: Boolean = true, enabled: Boolean = true, locked: Boolean = false) =
        FoundScreen(pkg, cls, label, exported, enabled, locked)

    @Test
    fun theMakerIsKnownByItsManufacturerName() {
        assertThat(SpaceRules.makerFor("vivo")).isEqualTo(SpaceMaker.VIVO)
        assertThat(SpaceRules.makerFor(" VIVO ")).isEqualTo(SpaceMaker.VIVO)
        assertThat(SpaceRules.makerFor("Google")).isNull()
        assertThat(SpaceRules.SPACE_PACKAGES).containsAtLeast("com.vivo.xspace", "com.vivo.privacylauncher")
    }

    @Test
    fun onlyScreensOtherAppsMayOpenAreOffered() {
        val found = listOf(
            screen("com.vivo.xspace", "com.vivo.xspace.ui.EnterSpaceActivity"),
            screen("com.vivo.xspace", "com.vivo.xspace.ui.InnerActivity", exported = false),
            screen("com.vivo.xspace", "com.vivo.xspace.ui.SwitchActivity", locked = true),
            screen("com.vivo.privacylauncher", "com.vivo.privacylauncher.Launcher", enabled = false),
        )
        assertThat(SpaceRules.candidates(found).map { it.entry.shortName }).containsExactly("EnterSpaceActivity")
    }

    @Test
    fun theWayInComesFirstThenTheSpaceAppsThenSettings() {
        val found = listOf(
            screen("com.android.settings", "com.android.settings.PrivacySettingsActivity", "Security & privacy"),
            screen("com.vivo.xspace", "com.vivo.xspace.ui.AboutActivity"),
            screen("com.vivo.xspace", "com.vivo.xspace.ui.XSpaceEntryActivity", "Private space"),
        )
        val offered = SpaceRules.candidates(found)
        assertThat(offered.map { it.entry.shortName }).containsExactly("XSpaceEntryActivity", "AboutActivity", "PrivacySettingsActivity").inOrder()
        assertThat(offered.first().likely).isTrue()
        assertThat(offered.first().fromSpaceApp).isTrue()
        assertThat(offered.last().fromSpaceApp).isFalse()
        assertThat(offered.last().likely).isFalse()
    }

    @Test
    fun settingsScreensMustMentionASpace() {
        assertThat(SpaceRules.mentionsSpace("com.android.settings.PrivateSpaceActivity")).isTrue()
        assertThat(SpaceRules.mentionsSpace("com.android.settings.Settings\$PrivacyDashboardActivity")).isTrue()
        assertThat(SpaceRules.mentionsSpace("com.vivo.settings.SecondSpaceActivity")).isTrue()
        assertThat(SpaceRules.mentionsSpace("com.android.settings.PrivateDnsModeDialogActivity")).isFalse()
        assertThat(SpaceRules.mentionsSpace("com.android.settings.wifi.WifiSettingsActivity")).isFalse()
        val found = listOf(
            screen("com.android.settings", "com.android.settings.wifi.WifiSettingsActivity"),
            screen("com.android.settings", "com.android.settings.PrivateSpaceActivity"),
        )
        assertThat(SpaceRules.candidates(found).map { it.entry.shortName }).containsExactly("PrivateSpaceActivity")
    }

    @Test
    fun screensWithoutALabelGetAReadableName() {
        assertThat(SpaceRules.readable("com.vivo.xspace.ui.XSpaceEntryActivity")).isEqualTo("Xspace entry")
        assertThat(SpaceRules.readable("a.b.Enter_private_spaceActivity")).isEqualTo("Enter private space")
        val offered = SpaceRules.candidates(listOf(screen("com.vivo.xspace", "com.vivo.xspace.SwitchUserActivity")))
        assertThat(offered.single().entry.label).isEqualTo("Switch user")
        assertThat(offered.single().entry.key).isEqualTo("com.vivo.xspace/com.vivo.xspace.SwitchUserActivity")
    }

    @Test
    fun atMostAFewScreensAreOfferedAndEachOnce() {
        val many = (1..30).map { screen("com.vivo.xspace", "com.vivo.xspace.Screen${it}Activity") }
        val offered = SpaceRules.candidates(many + many.first())
        assertThat(offered).hasSize(SpaceRules.MAX_CANDIDATES)
        assertThat(offered.map { it.entry.key }.toSet()).hasSize(SpaceRules.MAX_CANDIDATES)
    }

    @Test
    fun theChoiceIsKeptOnThisPhoneAndLeftOutOfLooks() {
        val entry = SpaceEntry("com.vivo.xspace", "com.vivo.xspace.ui.EnterSpaceActivity", "Private space")
        val settings = LauncherSettings(phoneSpace = entry)
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings().phoneSpace).isEqualTo(entry)
        // Nothing chosen: nothing stored, so older versions read nothing new.
        val plain = mutablePreferencesOf().apply { writeLauncherSettings(LauncherSettings()) }
        assertThat(plain.asMap().keys.map { it.name }).doesNotContain("phone_space")
        assertThat(decodePhoneSpace("not json")).isNull()
        assertThat(decodePhoneSpace("""{"packageName":"","className":"x"}""")).isNull()
        // It names a screen on this phone, so undo, reset, looks and profile exports never carry it.
        assertThat(PersonalSections.OUTSIDE).contains("phoneSpace")
        assertThat(ProfileSettingsMap.EXCLUDED).contains("phoneSpace")
    }
}
