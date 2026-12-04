package com.ailauncher.presentation.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import com.ailauncher.domain.model.WidgetBackground
import com.ailauncher.domain.model.WidgetShape
import com.ailauncher.domain.model.WidgetStyle
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.presentation.theme.LauncherColorSchemes
import com.ailauncher.presentation.theme.WallpaperTint
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** WIDGET_STYLES (1.17): which text colour each background gets, and that it stays readable. */
class WidgetLookTest {
    private val surface = Color(0xF01F1F25)

    @Test
    fun squareMeansNoCorners() {
        assertThat(widgetShape(WidgetStyle(shape = WidgetShape.SQUARE), pill = true)).isEqualTo(RectangleShape)
    }

    @Test
    fun textFollowsTheBackground() {
        fun light(style: WidgetStyle, tint: WallpaperTint) = widgetLook(style, tint, false, surface).lightContent
        // The theme's own surface keeps the theme's colours.
        assertThat(light(WidgetStyle(), WallpaperTint.Light)).isNull()
        // A solid colour decides: dark navy gets light text, sand gets dark text.
        assertThat(light(WidgetStyle(background = WidgetBackground.COLOR, color = 0x1E3A5F, opacity = 100), WallpaperTint.Dark)).isTrue()
        assertThat(light(WidgetStyle(background = WidgetBackground.COLOR, color = 0xE7E0D3, opacity = 100), WallpaperTint.Light)).isFalse()
        // Mostly see-through colour, glass and no background follow the wallpaper.
        assertThat(light(WidgetStyle(background = WidgetBackground.COLOR, color = 0xFFFFFF, opacity = 20), WallpaperTint.Light)).isTrue()
        assertThat(light(WidgetStyle(background = WidgetBackground.GLASS), WallpaperTint.Light)).isTrue()
        assertThat(light(WidgetStyle(background = WidgetBackground.GLASS), WallpaperTint.Dark)).isFalse()
        assertThat(light(WidgetStyle(background = WidgetBackground.TRANSPARENT), WallpaperTint.Dark)).isFalse()
        assertThat(widgetLook(WidgetStyle(background = WidgetBackground.TRANSPARENT), WallpaperTint.Light, false, surface).fill).isNull()
    }

    @Test
    fun textAndAccentStayReadableOnEverySwatch() {
        AppTheme.entries.forEach { theme ->
            val base = LauncherColorSchemes.forTheme(theme, dark = !theme.supportsLight)
            WIDGET_SWATCHES.forEach { rgb ->
                val background = Color(0xFF000000 or rgb.toLong())
                val look = widgetLook(WidgetStyle(background = WidgetBackground.COLOR, color = rgb, opacity = 100), WallpaperTint.Light, false, surface)
                val scheme = contentScheme(base, look.lightContent!!, look.ground)
                assertThat(contrast(scheme.onSurface, background)).isAtLeast(4.5)
                assertThat(contrast(scheme.primary, background)).isAtLeast(3.0)
            }
        }
    }
}
