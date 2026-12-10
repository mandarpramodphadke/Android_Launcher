package com.ailauncher.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.BackgroundStyle
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.MotionLevel
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.domain.model.ThemeStudio
import com.google.common.truth.Truth.assertWithMessage
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * THEME_STUDIO: the theme editor can't produce unreadable text. Every accent swatch and every
 * background style, in every theme and both brightnesses, keeps the pairs ColorSchemeContrastTest
 * checks for the built-in themes; Liquid Glass stays readable over any wallpaper.
 */
class StudioColorsTest {

    private val contrast = StudioColors::contrast

    private val variants: List<Triple<AppTheme, Boolean, ColorScheme>> = AppTheme.entries.flatMap { theme ->
        val modes = if (theme.supportsLight) listOf(false, true) else listOf(true)
        modes.map { dark -> Triple(theme, dark, LauncherColorSchemes.forTheme(theme, dark)) }
    }

    private fun assertReadable(name: String, s: ColorScheme) {
        val text = listOf(
            "onPrimary/primary" to (s.onPrimary to s.primary),
            "onPrimaryContainer/primaryContainer" to (s.onPrimaryContainer to s.primaryContainer),
            "onSecondary/secondary" to (s.onSecondary to s.secondary),
            "onSecondaryContainer/secondaryContainer" to (s.onSecondaryContainer to s.secondaryContainer),
            "onSurface/surface" to (s.onSurface to s.surface),
            "onBackground/background" to (s.onBackground to s.background),
            "onSurface/surfaceContainerLow" to (s.onSurface to s.surfaceContainerLow),
            "onSurface/surfaceContainer" to (s.onSurface to s.surfaceContainer),
            "onSurface/surfaceContainerHigh" to (s.onSurface to s.surfaceContainerHigh),
            "onSurface/surfaceContainerHighest" to (s.onSurface to s.surfaceContainerHighest),
            "onSurfaceVariant/surface" to (s.onSurfaceVariant to s.surface),
            "onSurfaceVariant/surfaceContainerHighest" to (s.onSurfaceVariant to s.surfaceContainerHighest),
            "primary/surface" to (s.primary to s.surface),
            "primary/surfaceContainerLow" to (s.primary to s.surfaceContainerLow),
        )
        text.forEach { (pair, colors) -> assertWithMessage("$name: $pair").that(contrast(colors.first, colors.second)).isAtLeast(4.5) }
        assertWithMessage("$name: primary/surfaceContainerHigh").that(contrast(s.primary, s.surfaceContainerHigh)).isAtLeast(3.0)
        assertWithMessage("$name: secondary/surface").that(contrast(s.secondary, s.surface)).isAtLeast(3.0)
    }

    @Test
    fun everyAccentSwatchStaysReadableInEveryTheme() {
        variants.forEach { (theme, dark, base) ->
            StudioColors.ACCENTS.forEach { swatch ->
                val scheme = StudioColors.withAccents(base, dark, rgb(swatch), rgb(swatch))
                assertReadable("$theme/${if (dark) "dark" else "light"} accent ${ThemeStudio.hex(swatch)}", scheme)
            }
        }
    }

    @Test
    fun extremeCustomAccentsAreNudgedToReadable() {
        variants.forEach { (theme, dark, base) ->
            listOf(0xFFFFFF, 0x000000, 0xFFFF00, 0x0000FF, 0x808080).forEach { custom ->
                assertReadable("$theme custom ${ThemeStudio.hex(custom)}", StudioColors.withAccents(base, dark, rgb(custom), rgb(custom)))
            }
        }
    }

    @Test
    fun everyBackgroundStyleKeepsTextReadable() {
        variants.forEach { (theme, dark, base) ->
            BackgroundStyle.entries.forEach { style ->
                assertReadable("$theme/$dark $style", StudioColors.withBackground(base, dark, style))
                assertReadable("$theme/$dark $style + accent", StudioColors.withBackground(StudioColors.withAccents(base, dark, rgb(0xF59E0B), null), dark, style))
            }
        }
        val deepDark = StudioColors.withBackground(LauncherColorSchemes.forTheme(AppTheme.GRAPHITE, true), true, BackgroundStyle.DEEP)
        assertThat(deepDark.background).isEqualTo(Color.Black)
    }

