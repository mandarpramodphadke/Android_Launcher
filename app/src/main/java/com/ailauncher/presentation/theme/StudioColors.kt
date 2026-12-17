package com.ailauncher.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.ailauncher.domain.model.BackgroundStyle
import com.ailauncher.domain.model.ContrastLevel
import kotlin.math.max
import kotlin.math.min

/**
 * THEME_STUDIO (1.18): the colour rules behind the theme editor. Every change keeps the WCAG AA
 * contrast that ColorSchemeContrastTest demands of the built-in themes (StudioColorsTest checks
 * every accent swatch in every theme): an accent that would be hard to read is darkened or
 * lightened until it is not, and see-through surfaces never get thinner than text allows.
 */
object StudioColors {

    /** Text contrast (WCAG AA, normal text). */
    const val TEXT_CONTRAST = 4.5

    /** The editor's accent swatches (RGB), from calm to vivid. */
    val ACCENTS: List<Int> = listOf(
        0x1E88E5, 0x00B8D9, 0x14B8A6, 0x22C55E, 0x84CC16, 0xF59E0B,
        0xF97316, 0xEF4444, 0xEC4899, 0xA855F7, 0x6366F1, 0x64748B,
    )

    fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** [color] moved towards black or white (whichever helps) until it reaches [ratio] on [background]. */
    fun readable(color: Color, background: Color, ratio: Double = TEXT_CONTRAST): Color {
        if (contrast(color, background) >= ratio) return color
        val target = if (background.luminance() > 0.4f) Color.Black else Color.White
        var step = 0.05f
        while (step <= 1f) {
            val candidate = lerp(color, target, step)
            if (contrast(candidate, background) >= ratio) return candidate
            step += 0.05f
        }
        return target
    }

    /**
     * Black or white, whichever reads better on [background]. One of them always reaches 4.58:1
     * (the worst case is a background of luminance 0.18), so any accent can carry text.
     */
    fun onColor(background: Color): Color =
        if (contrast(Color.Black, background) >= contrast(Color.White, background)) Color.Black else Color.White

    /** [base] with the user's accents; null keeps the theme's own. */
    fun withAccents(base: ColorScheme, dark: Boolean, accent: Color?, secondary: Color?): ColorScheme {
        var s = base
        if (accent != null) {
            // Used as text on the screen and on cards, and for icons on raised surfaces.
            val primary = readable(readable(readable(accent, s.surface), s.surfaceContainerLow), s.surfaceContainerHigh, 3.0)
            val container = lerp(s.surface, accent, if (dark) 0.32f else 0.18f)
            s = s.copy(
                primary = primary,
                onPrimary = onColor(primary),
                primaryContainer = container,
                onPrimaryContainer = readable(if (dark) lerp(accent, Color.White, 0.7f) else lerp(accent, Color.Black, 0.65f), container),
                inversePrimary = lerp(accent, if (dark) Color.Black else Color.White, 0.3f),
                surfaceTint = primary,
            )
        }
        if (secondary != null) {
            val second = readable(secondary, s.surface, 3.0)
            val container = lerp(s.surface, secondary, if (dark) 0.3f else 0.16f)
            s = s.copy(
                secondary = second,
                onSecondary = onColor(second),
                secondaryContainer = container,
                onSecondaryContainer = readable(if (dark) lerp(secondary, Color.White, 0.7f) else lerp(secondary, Color.Black, 0.65f), container),
            )
        }
        return s
    }

    /** [base] drawn on the chosen [style] of background. */
    fun withBackground(base: ColorScheme, dark: Boolean, style: BackgroundStyle): ColorScheme = when (style) {
        BackgroundStyle.THEME -> base
        BackgroundStyle.TINTED -> {
            val amount = if (dark) 0.07f else 0.05f
            fun Color.tint(extra: Float = 0f) = lerp(this, base.primary, amount + extra)
            base.copy(
                background = base.background.tint(), surface = base.surface.tint(), surfaceDim = base.surfaceDim.tint(),
                surfaceBright = base.surfaceBright.tint(), surfaceContainerLowest = base.surfaceContainerLowest.tint(),
                surfaceContainerLow = base.surfaceContainerLow.tint(0.01f), surfaceContainer = base.surfaceContainer.tint(0.015f),
                surfaceContainerHigh = base.surfaceContainerHigh.tint(0.02f), surfaceContainerHighest = base.surfaceContainerHighest.tint(0.025f),
                surfaceVariant = base.surfaceVariant.tint(0.02f),
            ).keepText(base)
        }
        BackgroundStyle.DEEP -> {
            val edge = if (dark) Color.Black else Color.White
            fun Color.deep(amount: Float) = lerp(this, edge, amount)
            base.copy(
                background = edge, surface = edge, surfaceDim = edge, surfaceContainerLowest = edge,
                surfaceBright = base.surfaceBright.deep(0.35f),
                surfaceContainerLow = base.surfaceContainerLow.deep(0.55f), surfaceContainer = base.surfaceContainer.deep(0.45f),
                surfaceContainerHigh = base.surfaceContainerHigh.deep(0.35f), surfaceContainerHighest = base.surfaceContainerHighest.deep(0.25f),
            ).keepText(base)
        }
    }

