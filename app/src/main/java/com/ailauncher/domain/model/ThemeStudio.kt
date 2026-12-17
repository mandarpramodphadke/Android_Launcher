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
    /** THEME_PRESETS_2 (1.25): Creative Minimal's type. */
    BOLD("Bold", "Heavy headings and figures over plain text"),
}

/**
 * THEME_PRESETS_2 (1.25): how far text is held apart from what is behind it. Never below WCAG AA;
 * [HIGH] is AAA, with stronger outlines and quieter gradients and textures.
 */
@Serializable
enum class ContrastLevel(val label: String, val description: String, val ratio: Double) {
    STANDARD("Standard", "Text at least 4.5 to 1 against its background", 4.5),
    HIGH("High", "Text at least 7 to 1, stronger outlines, quieter gradients and textures", 7.0),
}

/** TEXTURES (1.25): patterns drawn over the wallpaper and behind screens, from small repeated tiles. */
@Serializable
enum class Texture(val label: String) {
    NONE("None"),
    GRAIN("Fine grain"),
    NOISE("Soft noise"),
    FROSTED("Frosted"),
    MESH("Soft mesh"),
    GRID("Grid"),
    DOTS("Dots"),
    PAPER("Paper"),
    BRUSHED_METAL("Brushed metal"),
    FABRIC("Fabric"),
    CARBON("Carbon"),
    WAVES("Waves"),
}

/** TEXTURES: the colour a texture is drawn in. */
@Serializable
enum class TextureTint(val label: String) {
    /** The text colour's opposite side: light specks on dark backgrounds, dark on light. */
    NEUTRAL("Neutral"),
    ACCENT("Accent"),
    SECONDARY("Second accent"),
}

/** TEXTURES: a texture and how it is drawn. Values out of range are brought back by [cleaned]. */
@Serializable
data class TextureSettings(
    val texture: Texture = Texture.NONE,
    /** Percent, [MIN_OPACITY]..[MAX_OPACITY]; a contrast guard may draw it fainter, never stronger. */
    val opacity: Int = DEFAULT_OPACITY,
    /** Percent of the tile's normal size, [MIN_SCALE]..[MAX_SCALE]. */
    val scale: Int = 100,
    /** Blur of the pattern, 0 (sharp) to [MAX_SOFTNESS]. */
    val softness: Int = 0,
    val tint: TextureTint = TextureTint.NEUTRAL,
) {
    fun cleaned(): TextureSettings = copy(
        opacity = opacity.coerceIn(MIN_OPACITY, MAX_OPACITY),
        scale = scale.coerceIn(MIN_SCALE, MAX_SCALE),
        softness = softness.coerceIn(0, MAX_SOFTNESS),
    )

    companion object {
        const val MIN_OPACITY = 5
        const val MAX_OPACITY = 40
        const val DEFAULT_OPACITY = 16
        const val MIN_SCALE = 50
        const val MAX_SCALE = 200
        const val MAX_SOFTNESS = 3
    }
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
    /** MOTION_ENGINE (1.26): more movement than Standard. Battery saver plays it as Standard. */
    ENHANCED("Enhanced", "Livelier springs, more depth and light haptics"),
    STANDARD("Standard", "Smooth slides and springs"),
    REDUCED("Reduced", "Short fades instead of slides and bounces"),
    MINIMAL("Minimal", "Changes appear at once"),
    ;

    /** Less movement than Standard (what the older "Reduce motion" switch means). */
    val reduced: Boolean get() = ordinal > STANDARD.ordinal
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
    /** THEME_PRESETS_2 (1.25): a wash of the two accents behind the home screen and screens, 0 (off) to 100 percent. */
    val gradient: Int = 0,
    /** THEME_PRESETS_2: text contrast; like [motion], about comfort, so presets keep the user's. */
    val contrast: ContrastLevel = ContrastLevel.STANDARD,
    /** TEXTURES (1.25). */
    val texture: TextureSettings = TextureSettings(),
    /** Gradient and texture behind the launcher's own screens too, not only over the wallpaper. */
    val backdropOnScreens: Boolean = true,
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
        gradient = gradient.coerceIn(0, MAX_GRADIENT),
        texture = texture.cleaned(),
    )

    /** Whether anything is drawn behind the content (a gradient or a texture). */
    val hasBackdrop: Boolean get() = gradient > 0 || texture.texture != Texture.NONE

    /**
     * What this build draws: THEME_PRESETS_2's choices ([presets2]: gradient, contrast, bold type)
     * and TEXTURES' ([textures]) are left out where the feature is off, even if a backup from the
     * full version set them.
     */
    fun forBuild(presets2: Boolean, textures: Boolean, motionEngine: Boolean = true): ThemeStudio {
        var s = this
        if (!presets2) s = s.copy(gradient = 0, contrast = ContrastLevel.STANDARD, type = s.type.takeUnless { it == TypeStyle.BOLD })
        if (!textures) s = s.copy(texture = TextureSettings())
        if (!motionEngine && s.motion == MotionLevel.ENHANCED) s = s.copy(motion = MotionLevel.STANDARD)
        return s
    }

    companion object {
        const val RGB_MASK = 0xFFFFFF
        const val MIN_OPACITY = 40
        const val MAX_OPACITY = 100
        const val MAX_GRADIENT = 100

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
        reduceMotion = studio.motion.reduced,
        iconShape = iconShape,
        iconStyle = iconStyle,
        iconSizePercent = iconSizePercent.coerceIn(LauncherSettings.MIN_ICON_SIZE, LauncherSettings.MAX_ICON_SIZE),
    )

    /** A preset's theme and look; motion and contrast stay the user's own (they are about comfort, not looks). */
    fun with(preset: ThemePreset): ThemeDraft = copy(theme = preset.theme, mode = preset.mode ?: mode, studio = preset.studio.comfortOf(studio))

    /** The theme's own look again, keeping the theme, light or dark, the icons, motion and contrast. */
    fun reset(): ThemeDraft = copy(studio = ThemeStudio().comfortOf(studio))

    companion object {
        fun from(settings: LauncherSettings): ThemeDraft = ThemeDraft(
            theme = settings.appTheme,
            mode = settings.themeMode,
            studio = settings.studio.let { if (settings.reduceMotion && !it.motion.reduced) it.copy(motion = MotionLevel.REDUCED) else it },
            iconShape = settings.iconShape,
            iconStyle = settings.iconStyle,
            iconSizePercent = settings.iconSizePercent,
        )
    }
}

