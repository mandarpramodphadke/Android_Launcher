package com.ailauncher.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import com.ailauncher.domain.model.AccentPalette
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.ContrastLevel
import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.model.TextureSettings
import com.ailauncher.domain.model.TextureTint
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.domain.model.ThemePreset
import com.ailauncher.domain.model.ThemeStudio
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * THEME_PRESETS_2 / TEXTURES (1.25): high contrast reaches 7:1, the new presets stay readable,
 * and no gradient or texture behind a screen takes its text below the chosen level.
 */
class ContrastAndBackdropTest {

    private val contrast = StudioColors::contrast

    private val variants: List<Triple<AppTheme, Boolean, ColorScheme>> = AppTheme.entries.flatMap { theme ->
        val modes = if (theme.supportsLight) listOf(false, true) else listOf(true)
        modes.map { dark -> Triple(theme, dark, LauncherColorSchemes.forTheme(theme, dark)) }
    }

    private fun ColorScheme.opaqueSurfaces() = listOf(
        background, surface, surfaceDim, surfaceBright, surfaceVariant, surfaceContainerLowest,
        surfaceContainerLow, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest,
    )

    @Test
    fun highContrastReachesSevenToOneEverywhere() {
        variants.forEach { (theme, dark, base) ->
            (listOf<Int?>(null) + AccentPalette.NAMED.map { it.rgb }).forEach { accent ->
                val name = "$theme/${if (dark) "dark" else "light"} accent ${accent?.let(ThemeStudio::hex) ?: "own"}"
                val s = studioScheme(base, theme.takeUnless { it == AppTheme.LIQUID_GLASS } ?: AppTheme.CLASSIC, dark, ThemeStudio(accent = accent, contrast = ContrastLevel.HIGH))
                s.opaqueSurfaces().forEach { bg ->
                    assertWithMessage("$name onSurface").that(contrast(s.onSurface, bg)).isAtLeast(7.0)
                    assertWithMessage("$name onSurfaceVariant").that(contrast(s.onSurfaceVariant, bg)).isAtLeast(7.0)
                    assertWithMessage("$name primary").that(contrast(s.primary, bg)).isAtLeast(7.0)
                    assertWithMessage("$name outline").that(contrast(s.outline, bg)).isAtLeast(4.5)
                    assertWithMessage("$name outlineVariant").that(contrast(s.outlineVariant, bg)).isAtLeast(3.0)
                }
                assertWithMessage("$name onBackground").that(contrast(s.onBackground, s.background)).isAtLeast(7.0)
                assertWithMessage("$name onPrimary").that(contrast(s.onPrimary, s.primary)).isAtLeast(4.5)
                assertWithMessage("$name onPrimaryContainer").that(contrast(s.onPrimaryContainer, s.primaryContainer)).isAtLeast(7.0)
                assertWithMessage("$name onSecondaryContainer").that(contrast(s.onSecondaryContainer, s.secondaryContainer)).isAtLeast(7.0)
            }
        }
    }

    @Test
    fun standardContrastLeavesTheThemeAsItIs() {
        variants.forEach { (_, _, base) -> assertThat(StudioColors.withContrast(base, ContrastLevel.STANDARD)).isEqualTo(base) }
    }

    @Test
    fun liquidGlassAtHighContrastIsReadableOverAnyWallpaper() {
        listOf(false, true).forEach { dark ->
            val s = studioScheme(LauncherColorSchemes.forTheme(AppTheme.LIQUID_GLASS, dark), AppTheme.LIQUID_GLASS, dark, ThemeStudio(contrast = ContrastLevel.HIGH))
            listOf(Color.Black, Color.White, Color(0xFF808080)).forEach { wallpaper ->
                val screen = s.background.compositeOver(wallpaper)
                assertWithMessage("glass dark=$dark over $wallpaper").that(contrast(s.onBackground, screen)).isAtLeast(7.0)
            }
        }
    }

    @Test
    fun theNewPresetsAreReadable() {
        ThemePreset.SECOND.forEach { preset ->
            val modes = when {
                preset.mode != null -> listOf(preset.mode == ThemeMode.DARK)
                preset.theme.supportsLight -> listOf(false, true)
                else -> listOf(true)
            }
            modes.forEach { dark ->
                val s = studioScheme(LauncherColorSchemes.forTheme(preset.theme, dark), preset.theme, dark, preset.studio)
                val opaque = { c: Color -> if (c.alpha < 1f) c.compositeOver(if (dark) Color.Black else Color.White) else c }
                val name = "${preset.name} dark=$dark"
                assertWithMessage("$name onSurface").that(contrast(s.onSurface, opaque(s.surface))).isAtLeast(4.5)
                assertWithMessage("$name onBackground").that(contrast(s.onBackground, opaque(s.background))).isAtLeast(4.5)
                assertWithMessage("$name primary").that(contrast(s.primary, opaque(s.surface))).isAtLeast(4.5)
                assertWithMessage("$name onPrimary").that(contrast(s.onPrimary, s.primary)).isAtLeast(4.5)
            }
        }
    }

