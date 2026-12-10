package com.ailauncher.domain.model

import kotlinx.serialization.Serializable

/** THEME_STUDIO (1.18): how round every corner is; multiplies the radius tokens. */
@Serializable
enum class CornerStyle(val label: String, val scale: Float) {
    SHARP("Sharp", 0.25f),
    SOFT("Soft", 0.6f),
    ROUNDED("Rounded", 1f),
    ROUNDER("Extra round", 1.4f),
}

/** THEME_STUDIO: how cards and panels are drawn. */
@Serializable
enum class CardStyle(val label: String, val description: String) {
    FILLED("Filled", "Tinted surfaces, no outline"),
    OUTLINED("Outlined", "A thin outline, almost no fill"),
    ELEVATED("Raised", "A soft shadow"),
    GLASS("Glass", "Frosted and see-through, with a fine edge"),
}

/** THEME_STUDIO: the type scale's faces (Android's own fonts only, nothing downloaded). */
@Serializable
enum class TypeStyle(val label: String, val description: String) {
    STANDARD("Standard", "Android's own sans serif"),
    EDITORIAL("Editorial", "Serif headings over quiet sans-serif text"),
    TECHNICAL("Technical", "Monospace labels and figures"),
    MONO("Terminal", "Monospace everywhere"),
    CONDENSED("Condensed", "Narrow letters that fit more on a line"),
}

/** THEME_STUDIO: what the screens are drawn on. */
@Serializable
enum class BackgroundStyle(val label: String, val description: String) {
    THEME("Theme", "The theme's own background"),
    TINTED("Tinted", "A hint of the accent colour"),
    DEEP("Deep", "Pure black in dark mode, white in light"),
}

/** THEME_STUDIO: how much the interface moves. Android's "Remove animations" always means [MINIMAL]. */
@Serializable
enum class MotionLevel(val label: String, val description: String) {
    STANDARD("Standard", "Smooth slides and springs"),
    REDUCED("Reduced", "Short fades instead of slides and bounces"),
    MINIMAL("Minimal", "Changes appear at once"),
}

/** THEME_STUDIO: spacing on the home screen, the drawer and in lists; multiplies the spacing tokens. */
@Serializable
enum class Density(val label: String, val scale: Float) {
    COMPACT("Compact", 0.75f),
    COMFORTABLE("Comfortable", 1f),
    SPACIOUS("Spacious", 1.25f),
}

/** The look a theme comes with, before the user changes anything. */
data class ThemeLook(
    val cards: CardStyle = CardStyle.FILLED,
    val corners: CornerStyle = CornerStyle.ROUNDED,
    val type: TypeStyle = TypeStyle.STANDARD,
    val density: Density = Density.COMFORTABLE,
)

/**
 * THEME_STUDIO: the user's changes on top of a theme. Every null field means "the theme's own"
 * ([AppTheme.look]), so switching themes keeps only what the user chose on purpose.
 */
@Serializable
data class ThemeStudio(
    /** Main accent as 0xRRGGBB, or null for the theme's own. */
    val accent: Int? = null,
    /** Second accent (chips, secondary buttons, charts) as 0xRRGGBB, or null. */
    val secondaryAccent: Int? = null,
    val background: BackgroundStyle = BackgroundStyle.THEME,
    /**
     * Opacity of panels drawn over the wallpaper or the home screen (drawer, folders, menus, and the
     * screens of the Liquid Glass theme), in percent; null for the theme's own. It never goes below
     * what keeps text readable (see the presentation layer's veil rules).
     */
    val surfaceOpacity: Int? = null,
    val cards: CardStyle? = null,
    val corners: CornerStyle? = null,
    val type: TypeStyle? = null,
    val motion: MotionLevel = MotionLevel.STANDARD,
    val density: Density? = null,
) {
    val isDefault: Boolean get() = this == ThemeStudio()

    /** The look to draw for [theme]: the user's choices over the theme's own. */
    fun resolve(theme: AppTheme): ThemeLook {
        val own = theme.look
        return ThemeLook(
            cards = cards ?: own.cards,
            corners = corners ?: own.corners,
            type = type ?: own.type,
            density = density ?: own.density,
        )
    }

    /** Values from a backup or another version, brought into range. */
    fun cleaned(): ThemeStudio = copy(
        accent = accent?.and(RGB_MASK),
        secondaryAccent = secondaryAccent?.and(RGB_MASK),
        surfaceOpacity = surfaceOpacity?.coerceIn(MIN_OPACITY, MAX_OPACITY),
    )

    companion object {
        const val RGB_MASK = 0xFFFFFF
        const val MIN_OPACITY = 40
        const val MAX_OPACITY = 100

        /** "#1E88E5", "1e88e5" or "#1E8" → 0x1E88E5; null for anything else. */
        fun parseHex(text: String): Int? {
            val raw = text.trim().removePrefix("#")
            val six = when (raw.length) {
                3 -> raw.map { "$it$it" }.joinToString("")
                6 -> raw
                else -> return null
            }
            return six.toIntOrNull(16)
        }

        fun hex(rgb: Int): String = "#%06X".format(rgb and RGB_MASK)
    }
}

