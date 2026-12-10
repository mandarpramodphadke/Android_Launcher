package com.ailauncher.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppTheme

/**
 * Hand-tuned colour schemes. Every role is set explicitly (Material's defaults would otherwise mix
 * baseline purple surfaces into these themes), and every text/background pair is verified to meet
 * WCAG AA contrast by ColorSchemeContrastTest, so no theme can put dark text on a dark surface.
 */
object LauncherColorSchemes {

    /** Themes that take their accents from the wallpaper (Android 12+). */
    fun usesWallpaperColors(theme: AppTheme): Boolean = theme == AppTheme.MATERIAL_YOU || theme == AppTheme.AMOLED || theme == AppTheme.LIQUID_GLASS

    /**
     * @param dark resolved brightness (always true for themes without a light variant).
     * @param dynamic the system's wallpaper-based scheme for [dark], or null (Android 10/11, tests).
     */
    fun forTheme(theme: AppTheme, dark: Boolean, dynamic: ColorScheme? = null): ColorScheme = when (theme) {
        AppTheme.MATERIAL_YOU -> dynamic ?: classic(dark)
        AppTheme.CLASSIC -> classic(dark)
        AppTheme.AMOLED -> amoled(dynamic?.takeIf { dark } ?: classic(dark = true))
        AppTheme.COLORFUL -> colorful(dark)
        AppTheme.NEON -> neon()
        AppTheme.MONOCHROME -> monochrome(dark)
        AppTheme.CYBER_TECH -> cyberMinimal(dark)
        AppTheme.SYSTEM_MONITOR -> systemMonitor(dark)
        AppTheme.AI_CORE -> aiCore(dark)
        AppTheme.TERMINAL -> if (dark) terminal() else terminalPaper()
        AppTheme.GRAPHITE -> graphite(dark)
        AppTheme.AMOLED_PRO -> amoledPro()
        // Liquid Glass takes its accents from the wallpaper where Android offers them (12+).
        AppTheme.LIQUID_GLASS -> dynamic?.let { StudioColors.withAccents(liquidGlass(dark), dark, it.primary, it.secondary) } ?: liquidGlass(dark)
        AppTheme.STUDIO -> studio(dark)
    }

    /** Accent per [AppCategory] (by ordinal) for themes that colour-code the drawer, else null. */
    fun categoryColors(theme: AppTheme, dark: Boolean): List<Color>? = when (theme) {
        AppTheme.COLORFUL -> if (dark) colorfulCategoriesDark else colorfulCategoriesLight
        AppTheme.NEON -> neonCategories
        else -> null
    }

    // ---------------------------------------------------------------------------------------- //

