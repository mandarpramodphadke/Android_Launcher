package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ThemeStudioTest {

    @Test
    fun nullFieldsFollowTheTheme() {
        val studio = ThemeStudio()
        assertThat(studio.resolve(AppTheme.TERMINAL)).isEqualTo(ThemeLook(CardStyle.OUTLINED, CornerStyle.SHARP, TypeStyle.MONO, Density.COMPACT))
        assertThat(studio.resolve(AppTheme.LIQUID_GLASS).cards).isEqualTo(CardStyle.GLASS)
        assertThat(studio.resolve(AppTheme.STUDIO).type).isEqualTo(TypeStyle.EDITORIAL)
        assertThat(studio.resolve(AppTheme.CLASSIC)).isEqualTo(ThemeLook())
        // The user's choice wins over the theme's.
        val mine = ThemeStudio(cards = CardStyle.ELEVATED, type = TypeStyle.CONDENSED)
        assertThat(mine.resolve(AppTheme.TERMINAL).cards).isEqualTo(CardStyle.ELEVATED)
        assertThat(mine.resolve(AppTheme.TERMINAL).type).isEqualTo(TypeStyle.CONDENSED)
        assertThat(mine.resolve(AppTheme.TERMINAL).corners).isEqualTo(CornerStyle.SHARP)
    }

    @Test
    fun everyThemeHasALook() {
        AppTheme.entries.forEach { theme -> assertThat(ThemeStudio().resolve(theme)).isNotNull() }
        assertThat(AppTheme.entries.filter { it.darkByDefault }).containsExactly(AppTheme.CYBER_TECH, AppTheme.TERMINAL)
        assertThat(AppTheme.STUDIO_THEMES).containsExactly(AppTheme.LIQUID_GLASS, AppTheme.STUDIO)
    }

    @Test
    fun hexCodesParseAndPrint() {
        assertThat(ThemeStudio.parseHex("#1E88E5")).isEqualTo(0x1E88E5)
        assertThat(ThemeStudio.parseHex("1e88e5")).isEqualTo(0x1E88E5)
        assertThat(ThemeStudio.parseHex("#1E8")).isEqualTo(0x11EE88)
        assertThat(ThemeStudio.parseHex("#12345")).isNull()
        assertThat(ThemeStudio.parseHex("zzzzzz")).isNull()
        assertThat(ThemeStudio.hex(0x0A0B0C)).isEqualTo("#0A0B0C")
    }

    @Test
    fun cleanedKeepsValuesInRange() {
        val wild = ThemeStudio(accent = 0x7F1E88E5, surfaceOpacity = 250)
        assertThat(wild.cleaned().accent).isEqualTo(0x1E88E5)
        assertThat(wild.cleaned().surfaceOpacity).isEqualTo(ThemeStudio.MAX_OPACITY)
        assertThat(ThemeStudio(surfaceOpacity = 3).cleaned().surfaceOpacity).isEqualTo(ThemeStudio.MIN_OPACITY)
        assertThat(ThemeStudio().isDefault).isTrue()
        assertThat(ThemeStudio(motion = MotionLevel.REDUCED).isDefault).isFalse()
    }

    @Test
    fun aDraftRoundTripsAndMotionFollowsReduceMotion() {
        val settings = LauncherSettings(appTheme = AppTheme.STUDIO, themeMode = ThemeMode.LIGHT, iconShape = IconShape.CIRCLE, iconSizePercent = 110)
        val draft = ThemeDraft.from(settings)
        assertThat(draft.applyTo(settings)).isEqualTo(settings)
        // The older Reduce motion switch shows up as the Reduced level, and applying keeps them in step.
        val reduced = ThemeDraft.from(settings.copy(reduceMotion = true))
        assertThat(reduced.studio.motion).isEqualTo(MotionLevel.REDUCED)
        val minimal = draft.copy(studio = draft.studio.copy(motion = MotionLevel.MINIMAL)).applyTo(settings)
        assertThat(minimal.reduceMotion).isTrue()
        assertThat(draft.copy(iconSizePercent = 300).applyTo(settings).iconSizePercent).isEqualTo(LauncherSettings.MAX_ICON_SIZE)
    }

    @Test
    fun presetsAndResetKeepTheMotionLevel() {
        val draft = ThemeDraft.from(LauncherSettings()).let { it.copy(studio = it.studio.copy(motion = MotionLevel.MINIMAL, accent = 0x123456)) }
        val glass = draft.with(ThemePreset.byId("liquid_glass")!!)
        assertThat(glass.theme).isEqualTo(AppTheme.LIQUID_GLASS)
        assertThat(glass.studio.motion).isEqualTo(MotionLevel.MINIMAL)
        assertThat(glass.studio.accent).isNull()
        val terminal = draft.with(ThemePreset.byId("system_terminal")!!)
        assertThat(terminal.mode).isEqualTo(ThemeMode.DARK)
        val reset = draft.reset()
        assertThat(reset.studio).isEqualTo(ThemeStudio(motion = MotionLevel.MINIMAL))
        assertThat(ThemePreset.ALL.map { it.id }.toSet()).hasSize(ThemePreset.ALL.size)
    }
}