    @Test
    fun glassStaysReadableOverAnyWallpaper() {
        val wallpapers = listOf(Color.Black, Color.White, Color(0xFF808080), Color(0xFFE9C46A), Color(0xFF1D3557))
        listOf(false, true).forEach { dark ->
            val base = LauncherColorSchemes.liquidGlass(dark)
            // From fully see-through requests to opaque: never thinner than text allows.
            listOf(0.0f, 0.4f, StudioColors.defaultGlassVeil(base), 1f).forEach { requested ->
                val glass = StudioColors.glassify(base, requested)
                assertThat(glass.background.alpha).isLessThan(1.01f)
                wallpapers.forEach { wallpaper ->
                    val screen = glass.background.compositeOver(wallpaper)
                    assertWithMessage("dark=$dark veil=$requested over $wallpaper").that(contrast(glass.onBackground, screen)).isAtLeast(4.5)
                    val card = glass.surfaceContainerHighest.compositeOver(screen)
                    assertWithMessage("card dark=$dark veil=$requested over $wallpaper").that(contrast(glass.onSurface, card)).isAtLeast(4.5)
                }
            }
            // The default really is see-through.
            assertThat(StudioColors.defaultGlassVeil(base)).isLessThan(1f)
        }
    }

    @Test
    fun panelFloorKeepsDrawerTextReadable() {
        variants.forEach { (theme, _, s) ->
            val floor = StudioColors.minVeil(s.surface, s.onSurface)
            listOf(Color.Black, Color.White).forEach { wallpaper ->
                val panel = s.surface.copy(alpha = floor).compositeOver(wallpaper)
                assertWithMessage("$theme panel over $wallpaper").that(contrast(s.onSurface, panel)).isAtLeast(4.5)
            }
            val style = LauncherStyle(panelOpacity = 0.4f, panelFloor = floor)
            assertThat(style.panelAlpha(0.97f)).isAtLeast(floor)
            assertThat(LauncherStyle().panelAlpha(0.97f)).isEqualTo(0.97f)
        }
    }

    @Test
    fun motionTakesTheCalmestRequest() {
        val plain = LauncherSettings()
        assertThat(motionLevel(plain, systemRemovedAnimations = false, studioOn = true, techUi = true)).isEqualTo(MotionLevel.STANDARD)
        assertThat(motionLevel(plain.copy(reduceMotion = true), false, studioOn = true, techUi = true)).isEqualTo(MotionLevel.REDUCED)
        assertThat(motionLevel(plain.copy(studio = ThemeStudio(motion = MotionLevel.MINIMAL)), false, studioOn = true, techUi = true)).isEqualTo(MotionLevel.MINIMAL)
        assertThat(motionLevel(plain, systemRemovedAnimations = true, studioOn = true, techUi = true)).isEqualTo(MotionLevel.MINIMAL)
        // Without the editor (the Play version until it graduates) the studio's choice is ignored.
        assertThat(motionLevel(plain.copy(studio = ThemeStudio(motion = MotionLevel.MINIMAL)), false, studioOn = false, techUi = false)).isEqualTo(MotionLevel.STANDARD)
        assertThat(DesignTokens.of(com.ailauncher.domain.model.ThemeLook(), MotionLevel.MINIMAL).motion.medium).isEqualTo(0)
    }

    @Test
    fun darkByDefaultThemesNeedAnExplicitLight() {
        assertThat(resolveDarkTheme(AppTheme.TERMINAL, ThemeMode.SYSTEM, systemDark = false)).isTrue()
        assertThat(resolveDarkTheme(AppTheme.TERMINAL, ThemeMode.LIGHT, systemDark = true)).isFalse()
        assertThat(resolveDarkTheme(AppTheme.STUDIO, ThemeMode.SYSTEM, systemDark = false)).isFalse()
        assertThat(resolveDarkTheme(AppTheme.NEON, ThemeMode.LIGHT, systemDark = false)).isTrue()
        assertThat(effectiveTheme(AppTheme.LIQUID_GLASS, techUi = true, studio = false)).isEqualTo(AppTheme.CLASSIC)
        assertThat(effectiveTheme(AppTheme.STUDIO, techUi = false, studio = true)).isEqualTo(AppTheme.STUDIO)
    }
}