    /**
     * THEME_PRESETS_2 (1.25): [base] at the contrast [level]. High contrast (AAA, 7:1) moves the
     * text, accent and outline colours towards black or white until they reach it on every surface;
     * Standard leaves the theme as it is (it already meets AA).
     */
    fun withContrast(base: ColorScheme, level: ContrastLevel): ColorScheme {
        if (level == ContrastLevel.STANDARD) return base
        val ratio = level.ratio
        val surfaces = listOf(
            base.background, base.surface, base.surfaceDim, base.surfaceBright, base.surfaceVariant, base.surfaceContainerLowest,
            base.surfaceContainerLow, base.surfaceContainer, base.surfaceContainerHigh, base.surfaceContainerHighest,
        ).map { it.copy(alpha = 1f) }
        fun Color.onAll(r: Double): Color {
            val moved = surfaces.fold(this) { c, bg -> readable(c, bg, r) }
            // Moving for one surface can't undo another in practice (a theme's surfaces are all dark
            // or all light), but if it ever does, the plainest colour that works is used.
            return if (surfaces.all { contrast(moved, it) >= r }) moved else surfaces.fold(onColor(surfaces.first())) { c, bg -> readable(c, bg, r) }
        }
        val primary = base.primary.onAll(ratio)
        val secondary = base.secondary.onAll(TEXT_CONTRAST)
        val tertiary = base.tertiary.onAll(TEXT_CONTRAST)
        return base.copy(
            onBackground = base.onBackground.onAll(ratio),
            onSurface = base.onSurface.onAll(ratio),
            onSurfaceVariant = base.onSurfaceVariant.onAll(ratio),
            primary = primary,
            onPrimary = onColor(primary),
            secondary = secondary,
            onSecondary = onColor(secondary),
            tertiary = tertiary,
            onTertiary = onColor(tertiary),
            error = base.error.onAll(TEXT_CONTRAST),
            onPrimaryContainer = readable(base.onPrimaryContainer, base.primaryContainer, ratio),
            onSecondaryContainer = readable(base.onSecondaryContainer, base.secondaryContainer, ratio),
            onTertiaryContainer = readable(base.onTertiaryContainer, base.tertiaryContainer, ratio),
            onErrorContainer = readable(base.onErrorContainer, base.errorContainer, ratio),
            outline = base.outline.onAll(TEXT_CONTRAST),
            outlineVariant = base.outlineVariant.onAll(3.0),
            surfaceTint = primary,
        )
    }

    /** Text colours nudged back to AA if a background change took them below it. */
    private fun ColorScheme.keepText(base: ColorScheme): ColorScheme {
        val worst = listOf(surface, surfaceContainerHighest, surfaceDim, surfaceBright)
        fun Color.onAll(ratio: Double = TEXT_CONTRAST) = worst.fold(this) { c, bg -> readable(c, bg, ratio) }
        return copy(
            onSurface = base.onSurface.onAll(),
            onBackground = readable(base.onBackground, background),
            onSurfaceVariant = base.onSurfaceVariant.onAll(),
            primary = readable(readable(primary, surface), surfaceContainerLow),
        )
    }

    // ------------------------------------------------------------------------ glass //

    /**
     * The thinnest veil of [surface] that keeps [text] at [ratio] over any wallpaper: checked over
     * pure black, pure white and mid grey, since the wallpaper behind can be anything.
     */
    fun minVeil(surface: Color, text: Color, ratio: Double = TEXT_CONTRAST): Float {
        val wallpapers = listOf(Color.Black, Color.White, Color(0xFF808080))
        var alpha = 0.3f
        while (alpha < 1f) {
            val ok = wallpapers.all { contrast(text, surface.copy(alpha = alpha).compositeOver(it)) >= ratio }
            if (ok) return alpha
            alpha += 0.02f
        }
        return 1f
    }

    /** The veil to use: the user's [requested] opacity (0..1), but never below [minVeil]. */
    fun veil(surface: Color, text: Color, requested: Float, ratio: Double = TEXT_CONTRAST): Float = requested.coerceIn(minVeil(surface, text, ratio), 1f)

    /** Liquid Glass's default veil for the screens: as clear as text allows, plus a margin. */
    fun defaultGlassVeil(base: ColorScheme, ratio: Double = TEXT_CONTRAST): Float = min(1f, minVeil(base.background, base.onBackground, ratio) + 0.06f)

    /**
     * Liquid Glass screens: the background and plain surfaces let the wallpaper through. Menus,
     * dialogs and sheets (surfaceContainer, High and Low) stay opaque so they never stack text on text.
     */
    fun glassify(base: ColorScheme, veil: Float, ratio: Double = TEXT_CONTRAST): ColorScheme {
        val screen = veil(base.background, base.onBackground, veil, ratio)
        val card = veil(base.surfaceContainerHighest, base.onSurface, veil * 0.92f, ratio)
        return base.copy(
            background = base.background.copy(alpha = screen),
            surface = base.surface.copy(alpha = screen),
            surfaceContainerHighest = base.surfaceContainerHighest.copy(alpha = card),
        )
    }
}
