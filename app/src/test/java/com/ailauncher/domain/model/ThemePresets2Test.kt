package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** THEME_PRESETS_2 / TEXTURES (1.25): the seven presets and the new look settings. */
class ThemePresets2Test {

    @Test
    fun theBriefsSevenPresets() {
        assertThat(ThemePreset.SECOND.map { it.name }).containsExactly(
            "Midnight Neon", "Aurora", "Solar Pop", "Cyber Violet", "Frosted Glass", "Creative Minimal", "Fresh Mint",
        ).inOrder()
        val ids = (ThemePreset.SECOND + ThemePreset.ALL).map { it.id }
        assertThat(ids).containsNoDuplicates()
        ThemePreset.SECOND.forEach { preset ->
            assertThat(ThemePreset.byId(preset.id)).isEqualTo(preset)
            // Each preset is valid as it is: nothing out of range, and a light mode only where the theme has one.
            assertWithMessage(preset.name).that(preset.studio.cleaned()).isEqualTo(preset.studio)
            if (preset.mode == ThemeMode.LIGHT) assertWithMessage(preset.name).that(preset.theme.supportsLight).isTrue()
            assertWithMessage(preset.name).that(preset.studio.motion).isEqualTo(MotionLevel.STANDARD)
            assertWithMessage(preset.name).that(preset.studio.contrast).isEqualTo(ContrastLevel.STANDARD)
        }
        // Their accents are the brief's named colours (Fresh Mint's mint is its own).
        val named = AccentPalette.NAMED.map { it.rgb }.toSet()
        ThemePreset.SECOND.mapNotNull { it.studio.accent }.forEach { assertThat(it).isIn(named) }
        // The 1.18 presets come after them, and only where the feature is on.
        assertThat(ThemePreset.available(presets2 = true)).isEqualTo(ThemePreset.SECOND + ThemePreset.ALL)
        assertThat(ThemePreset.available(presets2 = false)).isEqualTo(ThemePreset.ALL)
    }

    @Test
    fun presetsAndResetKeepTheUsersMotionAndContrast() {
        val mine = ThemeDraft(
            AppTheme.CLASSIC, ThemeMode.SYSTEM,
            ThemeStudio(accent = 0x123456, motion = MotionLevel.REDUCED, contrast = ContrastLevel.HIGH, gradient = 80),
            IconShape.SYSTEM, IconStyle.ORIGINAL, 100,
        )
        val aurora = mine.with(ThemePreset.byId("aurora")!!)
        assertThat(aurora.theme).isEqualTo(AppTheme.AI_CORE)
        assertThat(aurora.mode).isEqualTo(ThemeMode.DARK)
        assertThat(aurora.studio.texture.texture).isEqualTo(Texture.MESH)
        assertThat(aurora.studio.motion).isEqualTo(MotionLevel.REDUCED)
        assertThat(aurora.studio.contrast).isEqualTo(ContrastLevel.HIGH)
        // A preset without a mode keeps the user's light or dark.
        assertThat(mine.with(ThemePreset.byId("frosted_glass")!!).mode).isEqualTo(ThemeMode.SYSTEM)

        val reset = aurora.reset()
        assertThat(reset.studio).isEqualTo(ThemeStudio(motion = MotionLevel.REDUCED, contrast = ContrastLevel.HIGH))
        assertThat(reset.theme).isEqualTo(AppTheme.AI_CORE)
    }

    @Test
    fun outOfRangeValuesAreBroughtBack() {
        val wild = ThemeStudio(gradient = 250, texture = TextureSettings(Texture.PAPER, opacity = 90, scale = 5, softness = 9))
        val clean = wild.cleaned()
        assertThat(clean.gradient).isEqualTo(ThemeStudio.MAX_GRADIENT)
        assertThat(clean.texture).isEqualTo(TextureSettings(Texture.PAPER, TextureSettings.MAX_OPACITY, TextureSettings.MIN_SCALE, TextureSettings.MAX_SOFTNESS))
        assertThat(ThemeStudio(gradient = -4).cleaned().gradient).isEqualTo(0)
    }

    @Test
    fun aBuildWithoutTheFeaturesDrawsNoneOfThem() {
        val full = ThemeStudio(
            accent = 0x2F6BFF, gradient = 60, contrast = ContrastLevel.HIGH, type = TypeStyle.BOLD,
            texture = TextureSettings(Texture.GRAIN),
        )
        assertThat(full.forBuild(presets2 = true, textures = true)).isEqualTo(full)
        val noPresets = full.forBuild(presets2 = false, textures = true)
        assertThat(noPresets.gradient).isEqualTo(0)
        assertThat(noPresets.contrast).isEqualTo(ContrastLevel.STANDARD)
        assertThat(noPresets.type).isNull()
        assertThat(noPresets.texture.texture).isEqualTo(Texture.GRAIN)
        assertThat(noPresets.accent).isEqualTo(0x2F6BFF)
        val noTextures = full.forBuild(presets2 = true, textures = false)
        assertThat(noTextures.texture).isEqualTo(TextureSettings())
        assertThat(noTextures.gradient).isEqualTo(60)
        assertThat(full.forBuild(presets2 = false, textures = false).hasBackdrop).isFalse()
        // Other type styles are kept.
        assertThat(ThemeStudio(type = TypeStyle.EDITORIAL).forBuild(presets2 = false, textures = false).type).isEqualTo(TypeStyle.EDITORIAL)
    }

    @Test
    fun aBackdropIsAGradientOrATexture() {
        assertThat(ThemeStudio().hasBackdrop).isFalse()
        assertThat(ThemeStudio(gradient = 10).hasBackdrop).isTrue()
        assertThat(ThemeStudio(texture = TextureSettings(Texture.WAVES)).hasBackdrop).isTrue()
        assertThat(ThemeStudio(texture = TextureSettings(Texture.NONE, opacity = 30)).hasBackdrop).isFalse()
    }
}