/** This look with [user]'s motion level and contrast, which no preset or reset changes. */
fun ThemeStudio.comfortOf(user: ThemeStudio): ThemeStudio = copy(motion = user.motion, contrast = user.contrast)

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

        /**
         * THEME_PRESETS_2 (1.25): the brief's seven looks, from the named accents ([AccentPalette]).
         * Glow is a soft wash behind things, never on text (1.23 removed glowing text).
         */
        val SECOND = listOf(
            ThemePreset(
                "midnight_neon", "Midnight Neon", "Deep charcoal, electric blue and cyan, a soft glow behind",
                AppTheme.GRAPHITE,
                ThemeStudio(accent = 0x2F6BFF, secondaryAccent = 0x00D8F0, cards = CardStyle.OUTLINED, gradient = 35),
                ThemeMode.DARK,
            ),
            ThemePreset(
                "aurora", "Aurora", "Deep navy, teal and violet in soft gradients",
                AppTheme.AI_CORE,
                ThemeStudio(
                    accent = 0x0F9D8F, secondaryAccent = 0x7C4DFF, corners = CornerStyle.ROUNDER, gradient = 60,
                    texture = TextureSettings(Texture.MESH, opacity = 14, scale = 150, tint = TextureTint.SECONDARY),
                ),
                ThemeMode.DARK,
            ),
            ThemePreset(
                "solar_pop", "Solar Pop", "Warm cream with coral, amber and orange",
                AppTheme.STUDIO,
                ThemeStudio(
                    accent = 0xFF6F61, secondaryAccent = 0xFFB300, background = BackgroundStyle.TINTED, corners = CornerStyle.ROUNDER,
                    type = TypeStyle.STANDARD, density = Density.COMFORTABLE, gradient = 30,
                    texture = TextureSettings(Texture.DOTS, opacity = 10, tint = TextureTint.SECONDARY),
                ),
                ThemeMode.LIGHT,
            ),
            ThemePreset(
                "cyber_violet", "Cyber Violet", "Dark purple, neon violet and magenta on a fine grid",
                AppTheme.AI_CORE,
                ThemeStudio(
                    accent = 0x7C4DFF, secondaryAccent = 0xE0349A, background = BackgroundStyle.TINTED, cards = CardStyle.OUTLINED,
                    corners = CornerStyle.SOFT, gradient = 35,
                    texture = TextureSettings(Texture.GRID, opacity = 12, tint = TextureTint.ACCENT),
                ),
                ThemeMode.DARK,
            ),
            ThemePreset(
                "frosted_glass", "Frosted Glass", "See-through panels, a frosted finish and soft depth",
                AppTheme.LIQUID_GLASS,
                ThemeStudio(cards = CardStyle.GLASS, corners = CornerStyle.ROUNDER, texture = TextureSettings(Texture.FROSTED, opacity = 18, softness = 1)),
            ),
            ThemePreset(
                "creative_minimal", "Creative Minimal", "Black and white, bold type, one accent, a paper grain",
                AppTheme.MONOCHROME,
                ThemeStudio(
                    accent = 0xFF6D2E, cards = CardStyle.OUTLINED, corners = CornerStyle.SOFT, type = TypeStyle.BOLD,
                    texture = TextureSettings(Texture.PAPER, opacity = 12),
                ),
            ),
            ThemePreset(
                "fresh_mint", "Fresh Mint", "Soft neutrals with mint green and emerald",
                AppTheme.GRAPHITE,
                ThemeStudio(accent = 0x10B981, secondaryAccent = 0x2DD4BF, background = BackgroundStyle.TINTED, corners = CornerStyle.ROUNDED, gradient = 25),
                ThemeMode.LIGHT,
            ),
        )

        /** The presets of this build: the seven of 1.25 first where THEME_PRESETS_2 is on. */
        fun available(presets2: Boolean): List<ThemePreset> = if (presets2) SECOND + ALL else ALL

        fun byId(id: String): ThemePreset? = ALL.firstOrNull { it.id == id } ?: SECOND.firstOrNull { it.id == id }
    }
}
