package com.ailauncher.presentation.hub

import androidx.compose.ui.text.font.FontFamily
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.HomeLayout
import com.ailauncher.domain.model.HomePart
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.look
import com.ailauncher.domain.ui.FeatureCatalog
import com.ailauncher.domain.ui.FeatureDestination
import com.ailauncher.presentation.theme.effectiveTheme
import com.ailauncher.presentation.theme.typographyFor
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The Feature Hub's catalogue, home layouts and the technical themes' gating (TECH_UI, 1.15). */
class FeatureCatalogTest {

    @Test
    fun everyFeatureNamesARealFlagAndAUniqueKey() {
        val features = FeatureCatalog.features
        assertThat(features.map { it.key }).containsNoDuplicates()
        features.mapNotNull { it.flag }.forEach { flag ->
            assertThat(flagOn(flag)).isNotNull()
            // The name is the BuildConfig field's, so the hub can't drift from the build.
            assertThat(BuildConfig::class.java.getField(flag).getBoolean(null)).isEqualTo(flagOn(flag))
        }
        // Every destination the hub can open is used by at least one feature.
        assertThat(features.map { it.destination }.toSet()).containsAtLeast(FeatureDestination.QUICK_CONTROLS, FeatureDestination.PROFILE, FeatureDestination.ROUTINES)
    }

    @Test
    fun theFullVersionHasEveryFeature() {
        val available = FeatureCatalog.features.count { it.available() }
        if (BuildConfig.TECH_UI) assertThat(available).isEqualTo(FeatureCatalog.features.size) else assertThat(available).isLessThan(FeatureCatalog.features.size)
    }

    @Test
    fun searchMatchesTitlesDescriptionsAndAreas() {
        assertThat(FeatureCatalog.search("").size).isEqualTo(FeatureCatalog.features.size)
        assertThat(FeatureCatalog.search("routine").map { it.key }).contains("routines")
        assertThat(FeatureCatalog.search("PRIVACY").map { it.key }).containsAtLeast("profile", "privacy_data")
        assertThat(FeatureCatalog.search("flashlight").map { it.key }).containsExactly("quick_controls")
        assertThat(FeatureCatalog.search("zzz")).isEmpty()
    }

    @Test
    fun layoutsPickTheirPartsUntilTheUserChangesThem() {
        assertThat(LauncherSettings().visibleHomeParts()).isEqualTo(HomeLayout.STANDARD.parts)
        assertThat(LauncherSettings(homeLayout = HomeLayout.DASHBOARD).visibleHomeParts()).contains(HomePart.STATUS_LINE)
        assertThat(LauncherSettings(homeLayout = HomeLayout.FOCUS).visibleHomeParts()).isEmpty()
        assertThat(LauncherSettings(homeLayout = HomeLayout.FOCUS, homeParts = setOf(HomePart.PAGE_INDICATOR)).visibleHomeParts()).containsExactly(HomePart.PAGE_INDICATOR)
    }

    @Test
    fun technicalThemesAreGatedAndTerminalIsMonospace() {
        assertThat(AppTheme.TECHNICAL).hasSize(6)
        AppTheme.TECHNICAL.forEach { theme ->
            assertThat(effectiveTheme(theme, techUi = true)).isEqualTo(theme)
            assertThat(effectiveTheme(theme, techUi = false)).isEqualTo(AppTheme.CLASSIC)
        }
        assertThat(effectiveTheme(AppTheme.NEON, techUi = false)).isEqualTo(AppTheme.NEON)
        assertThat(typographyFor(AppTheme.TERMINAL.look.type).bodyMedium.fontFamily).isEqualTo(FontFamily.Monospace)
        assertThat(typographyFor(AppTheme.GRAPHITE.look.type).bodyMedium.fontFamily).isNotEqualTo(FontFamily.Monospace)
    }
}