/** The look each theme comes with. */
val AppTheme.look: ThemeLook
    get() = when (this) {
        AppTheme.CYBER_TECH -> ThemeLook(CardStyle.OUTLINED, CornerStyle.SOFT, TypeStyle.TECHNICAL)
        AppTheme.TERMINAL -> ThemeLook(CardStyle.OUTLINED, CornerStyle.SHARP, TypeStyle.MONO, Density.COMPACT)
        AppTheme.LIQUID_GLASS -> ThemeLook(CardStyle.GLASS, CornerStyle.ROUNDER, TypeStyle.STANDARD)
        AppTheme.STUDIO -> ThemeLook(CardStyle.FILLED, CornerStyle.ROUNDED, TypeStyle.EDITORIAL, Density.SPACIOUS)
        AppTheme.SYSTEM_MONITOR -> ThemeLook(CardStyle.OUTLINED, CornerStyle.SOFT, TypeStyle.TECHNICAL)
        else -> ThemeLook()
    }

/** THEME_STUDIO: what the theme editor changes, held until Apply. */
data class ThemeDraft(
    val theme: AppTheme,
    val mode: ThemeMode,
    val studio: ThemeStudio,
    val iconShape: IconShape,
    val iconStyle: IconStyle,
    val iconSizePercent: Int,
) {
    /** [settings] with this draft applied; Reduce motion follows the motion level. */
    fun applyTo(settings: LauncherSettings): LauncherSettings = settings.copy(
        appTheme = theme,
        themeMode = mode,
        studio = studio.cleaned(),
        reduceMotion = studio.motion != MotionLevel.STANDARD,
        iconShape = iconShape,
        iconStyle = iconStyle,
        iconSizePercent = iconSizePercent.coerceIn(LauncherSettings.MIN_ICON_SIZE, LauncherSettings.MAX_ICON_SIZE),
    )

    /** A preset's theme and look; the motion level is the user's own (it is about comfort, not looks). */
    fun with(preset: ThemePreset): ThemeDraft = copy(theme = preset.theme, mode = preset.mode ?: mode, studio = preset.studio.copy(motion = studio.motion))

    /** The theme's own look again, keeping the theme, light or dark, the icons and the motion level. */
    fun reset(): ThemeDraft = copy(studio = ThemeStudio(motion = studio.motion))

    companion object {
        fun from(settings: LauncherSettings): ThemeDraft = ThemeDraft(
            theme = settings.appTheme,
            mode = settings.themeMode,
            studio = settings.studio.let { if (settings.reduceMotion && it.motion == MotionLevel.STANDARD) it.copy(motion = MotionLevel.REDUCED) else it },
            iconShape = settings.iconShape,
            iconStyle = settings.iconStyle,
            iconSizePercent = settings.iconSizePercent,
        )
    }
}

/** A ready-made combination of a theme and studio settings, offered at the top of the editor. */
data class ThemePreset(
    val id: String,
    val name: String,
    val description: String,
    val theme: AppTheme,
    val studio: ThemeStudio = ThemeStudio(),
    /** Light or dark for this preset; null keeps the user's choice. */
    val mode: ThemeMode? = null,
) {
    companion object {
        val ALL = listOf(
            ThemePreset("cyber_minimal", "Cyber Minimal", "Graphite, cyan and lime, thin lines, technical type", AppTheme.CYBER_TECH, mode = ThemeMode.DARK),
            ThemePreset("liquid_glass", "Liquid Glass", "See-through layers over your wallpaper", AppTheme.LIQUID_GLASS),
            ThemePreset("studio", "Studio", "Calm, spacious and editorial", AppTheme.STUDIO),
            ThemePreset("system_terminal", "System Terminal", "Monospace, green on black, status colours", AppTheme.TERMINAL, mode = ThemeMode.DARK),
            ThemePreset(
                "midnight", "Midnight", "True black with a soft blue accent, for OLED screens",
                AppTheme.AMOLED_PRO, ThemeStudio(background = BackgroundStyle.DEEP, cards = CardStyle.OUTLINED),
            ),
            ThemePreset(
                "paper", "Paper", "Warm white pages and serif headings",
                AppTheme.STUDIO, ThemeStudio(accent = 0x8A4B2A, cards = CardStyle.OUTLINED), ThemeMode.LIGHT,
            ),
            ThemePreset("wallpaper", "Wallpaper", "Material You colours from your wallpaper, as Android does", AppTheme.MATERIAL_YOU),
        )

        fun byId(id: String): ThemePreset? = ALL.firstOrNull { it.id == id }
    }
}