    @Test
    fun noBackdropTakesScreenTextBelowTheLevel() {
        val textures = listOf(Texture.GRAIN, Texture.MESH, Texture.PAPER)
        variants.forEach { (theme, dark, base) ->
            ContrastLevel.entries.forEach { level ->
                TextureTint.entries.forEach { tint ->
                    textures.forEach { texture ->
                        val studio = ThemeStudio(
                            accent = 0xE0349A, secondaryAccent = 0xFFB300, gradient = 100, contrast = level,
                            texture = TextureSettings(texture, opacity = TextureSettings.MAX_OPACITY, tint = tint),
                        )
                        val scheme = studioScheme(base, theme, dark, studio)
                        val plan = Backdrops.screen(scheme, studio)
                        val name = "$theme dark=$dark $level $tint $texture"
                        val behind = if (scheme.background.alpha < 1f) {
                            listOf(Color.Black, Color.White, Color(0xFF808080)).map { scheme.background.compositeOver(it) }
                        } else {
                            listOf(scheme.background)
                        }
                        // Every point of the backdrop over each background: plain, either end of the gradient,
                        // with the texture at full strength.
                        fun points(bg: Color): List<Color> {
                            val washed = plan.wash?.let { listOf(bg, lerp(bg, it.start, it.alpha), lerp(bg, it.end, it.alpha)) } ?: listOf(bg)
                            return washed + (plan.texture?.let { t -> washed.map { lerp(it, t.color, t.alpha) } } ?: emptyList())
                        }
                        listOf(scheme.onBackground, scheme.onSurface, scheme.onSurfaceVariant).forEach { text ->
                            behind.forEach { bg ->
                                val before = contrast(text.compositeOver(bg), bg)
                                points(bg).forEach { point ->
                                    assertWithMessage(name).that(contrast(text.compositeOver(point), point)).isAtLeast(minOf(level.ratio, before) - 0.01)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun aBackdropIsDrawnWhereThereIsRoom() {
        // A dark theme has room for a light grain and an accent wash at standard contrast.
        val scheme = LauncherColorSchemes.forTheme(AppTheme.GRAPHITE, dark = true)
        val plan = Backdrops.screen(scheme, ThemeStudio(gradient = 50, texture = TextureSettings(Texture.GRAIN, opacity = 20)))
        assertThat(plan.wash).isNotNull()
        assertThat(plan.wash!!.alpha).isWithin(0.001f).of(0.5f * Backdrops.SCREEN_WASH)
        assertThat(plan.texture!!.alpha).isGreaterThan(0.1f)
        // Nothing asked for, nothing drawn.
        assertThat(Backdrops.screen(scheme, ThemeStudio()).isEmpty).isTrue()
        assertThat(Backdrops.home(scheme, ThemeStudio(), lightText = true).isEmpty).isTrue()
    }

    @Test
    fun theHomeScreenGetsAGentlerShare() {
        val scheme = LauncherColorSchemes.forTheme(AppTheme.CLASSIC, dark = true)
        val studio = ThemeStudio(gradient = 100, texture = TextureSettings(Texture.NOISE, opacity = 40))
        val home = Backdrops.home(scheme, studio, lightText = true)
        val wash = checkNotNull(home.wash)
        val texture = checkNotNull(home.texture)
        assertThat(wash.alpha).isWithin(0.001f).of(Backdrops.HOME_WASH)
        assertThat(texture.alpha).isWithin(0.001f).of(0.4f * Backdrops.HOME_TEXTURE)
        // Neutral specks follow the text: light over dark wallpapers, dark over light ones.
        assertThat(texture.color).isEqualTo(Color.White)
        assertThat(Backdrops.home(scheme, studio, lightText = false).texture?.color).isEqualTo(Color.Black)
        // High contrast quietens both.
        val high = Backdrops.home(scheme, studio.copy(contrast = ContrastLevel.HIGH), lightText = true)
        assertThat(checkNotNull(high.wash).alpha).isLessThan(wash.alpha)
        assertThat(checkNotNull(high.texture).alpha).isLessThan(texture.alpha)
    }

    @Test
    fun anOverlayNeverMakesTextWorseThanItWas() {
        // Grey text that is already below the level on its background: the overlay may not lower it further.
        val bg = Color(0xFF777777)
        val text = Color(0xFF222222)
        val before = contrast(text, bg)
        val alpha = Backdrops.maxOverlay(listOf(bg), Color.White, listOf(text), 7.0, 0.4f)
        assertThat(contrast(text, lerp(bg, Color.White, alpha))).isAtLeast(before - 0.01)
        // Black specks on white behind black text: some are allowed, a solid black never is.
        assertThat(Backdrops.maxOverlay(listOf(Color.White), Color.Black, listOf(Color.Black), 4.5, 1f)).isLessThan(1f)
    }
}