    fun classic(dark: Boolean): ColorScheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFFA5B4FC), onPrimary = Color(0xFF1E1B4B),
            primaryContainer = Color(0xFF3730A3), onPrimaryContainer = Color(0xFFE0E7FF),
            inversePrimary = Color(0xFF4F46E5),
            secondary = Color(0xFFC4B5FD), onSecondary = Color(0xFF2E1065),
            secondaryContainer = Color(0xFF5B21B6), onSecondaryContainer = Color(0xFFEDE9FE),
            tertiary = Color(0xFF5EEAD4), onTertiary = Color(0xFF003731),
            tertiaryContainer = Color(0xFF115E59), onTertiaryContainer = Color(0xFFCCFBF1),
            background = Color(0xFF131318), onBackground = Color(0xFFE4E1E9),
            surface = Color(0xFF131318), onSurface = Color(0xFFE4E1E9),
            surfaceVariant = Color(0xFF46464F), onSurfaceVariant = Color(0xFFC7C5D0),
            surfaceTint = Color(0xFFA5B4FC),
            inverseSurface = Color(0xFFE4E1E9), inverseOnSurface = Color(0xFF303036),
            error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
            outline = Color(0xFF918F9A), outlineVariant = Color(0xFF46464F), scrim = Color.Black,
            surfaceBright = Color(0xFF39383F), surfaceDim = Color(0xFF131318),
            surfaceContainerLowest = Color(0xFF0E0E13), surfaceContainerLow = Color(0xFF1B1B21),
            surfaceContainer = Color(0xFF1F1F25), surfaceContainerHigh = Color(0xFF2A292F),
            surfaceContainerHighest = Color(0xFF35343A),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF4F46E5), onPrimary = Color.White,
            primaryContainer = Color(0xFFE0E7FF), onPrimaryContainer = Color(0xFF1E1B4B),
            inversePrimary = Color(0xFFC0C1FF),
            secondary = Color(0xFF7C3AED), onSecondary = Color.White,
            secondaryContainer = Color(0xFFEDE9FE), onSecondaryContainer = Color(0xFF2E1065),
            tertiary = Color(0xFF0F766E), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFCCFBF1), onTertiaryContainer = Color(0xFF042F2E),
            background = Color(0xFFFBFBFF), onBackground = Color(0xFF1B1B21),
            surface = Color(0xFFFBFBFF), onSurface = Color(0xFF1B1B21),
            surfaceVariant = Color(0xFFE4E1EC), onSurfaceVariant = Color(0xFF46464F),
            surfaceTint = Color(0xFF4F46E5),
            inverseSurface = Color(0xFF303036), inverseOnSurface = Color(0xFFF2EFF7),
            error = Color(0xFFBA1A1A), onError = Color.White,
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
            outline = Color(0xFF777680), outlineVariant = Color(0xFFC7C5D0), scrim = Color.Black,
            surfaceBright = Color(0xFFFBFBFF), surfaceDim = Color(0xFFDBD9E0),
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF5F5FC),
            surfaceContainer = Color(0xFFEFEFF7), surfaceContainerHigh = Color(0xFFE9E9F1),
            surfaceContainerHighest = Color(0xFFE3E3EB),
        )
    }

    /** True-black variant of any dark scheme (keeps its accents, e.g. Material You's). */
    fun amoled(base: ColorScheme): ColorScheme = base.copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0B0B0B),
        surfaceContainer = Color(0xFF121212),
        surfaceContainerHigh = Color(0xFF1A1A1A),
        surfaceContainerHighest = Color(0xFF232323),
        surfaceBright = Color(0xFF2C2C2C),
        surfaceVariant = Color(0xFF1C1C1C),
        outlineVariant = Color(0xFF2E2E2E),
    )

    fun colorful(dark: Boolean): ColorScheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFFFFB0C8), onPrimary = Color(0xFF5E1133),
            primaryContainer = Color(0xFF8E2350), onPrimaryContainer = Color(0xFFFFD9E4),
            inversePrimary = Color(0xFFC2185B),
            secondary = Color(0xFFFFB77C), onSecondary = Color(0xFF4A2800),
            secondaryContainer = Color(0xFF6A3B00), onSecondaryContainer = Color(0xFFFFDCC2),
            tertiary = Color(0xFFD0BCFF), onTertiary = Color(0xFF3B0B91),
            tertiaryContainer = Color(0xFF5B21B6), onTertiaryContainer = Color(0xFFEADDFF),
            background = Color(0xFF1A1113), onBackground = Color(0xFFF0DEE0),
            surface = Color(0xFF1A1113), onSurface = Color(0xFFF0DEE0),
            surfaceVariant = Color(0xFF524346), onSurfaceVariant = Color(0xFFD7C1C4),
            surfaceTint = Color(0xFFFFB0C8),
            inverseSurface = Color(0xFFF0DEE0), inverseOnSurface = Color(0xFF382E30),
            error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
            outline = Color(0xFFA08C8F), outlineVariant = Color(0xFF524346), scrim = Color.Black,
            surfaceBright = Color(0xFF42373A), surfaceDim = Color(0xFF1A1113),
            surfaceContainerLowest = Color(0xFF140C0E), surfaceContainerLow = Color(0xFF22191B),
            surfaceContainer = Color(0xFF271D1F), surfaceContainerHigh = Color(0xFF322729),
            surfaceContainerHighest = Color(0xFF3D3234),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFFC2185B), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFD9E4), onPrimaryContainer = Color(0xFF3E001D),
            inversePrimary = Color(0xFFFFB0C8),
            secondary = Color(0xFFC2410C), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFDBC8), onSecondaryContainer = Color(0xFF331100),
            tertiary = Color(0xFF6D28D9), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFEADDFF), onTertiaryContainer = Color(0xFF25005A),
            background = Color(0xFFFFF8F6), onBackground = Color(0xFF231918),
            surface = Color(0xFFFFF8F6), onSurface = Color(0xFF231918),
            surfaceVariant = Color(0xFFF4DDE1), onSurfaceVariant = Color(0xFF524346),
            surfaceTint = Color(0xFFC2185B),
            inverseSurface = Color(0xFF392E2F), inverseOnSurface = Color(0xFFFFEDEF),
            error = Color(0xFFBA1A1A), onError = Color.White,
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
            outline = Color(0xFF847376), outlineVariant = Color(0xFFD6C2C5), scrim = Color.Black,
            surfaceBright = Color(0xFFFFF8F6), surfaceDim = Color(0xFFE8D6D9),
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFF0F2),
            surfaceContainer = Color(0xFFFCE8EC), surfaceContainerHigh = Color(0xFFF7E2E6),
            surfaceContainerHighest = Color(0xFFF1DCE0),
        )
    }

    /** Always dark: deep-night surfaces with electric cyan, magenta and lime accents. */
    fun neon(): ColorScheme = darkColorScheme(
        primary = Color(0xFF00E5FF), onPrimary = Color(0xFF00363D),
        primaryContainer = Color(0xFF00363D), onPrimaryContainer = Color(0xFF7DF4FF),
        inversePrimary = Color(0xFF006874),
        secondary = Color(0xFFFF4FD8), onSecondary = Color(0xFF3F0035),
        secondaryContainer = Color(0xFF5C0050), onSecondaryContainer = Color(0xFFFFD7F3),
        tertiary = Color(0xFFC6FF00), onTertiary = Color(0xFF2A3600),
        tertiaryContainer = Color(0xFF3A4A00), onTertiaryContainer = Color(0xFFE4FF8A),
        background = Color(0xFF07040F), onBackground = Color(0xFFEEE8FF),
        surface = Color(0xFF07040F), onSurface = Color(0xFFEEE8FF),
        surfaceVariant = Color(0xFF241C3A), onSurfaceVariant = Color(0xFFC3B9E6),
        surfaceTint = Color(0xFF00E5FF),
        inverseSurface = Color(0xFFEEE8FF), inverseOnSurface = Color(0xFF1B152F),
        error = Color(0xFFFF5C8A), onError = Color(0xFF4A0016),
        errorContainer = Color(0xFF5C0024), onErrorContainer = Color(0xFFFFD9DF),
        outline = Color(0xFF6E5FB5), outlineVariant = Color(0xFF2E2550), scrim = Color.Black,
        surfaceBright = Color(0xFF2B2245), surfaceDim = Color(0xFF07040F),
        surfaceContainerLowest = Color(0xFF030108), surfaceContainerLow = Color(0xFF0E0A1A),
        surfaceContainer = Color(0xFF140F24), surfaceContainerHigh = Color(0xFF1B152F),
        surfaceContainerHighest = Color(0xFF241C3A),
    )

    fun monochrome(dark: Boolean): ColorScheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFFF2F2F2), onPrimary = Color(0xFF111111),
            primaryContainer = Color(0xFF3A3A3A), onPrimaryContainer = Color(0xFFF2F2F2),
            inversePrimary = Color(0xFF3A3A3A),
            secondary = Color(0xFFC7C7C7), onSecondary = Color(0xFF1A1A1A),
            secondaryContainer = Color(0xFF333333), onSecondaryContainer = Color(0xFFEDEDED),
            tertiary = Color(0xFFDADADA), onTertiary = Color(0xFF1A1A1A),
            tertiaryContainer = Color(0xFF2E2E2E), onTertiaryContainer = Color(0xFFEDEDED),
            background = Color(0xFF0F0F0F), onBackground = Color(0xFFEDEDED),
            surface = Color(0xFF0F0F0F), onSurface = Color(0xFFEDEDED),
            surfaceVariant = Color(0xFF2A2A2A), onSurfaceVariant = Color(0xFFBDBDBD),
            surfaceTint = Color(0xFFF2F2F2),
            inverseSurface = Color(0xFFEDEDED), inverseOnSurface = Color(0xFF1F1F1F),
            error = Color(0xFFF2B8B5), onError = Color(0xFF601410),
            errorContainer = Color(0xFF8C1D18), onErrorContainer = Color(0xFFF9DEDC),
            outline = Color(0xFF8A8A8A), outlineVariant = Color(0xFF3A3A3A), scrim = Color.Black,
            surfaceBright = Color(0xFF363636), surfaceDim = Color(0xFF0F0F0F),
            surfaceContainerLowest = Color(0xFF0A0A0A), surfaceContainerLow = Color(0xFF171717),
            surfaceContainer = Color(0xFF1C1C1C), surfaceContainerHigh = Color(0xFF262626),
            surfaceContainerHighest = Color(0xFF313131),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF111111), onPrimary = Color.White,
            primaryContainer = Color(0xFFE4E4E4), onPrimaryContainer = Color(0xFF111111),
            inversePrimary = Color(0xFFDDDDDD),
            secondary = Color(0xFF4A4A4A), onSecondary = Color.White,
            secondaryContainer = Color(0xFFEBEBEB), onSecondaryContainer = Color(0xFF1A1A1A),
            tertiary = Color(0xFF333333), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFDDDDDD), onTertiaryContainer = Color(0xFF111111),
            background = Color.White, onBackground = Color(0xFF111111),
            surface = Color.White, onSurface = Color(0xFF111111),
            surfaceVariant = Color(0xFFEEEEEE), onSurfaceVariant = Color(0xFF4D4D4D),
            surfaceTint = Color(0xFF111111),
            inverseSurface = Color(0xFF1F1F1F), inverseOnSurface = Color(0xFFF2F2F2),
            error = Color(0xFFB3261E), onError = Color.White,
            errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
            outline = Color(0xFF7A7A7A), outlineVariant = Color(0xFFCCCCCC), scrim = Color.Black,
            surfaceBright = Color.White, surfaceDim = Color(0xFFDEDEDE),
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F7F7),
            surfaceContainer = Color(0xFFF1F1F1), surfaceContainerHigh = Color(0xFFEBEBEB),
            surfaceContainerHighest = Color(0xFFE5E5E5),
        )
    }

    // Ordered like AppCategory: PRODUCTIVITY, COMMUNICATION, SOCIAL, FINANCE, SHOPPING, MEDIA,
    // PHOTOGRAPHY, GAMES, TRAVEL, HEALTH, EDUCATION, NEWS, UTILITIES.
    private val colorfulCategoriesLight = listOf(
        Color(0xFF1D4ED8), Color(0xFF047857), Color(0xFFC2185B), Color(0xFF3F6212), Color(0xFFC2410C),
        Color(0xFFBE123C), Color(0xFFA21CAF), Color(0xFF6D28D9), Color(0xFF0369A1), Color(0xFF0E7490),
        Color(0xFFA34805), Color(0xFF854D0E), Color(0xFF475569),
    )

    private val colorfulCategoriesDark = listOf(
        Color(0xFF93C5FD), Color(0xFF6EE7B7), Color(0xFFF9A8D4), Color(0xFFBEF264), Color(0xFFFDBA74),
        Color(0xFFFDA4AF), Color(0xFFF0ABFC), Color(0xFFC4B5FD), Color(0xFF7DD3FC), Color(0xFF67E8F9),
        Color(0xFFFCD34D), Color(0xFFFEF08A), Color(0xFFCBD5E1),
    )

    private val neonCategories = listOf(
        Color(0xFF4DA3FF), Color(0xFF00FFA3), Color(0xFFFF4FD8), Color(0xFFC6FF00), Color(0xFFFF9E3D),
        Color(0xFFFF3D7F), Color(0xFFE879F9), Color(0xFFB388FF), Color(0xFF00E5FF), Color(0xFF69F0AE),
        Color(0xFFFFE600), Color(0xFFFFD166), Color(0xFFB0BEC5),
    )

    init {
        check(colorfulCategoriesLight.size == AppCategory.entries.size)
        check(colorfulCategoriesDark.size == AppCategory.entries.size)
        check(neonCategories.size == AppCategory.entries.size)
    }

    // ------------------------------------------------------------------ TECH_UI (1.15) //

    /** THEME_STUDIO "Cyber Minimal" (was 1.15's navy Cyber Tech): graphite and black, cyan, electric blue and lime. */
    fun cyberMinimal(dark: Boolean): ColorScheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFF3DD9F5), onPrimary = Color(0xFF00262E), primaryContainer = Color(0xFF0B3A45), onPrimaryContainer = Color(0xFFC8F6FF),
            inversePrimary = Color(0xFF00788F), secondary = Color(0xFF7B95FF), onSecondary = Color(0xFF0A1240),
            secondaryContainer = Color(0xFF1B2766), onSecondaryContainer = Color(0xFFDCE3FF), tertiary = Color(0xFFB6F05A),
            onTertiary = Color(0xFF1A2A00), tertiaryContainer = Color(0xFF2E4410), onTertiaryContainer = Color(0xFFE5FBC4),
            background = Color(0xFF0A0C0F), onBackground = Color(0xFFE6EAEF), surface = Color(0xFF0A0C0F), onSurface = Color(0xFFE6EAEF),
            surfaceVariant = Color(0xFF1A1F26), onSurfaceVariant = Color(0xFF9AA6B2), surfaceTint = Color(0xFF3DD9F5),
            inverseSurface = Color(0xFFE6EAEF), inverseOnSurface = Color(0xFF1A1F25), error = Color(0xFFFF8A80), onError = Color(0xFF3B0300),
            errorContainer = Color(0xFF5C0F0A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF5F6A77),
            outlineVariant = Color(0xFF20262D), scrim = Color(0xFF000000), surfaceBright = Color(0xFF2A313A), surfaceDim = Color(0xFF0A0C0F),
            surfaceContainerLowest = Color(0xFF050608), surfaceContainerLow = Color(0xFF101317), surfaceContainer = Color(0xFF14181D),
            surfaceContainerHigh = Color(0xFF1A1F25), surfaceContainerHighest = Color(0xFF20262E),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF00707F), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFCCF3FA), onPrimaryContainer = Color(0xFF00363F),
            inversePrimary = Color(0xFF3DD9F5), secondary = Color(0xFF2F54EB), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFDCE3FF), onSecondaryContainer = Color(0xFF0B1A5C), tertiary = Color(0xFF4A780E),
            onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFE3F7C4), onTertiaryContainer = Color(0xFF1F3300),
            background = Color(0xFFF6F8FA), onBackground = Color(0xFF0E1217), surface = Color(0xFFF6F8FA), onSurface = Color(0xFF0E1217),
            surfaceVariant = Color(0xFFDDE3E9), onSurfaceVariant = Color(0xFF3F4954), surfaceTint = Color(0xFF00707F),
            inverseSurface = Color(0xFF2B3138), inverseOnSurface = Color(0xFFEEF1F4), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002), outline = Color(0xFF6B7682),
            outlineVariant = Color(0xFFC3CBD3), scrim = Color(0xFF000000), surfaceBright = Color(0xFFF6F8FA), surfaceDim = Color(0xFFD7DCE1),
            surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFEEF1F4), surfaceContainer = Color(0xFFE8ECF0),
            surfaceContainerHigh = Color(0xFFE2E7EC), surfaceContainerHighest = Color(0xFFDCE2E8),
        )
    }

    /** TECH_UI: graphite surfaces; green, amber and red mean good, warning and problem. */
    fun systemMonitor(dark: Boolean): ColorScheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFF4ADE80), onPrimary = Color(0xFF052E16), primaryContainer = Color(0xFF14532D), onPrimaryContainer = Color(0xFFDCFCE7),
            inversePrimary = Color(0xFF15803D), secondary = Color(0xFFFBBF24), onSecondary = Color(0xFF422006),
            secondaryContainer = Color(0xFF713F12), onSecondaryContainer = Color(0xFFFEF3C7), tertiary = Color(0xFFF87171),
            onTertiary = Color(0xFF450A0A), tertiaryContainer = Color(0xFF7F1D1D), onTertiaryContainer = Color(0xFFFEE2E2),
            background = Color(0xFF0F1112), onBackground = Color(0xFFE4E7E5), surface = Color(0xFF0F1112), onSurface = Color(0xFFE4E7E5),
            surfaceVariant = Color(0xFF262B29), onSurfaceVariant = Color(0xFFAEB6B1), surfaceTint = Color(0xFF4ADE80),
            inverseSurface = Color(0xFFE4E7E5), inverseOnSurface = Color(0xFF222624), error = Color(0xFFFCA5A5), onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2), outline = Color(0xFF7A837E),
            outlineVariant = Color(0xFF2D3330), scrim = Color(0xFF000000), surfaceBright = Color(0xFF343A37), surfaceDim = Color(0xFF0F1112),
            surfaceContainerLowest = Color(0xFF0A0C0D), surfaceContainerLow = Color(0xFF161A19), surfaceContainer = Color(0xFF1A1E1D),
            surfaceContainerHigh = Color(0xFF222725), surfaceContainerHighest = Color(0xFF2B302E),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF15803D), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFDCFCE7), onPrimaryContainer = Color(0xFF052E16),
            inversePrimary = Color(0xFF4ADE80), secondary = Color(0xFFB45309), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFEF3C7), onSecondaryContainer = Color(0xFF451A03), tertiary = Color(0xFFB91C1C),
            onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFFEE2E2), onTertiaryContainer = Color(0xFF450A0A),
            background = Color(0xFFF7F8F7), onBackground = Color(0xFF171A19), surface = Color(0xFFF7F8F7), onSurface = Color(0xFF171A19),
            surfaceVariant = Color(0xFFE1E6E3), onSurfaceVariant = Color(0xFF434A46), surfaceTint = Color(0xFF15803D),
            inverseSurface = Color(0xFF2B302E), inverseOnSurface = Color(0xFFEEF1EF), error = Color(0xFFB3261E), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B), outline = Color(0xFF737B76),
            outlineVariant = Color(0xFFC5CCC8), scrim = Color(0xFF000000), surfaceBright = Color(0xFFF7F8F7), surfaceDim = Color(0xFFD8DCDA),
            surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF1F3F2), surfaceContainer = Color(0xFFEBEEEC),
            surfaceContainerHigh = Color(0xFFE5E8E6), surfaceContainerHighest = Color(0xFFDFE3E1),
        )
    }

    /** TECH_UI: deep violet surfaces with lavender and cyan accents. */
    fun aiCore(dark: Boolean): ColorScheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFFB4A2FF), onPrimary = Color(0xFF24125E), primaryContainer = Color(0xFF3F2A8C), onPrimaryContainer = Color(0xFFEDE7FF),
            inversePrimary = Color(0xFF6D4FD6), secondary = Color(0xFF67E8F9), onSecondary = Color(0xFF083344),
            secondaryContainer = Color(0xFF155E75), onSecondaryContainer = Color(0xFFCFFAFE), tertiary = Color(0xFFF0ABFC),
            onTertiary = Color(0xFF4A044E), tertiaryContainer = Color(0xFF701A75), onTertiaryContainer = Color(0xFFFAE8FF),
            background = Color(0xFF100C1F), onBackground = Color(0xFFE8E4F5), surface = Color(0xFF100C1F), onSurface = Color(0xFFE8E4F5),
            surfaceVariant = Color(0xFF2A2440), onSurfaceVariant = Color(0xFFB9B2D3), surfaceTint = Color(0xFFB4A2FF),
            inverseSurface = Color(0xFFE8E4F5), inverseOnSurface = Color(0xFF241E38), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF7F77A0),
            outlineVariant = Color(0xFF2F2848), scrim = Color(0xFF000000), surfaceBright = Color(0xFF373052), surfaceDim = Color(0xFF100C1F),
            surfaceContainerLowest = Color(0xFF0A0716), surfaceContainerLow = Color(0xFF171229), surfaceContainer = Color(0xFF1B1630),
            surfaceContainerHigh = Color(0xFF241E3A), surfaceContainerHighest = Color(0xFF2E2746),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF5B3CC4), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFEDE7FF), onPrimaryContainer = Color(0xFF1D0C55),
            inversePrimary = Color(0xFFB4A2FF), secondary = Color(0xFF0E7490), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFCFFAFE), onSecondaryContainer = Color(0xFF083344), tertiary = Color(0xFFA21CAF),
            onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFFAE8FF), onTertiaryContainer = Color(0xFF4A044E),
            background = Color(0xFFFCFAFF), onBackground = Color(0xFF1B1726), surface = Color(0xFFFCFAFF), onSurface = Color(0xFF1B1726),
            surfaceVariant = Color(0xFFE7E2F3), onSurfaceVariant = Color(0xFF48435A), surfaceTint = Color(0xFF5B3CC4),
            inverseSurface = Color(0xFF302B3D), inverseOnSurface = Color(0xFFF4F0FC), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002), outline = Color(0xFF79738C),
            outlineVariant = Color(0xFFCBC5DA), scrim = Color(0xFF000000), surfaceBright = Color(0xFFFCFAFF), surfaceDim = Color(0xFFDDD8E8),
            surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF6F2FD), surfaceContainer = Color(0xFFF0ECF8),
            surfaceContainerHigh = Color(0xFFEAE6F3), surfaceContainerHighest = Color(0xFFE4E0ED),
        )
    }

    /** TECH_UI, always dark: near-black with terminal green text and a monospace type scale. */
    fun terminal(): ColorScheme =
        darkColorScheme(
            primary = Color(0xFF3FD068), onPrimary = Color(0xFF03210C), primaryContainer = Color(0xFF0F3B1C), onPrimaryContainer = Color(0xFFBFF5CC),
            inversePrimary = Color(0xFF1A7F37), secondary = Color(0xFFE3B341), onSecondary = Color(0xFF2E2003),
            secondaryContainer = Color(0xFF4A3708), onSecondaryContainer = Color(0xFFF8E3AE), tertiary = Color(0xFF6CB6FF),
            onTertiary = Color(0xFF05213F), tertiaryContainer = Color(0xFF0F3460), onTertiaryContainer = Color(0xFFCDE6FF),
            background = Color(0xFF050805), onBackground = Color(0xFFC9F2CF), surface = Color(0xFF050805), onSurface = Color(0xFFC9F2CF),
            surfaceVariant = Color(0xFF132018), onSurfaceVariant = Color(0xFF86B892), surfaceTint = Color(0xFF3FD068),
            inverseSurface = Color(0xFFC9F2CF), inverseOnSurface = Color(0xFF0E1A11), error = Color(0xFFFF7B72), onError = Color(0xFF3D0300),
            errorContainer = Color(0xFF5C0B06), onErrorContainer = Color(0xFFFFDCD7), outline = Color(0xFF4F7A5A),
            outlineVariant = Color(0xFF1B2B20), scrim = Color(0xFF000000), surfaceBright = Color(0xFF1C2B21), surfaceDim = Color(0xFF050805),
            surfaceContainerLowest = Color(0xFF020402), surfaceContainerLow = Color(0xFF0A100B), surfaceContainer = Color(0xFF0D150F),
            surfaceContainerHigh = Color(0xFF121C14), surfaceContainerHighest = Color(0xFF18241B),
        )

    /** THEME_STUDIO: System Terminal's light variant, dark green and amber on warm paper. */
    fun terminalPaper(): ColorScheme =
        lightColorScheme(
            primary = Color(0xFF1A6B32), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFCFEBD5), onPrimaryContainer = Color(0xFF0A2E14),
            inversePrimary = Color(0xFF3FD068), secondary = Color(0xFF8A5A00), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFF6E3B4), onSecondaryContainer = Color(0xFF2E1F00), tertiary = Color(0xFF1F5FAD),
            onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFD6E6FA), onTertiaryContainer = Color(0xFF0A2547),
            background = Color(0xFFF3F1E7), onBackground = Color(0xFF102414), surface = Color(0xFFF3F1E7), onSurface = Color(0xFF102414),
            surfaceVariant = Color(0xFFDCDACB), onSurfaceVariant = Color(0xFF3D4A3F), surfaceTint = Color(0xFF1A6B32),
            inverseSurface = Color(0xFF1C2A1E), inverseOnSurface = Color(0xFFECE9DE), error = Color(0xFFB3261E), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B), outline = Color(0xFF6D786E),
            outlineVariant = Color(0xFFC5C6B6), scrim = Color(0xFF000000), surfaceBright = Color(0xFFF3F1E7), surfaceDim = Color(0xFFD6D3C6),
            surfaceContainerLowest = Color(0xFFFAF9F3), surfaceContainerLow = Color(0xFFECE9DE), surfaceContainer = Color(0xFFE6E3D7),
            surfaceContainerHigh = Color(0xFFE0DDD0), surfaceContainerHighest = Color(0xFFD9D6C8),
        )

    /** TECH_UI: neutral greys with a calm blue accent; the quietest technical theme. */
    fun graphite(dark: Boolean): ColorScheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFF9EC2FF), onPrimary = Color(0xFF0A2A5C), primaryContainer = Color(0xFF1F3F73), onPrimaryContainer = Color(0xFFD8E6FF),
            inversePrimary = Color(0xFF2E5CA8), secondary = Color(0xFFB8C4D6), onSecondary = Color(0xFF1F2937),
            secondaryContainer = Color(0xFF374151), onSecondaryContainer = Color(0xFFE5E9F0), tertiary = Color(0xFFF5B97A),
            onTertiary = Color(0xFF3D2200), tertiaryContainer = Color(0xFF5C3A0E), onTertiaryContainer = Color(0xFFFFE2C2),
            background = Color(0xFF161718), onBackground = Color(0xFFE3E4E6), surface = Color(0xFF161718), onSurface = Color(0xFFE3E4E6),
            surfaceVariant = Color(0xFF2C2E31), onSurfaceVariant = Color(0xFFB4B7BC), surfaceTint = Color(0xFF9EC2FF),
            inverseSurface = Color(0xFFE3E4E6), inverseOnSurface = Color(0xFF2A2B2E), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF85898F),
            outlineVariant = Color(0xFF36383C), scrim = Color(0xFF000000), surfaceBright = Color(0xFF3A3C3F), surfaceDim = Color(0xFF161718),
            surfaceContainerLowest = Color(0xFF101112), surfaceContainerLow = Color(0xFF1C1D1F), surfaceContainer = Color(0xFF202124),
            surfaceContainerHigh = Color(0xFF2A2B2E), surfaceContainerHighest = Color(0xFF343538),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF1F5AB8), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFD8E6FF), onPrimaryContainer = Color(0xFF0A2A5C),
            inversePrimary = Color(0xFF9EC2FF), secondary = Color(0xFF4B5563), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFE5E9F0), onSecondaryContainer = Color(0xFF1F2937), tertiary = Color(0xFF9A4A00),
            onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFFFE2C2), onTertiaryContainer = Color(0xFF331A00),
            background = Color(0xFFF8F9FA), onBackground = Color(0xFF1A1B1D), surface = Color(0xFFF8F9FA), onSurface = Color(0xFF1A1B1D),
            surfaceVariant = Color(0xFFE2E4E8), onSurfaceVariant = Color(0xFF44474C), surfaceTint = Color(0xFF1F5AB8),
            inverseSurface = Color(0xFF2E3033), inverseOnSurface = Color(0xFFF0F1F3), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002), outline = Color(0xFF74777D),
            outlineVariant = Color(0xFFC6C9CE), scrim = Color(0xFF000000), surfaceBright = Color(0xFFF8F9FA), surfaceDim = Color(0xFFD9DADD),
            surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF2F3F5), surfaceContainer = Color(0xFFECEDEF),
            surfaceContainerHigh = Color(0xFFE6E7EA), surfaceContainerHighest = Color(0xFFE0E2E5),
        )
    }

    /** TECH_UI, always dark: true black everywhere, dimmed text and one muted accent for OLED screens at night. */
    fun amoledPro(): ColorScheme =
        darkColorScheme(
            primary = Color(0xFF8AB4F8), onPrimary = Color(0xFF0A2A5C), primaryContainer = Color(0xFF16233A), onPrimaryContainer = Color(0xFFD6E4FF),
            inversePrimary = Color(0xFF2E5CA8), secondary = Color(0xFFA9B4C2), onSecondary = Color(0xFF1A1F26),
            secondaryContainer = Color(0xFF1A1F26), onSecondaryContainer = Color(0xFFD9DEE5), tertiary = Color(0xFFE6B87A),
            onTertiary = Color(0xFF2E1B00), tertiaryContainer = Color(0xFF2A1E0E), onTertiaryContainer = Color(0xFFF5DDBC),
            background = Color(0xFF000000), onBackground = Color(0xFFD4D4D4), surface = Color(0xFF000000), onSurface = Color(0xFFD4D4D4),
            surfaceVariant = Color(0xFF141414), onSurfaceVariant = Color(0xFF9E9E9E), surfaceTint = Color(0xFF8AB4F8),
            inverseSurface = Color(0xFFD4D4D4), inverseOnSurface = Color(0xFF141414), error = Color(0xFFF2B8B5), onError = Color(0xFF601410),
            errorContainer = Color(0xFF3B0B09), onErrorContainer = Color(0xFFF9DEDC), outline = Color(0xFF6E6E6E),
            outlineVariant = Color(0xFF1F1F1F), scrim = Color(0xFF000000), surfaceBright = Color(0xFF1F1F1F), surfaceDim = Color(0xFF000000),
            surfaceContainerLowest = Color(0xFF000000), surfaceContainerLow = Color(0xFF070707), surfaceContainer = Color(0xFF0C0C0C),
            surfaceContainerHigh = Color(0xFF121212), surfaceContainerHighest = Color(0xFF1A1A1A),
        )

    // -------------------------------------------------------------- THEME_STUDIO (1.18) //

    /**
     * Liquid Glass. These are the opaque colours: AiLauncherTheme makes the screen background and
     * plain surfaces see-through (StudioColors.glassify) only as far as text stays readable.
     */
    fun liquidGlass(dark: Boolean): ColorScheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFF8EC5FF), onPrimary = Color(0xFF00315E), primaryContainer = Color(0xFF1C3F66), onPrimaryContainer = Color(0xFFD6E9FF),
            inversePrimary = Color(0xFF2D6CB0), secondary = Color(0xFFC9B6FF), onSecondary = Color(0xFF2C1A5E),
            secondaryContainer = Color(0xFF3D2E70), onSecondaryContainer = Color(0xFFECE4FF), tertiary = Color(0xFF7FE3D6),
            onTertiary = Color(0xFF00382F), tertiaryContainer = Color(0xFF0E4A42), onTertiaryContainer = Color(0xFFC8F7EF),
            background = Color(0xFF0D1420), onBackground = Color(0xFFEEF3FA), surface = Color(0xFF0D1420), onSurface = Color(0xFFEEF3FA),
            surfaceVariant = Color(0xFF26324A), onSurfaceVariant = Color(0xFFB4C1D6), surfaceTint = Color(0xFF8EC5FF),
            inverseSurface = Color(0xFFEEF3FA), inverseOnSurface = Color(0xFF1D283C), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF7A889E),
            outlineVariant = Color(0xFF2E3A52), scrim = Color(0xFF000000), surfaceBright = Color(0xFF2E3B54), surfaceDim = Color(0xFF0D1420),
            surfaceContainerLowest = Color(0xFF090F19), surfaceContainerLow = Color(0xFF131C2B), surfaceContainer = Color(0xFF172133),
            surfaceContainerHigh = Color(0xFF1D283C), surfaceContainerHighest = Color(0xFF243046),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF1D5FBF), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFD6E6FB), onPrimaryContainer = Color(0xFF0A2A55),
            inversePrimary = Color(0xFF8EC5FF), secondary = Color(0xFF6A4FC9), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFE8E0FF), onSecondaryContainer = Color(0xFF22125A), tertiary = Color(0xFF0F766E),
            onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFCCF2EC), onTertiaryContainer = Color(0xFF003731),
            background = Color(0xFFEEF3FA), onBackground = Color(0xFF0F1724), surface = Color(0xFFEEF3FA), onSurface = Color(0xFF0F1724),
            surfaceVariant = Color(0xFFD8E0EC), onSurfaceVariant = Color(0xFF3E4A5C), surfaceTint = Color(0xFF1D5FBF),
            inverseSurface = Color(0xFF243046), inverseOnSurface = Color(0xFFE7EDF6), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002), outline = Color(0xFF6C7889),
            outlineVariant = Color(0xFFBFC9D8), scrim = Color(0xFF000000), surfaceBright = Color(0xFFF4F7FC), surfaceDim = Color(0xFFCED7E4),
            surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFE7EDF6), surfaceContainer = Color(0xFFE1E8F2),
            surfaceContainerHigh = Color(0xFFDAE2EE), surfaceContainerHighest = Color(0xFFD3DCE9),
        )
    }

    /** Studio: warm neutrals, a clay accent, sage and slate for the rest. */
    fun studio(dark: Boolean): ColorScheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFFF0A27A), onPrimary = Color(0xFF4A1A04), primaryContainer = Color(0xFF5A2C17), onPrimaryContainer = Color(0xFFFFDCCB),
            inversePrimary = Color(0xFF9C4A22), secondary = Color(0xFFB9C4B0), onSecondary = Color(0xFF273021),
            secondaryContainer = Color(0xFF3A4433), onSecondaryContainer = Color(0xFFDCE6D3), tertiary = Color(0xFF9FB8D9),
            onTertiary = Color(0xFF182B44), tertiaryContainer = Color(0xFF2B3E58), onTertiaryContainer = Color(0xFFD6E4F7),
            background = Color(0xFF141413), onBackground = Color(0xFFEDEBE6), surface = Color(0xFF141413), onSurface = Color(0xFFEDEBE6),
            surfaceVariant = Color(0xFF2A2926), onSurfaceVariant = Color(0xFFBDB8AF), surfaceTint = Color(0xFFF0A27A),
            inverseSurface = Color(0xFFEDEBE6), inverseOnSurface = Color(0xFF292826), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF85817A),
            outlineVariant = Color(0xFF34322E), scrim = Color(0xFF000000), surfaceBright = Color(0xFF3A3936), surfaceDim = Color(0xFF141413),
            surfaceContainerLowest = Color(0xFF0F0F0E), surfaceContainerLow = Color(0xFF1B1A19), surfaceContainer = Color(0xFF1F1E1C),
            surfaceContainerHigh = Color(0xFF292826), surfaceContainerHighest = Color(0xFF33322F),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF9C4A22), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFFBE3D6), onPrimaryContainer = Color(0xFF3A1404),
            inversePrimary = Color(0xFFF0A27A), secondary = Color(0xFF556150), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFDDE6D6), onSecondaryContainer = Color(0xFF1B2617), tertiary = Color(0xFF3B5A80),
            onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFD9E5F4), onTertiaryContainer = Color(0xFF102740),
            background = Color(0xFFFAF9F6), onBackground = Color(0xFF1A1918), surface = Color(0xFFFAF9F6), onSurface = Color(0xFF1A1918),
            surfaceVariant = Color(0xFFE6E2DA), onSurfaceVariant = Color(0xFF4A4741), surfaceTint = Color(0xFF9C4A22),
            inverseSurface = Color(0xFF2F2E2B), inverseOnSurface = Color(0xFFF3F1EC), error = Color(0xFFB3261E), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B), outline = Color(0xFF7B776F),
            outlineVariant = Color(0xFFCFCBC2), scrim = Color(0xFF000000), surfaceBright = Color(0xFFFAF9F6), surfaceDim = Color(0xFFDAD7CF),
            surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF3F1EC), surfaceContainer = Color(0xFFEEEBE5),
            surfaceContainerHigh = Color(0xFFE8E5DE), surfaceContainerHighest = Color(0xFFE2DFD7),
        )
    }
}
