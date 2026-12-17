package com.ailauncher.domain.ai

import com.ailauncher.domain.model.AccentPalette
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.ContrastLevel
import com.ailauncher.domain.model.DrawerLayout
import com.ailauncher.domain.model.DrawerLook
import com.ailauncher.domain.model.DrawerStyle
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.model.ThemeDraft
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.domain.model.ThemePreset
import com.ailauncher.domain.model.ThemeStudio
import java.util.Locale

/** Which look settings this version has (its feature flags, read in the data layer). */
data class LookFeatures(
    val themeStudio: Boolean = true,
    val techUi: Boolean = true,
    val drawerStyles: Boolean = true,
    val iconCustomization: Boolean = true,
    /** THEME_PRESETS_2 (1.25): the seven presets and high contrast. */
    val presets2: Boolean = true,
    /** TEXTURES (1.25). */
    val textures: Boolean = true,
)

/**
 * AI_ACTIONS (1.24): turns words into the canonical values of [ToolCommand.ChangeLook] ("blue" →
 * "#2F6BFF", "two" → "2", "glass" → "LIQUID_GLASS") and back into words for cards and undo.
 */
object LookValues {
    /** Accent: the theme's own colour. */
    const val THEME_ACCENT = "theme"
    const val PRESET_PREFIX = "preset:"
    const val BIGGER = "+10"
    const val SMALLER = "-10"
    const val ICON_STEP = 10

    /** The canonical value, or IllegalArgumentException with what to say instead. */
    fun normalize(option: LookOption, raw: String): String {
        val text = raw.trim().lowercase(Locale.ROOT).removeSuffix(".").trim()
        return when (option) {
            LookOption.ACCENT -> accent(text)
            LookOption.THEME -> theme(text)
            LookOption.THEME_MODE -> mode(text).name.lowercase(Locale.ROOT)
            LookOption.DRAWER_COLUMNS -> number(text).also {
                require(it in DrawerLook.MIN_COLUMNS..DrawerLook.MAX_COLUMNS) { "The drawer can have ${DrawerLook.MIN_COLUMNS} to ${DrawerLook.MAX_COLUMNS} columns." }
            }.toString()
            LookOption.DRAWER_STYLE -> drawerStyle(text).name
            LookOption.HOME_COLUMNS -> number(text).also { require(it in HOME_COLUMNS) { "The home screen can have 4 or 5 columns." } }.toString()
            LookOption.ICON_SIZE -> iconSize(text)
            LookOption.APP_NAMES -> when (text) {
                "on", "show", "shown", "true", "yes" -> "on"
                "off", "hide", "hidden", "false", "no" -> "off"
                else -> throw IllegalArgumentException("Say whether to show or hide app names.")
            }
            LookOption.CONTRAST -> contrast(text).name
            LookOption.TEXTURE -> texture(text).name
        }
    }

    /** Short words for a card: "Accent colour: Electric Blue", "Drawer: 2 columns". */
    fun describe(option: LookOption, value: String): String {
        val canonical = runCatching { normalize(option, value) }.getOrNull() ?: return "Change the ${option.label} to $value"
        return when (option) {
            LookOption.ACCENT -> "Accent colour: ${accentName(canonical)}"
            LookOption.THEME -> "Theme: ${themeName(canonical)}"
            LookOption.THEME_MODE -> when (canonical) {
                "dark" -> "Dark mode"
                "light" -> "Light mode"
                else -> "Light or dark: follow the system"
            }
            LookOption.DRAWER_COLUMNS -> "App drawer: $canonical columns"
            LookOption.DRAWER_STYLE -> "App drawer style: ${DrawerStyle.valueOf(canonical).label}"
            LookOption.HOME_COLUMNS -> "Home screen: $canonical columns"
            LookOption.ICON_SIZE -> when (canonical) {
                BIGGER -> "Bigger icons"
                SMALLER -> "Smaller icons"
                else -> "Icon size: $canonical%"
            }
            LookOption.APP_NAMES -> if (canonical == "on") "Show app names on the home screen" else "Hide app names on the home screen"
            LookOption.CONTRAST -> if (canonical == ContrastLevel.HIGH.name) "High contrast" else "Standard contrast"
            LookOption.TEXTURE -> Texture.valueOf(canonical).let { if (it == Texture.NONE) "No texture" else "Texture: ${it.label}" }
        }
    }

    fun accentName(canonical: String): String =
        if (canonical == THEME_ACCENT) "the theme's own" else AccentPalette.nameOf(ThemeStudio.parseHex(canonical))

    fun themeName(canonical: String): String =
        if (canonical.startsWith(PRESET_PREFIX)) {
            ThemePreset.byId(canonical.removePrefix(PRESET_PREFIX))?.name ?: canonical
        } else {
            runCatching { AppTheme.valueOf(canonical) }.getOrNull()?.let(::themeName) ?: canonical
        }

    /** The theme's name as Settings ▸ Theme shows it. */
    fun themeName(theme: AppTheme): String = THEME_NAMES.first { it.second == theme }.first.split(' ').joinToString(" ") { word ->
        if (word in setOf("ai", "amoled")) word.uppercase(Locale.ROOT) else word.replaceFirstChar { it.titlecase(Locale.ROOT) }
    }

    private fun accent(text: String): String {
        if (text in RESET_WORDS) return THEME_ACCENT
        val named = AccentPalette.find(text)
            ?: throw IllegalArgumentException("I don't know the colour \"$text\". Try ${AccentPalette.SWATCHES.joinToString { it.name }}, or a code like #2F6BFF.")
        return ThemeStudio.hex(named.rgb)
    }

    private fun theme(text: String): String {
        val name = text.removePrefix("the ").removeSuffix(" theme").removeSuffix(" preset").removeSuffix(" look").trim()
        // "the Studio preset" is the preset; "the Studio theme" or plain "Studio" is the theme.
        if (text.endsWith(" preset") || text.endsWith(" look")) presetNamed(name)?.let { return PRESET_PREFIX + it.id }
        THEME_NAMES.firstOrNull { it.first == name }?.let { return it.second.name }
        // A theme's own name ("LIQUID_GLASS", as values are kept) before a preset of the same id.
        runCatching { AppTheme.valueOf(name.uppercase(Locale.ROOT).replace(' ', '_')) }.getOrNull()?.let { return it.name }
        presetNamed(name)?.let { return PRESET_PREFIX + it.id }
        if (name.startsWith(PRESET_PREFIX) && ThemePreset.byId(name.removePrefix(PRESET_PREFIX)) != null) return name
        throw IllegalArgumentException("I don't know a theme called \"$text\". Try Aurora, Midnight Neon, Liquid Glass, Studio, Cyber Minimal, Paper or Classic.")
    }

    private fun presetNamed(name: String): ThemePreset? =
        (ThemePreset.SECOND + ThemePreset.ALL).firstOrNull { it.name.lowercase(Locale.ROOT) == name || it.id == name.replace(' ', '_') }

    private fun contrast(text: String): ContrastLevel = when (text.removeSuffix(" contrast").trim()) {
        "high", "higher", "more", "on", "max", "maximum", "strong", "stronger", "aaa" -> ContrastLevel.HIGH
        "standard", "normal", "default", "off", "low", "lower", "less", "regular" -> ContrastLevel.STANDARD
        else -> throw IllegalArgumentException("Say high or standard contrast.")
    }

    private fun texture(text: String): Texture {
        val name = text.removePrefix("a ").removePrefix("an ").removePrefix("the ").removeSuffix(" texture").trim()
        if (name in NO_TEXTURE) return Texture.NONE
        TEXTURE_WORDS.entries.firstOrNull { (words, _) -> name in words }?.let { return it.value }
        return Texture.entries.firstOrNull { it.label.lowercase(Locale.ROOT) == name || it.name.lowercase(Locale.ROOT) == name.replace(' ', '_') }
            ?: throw IllegalArgumentException("Textures: ${Texture.entries.drop(1).joinToString { it.label }}, or none.")
    }

    private val NO_TEXTURE = setOf("none", "off", "no", "nothing", "plain", "remove", "no texture")
    private val TEXTURE_WORDS: Map<Set<String>, Texture> = mapOf(
        setOf("grain", "film grain", "fine grain", "grainy") to Texture.GRAIN,
        setOf("noise", "soft noise", "subtle noise", "noisy") to Texture.NOISE,
        setOf("frosted", "frost", "frosted glass", "frosty") to Texture.FROSTED,
        setOf("mesh", "soft mesh", "mesh gradient", "soft mesh gradient") to Texture.MESH,
        setOf("grid", "geometric grid", "lines") to Texture.GRID,
        setOf("dots", "dot", "dotted", "minimal dots", "polka dots") to Texture.DOTS,
        setOf("paper", "paper grain") to Texture.PAPER,
        setOf("metal", "brushed", "brushed metal", "steel", "aluminium", "aluminum") to Texture.BRUSHED_METAL,
        setOf("fabric", "cloth", "soft fabric", "linen", "canvas") to Texture.FABRIC,
        setOf("carbon", "carbon fibre", "carbon fiber", "dark carbon") to Texture.CARBON,
        setOf("waves", "wave", "wavy", "abstract waves") to Texture.WAVES,
    )

    private fun mode(text: String): ThemeMode = when (text.removeSuffix(" mode").removeSuffix(" theme").trim()) {
        "dark", "night", "black", "dark theme" -> ThemeMode.DARK
        "light", "day", "white", "bright" -> ThemeMode.LIGHT
        "system", "auto", "automatic", "default", "follow system", "follow the system" -> ThemeMode.SYSTEM
        else -> throw IllegalArgumentException("Say dark, light or system.")
    }

    private fun drawerStyle(text: String): DrawerStyle = when (text.removePrefix("a ").removePrefix("the ").removeSuffix(" style").removeSuffix(" view").removeSuffix(" layout").trim()) {
        "grid", "classic", "classic grid", "icons", "normal" -> DrawerStyle.CLASSIC_GRID
        "compact", "compact grid", "dense", "small grid" -> DrawerStyle.COMPACT_GRID
        "list", "a list", "list of apps", "rows" -> DrawerStyle.LIST
        "cards", "category cards", "categories", "category" -> DrawerStyle.CATEGORY_CARDS
        "smart", "smart grid", "suggested" -> DrawerStyle.SMART
        "minimal", "minimal text", "text", "text only", "names", "names only" -> DrawerStyle.MINIMAL_TEXT
        else -> runCatching { DrawerStyle.valueOf(text.uppercase(Locale.ROOT).replace(' ', '_')) }.getOrNull()
            ?: throw IllegalArgumentException("Drawer styles: Classic grid, Compact grid, List, Category cards, Smart or Minimal text.")
    }

    private fun iconSize(text: String): String = when (text) {
        "bigger", "larger", "big", "large", "+10", "up" -> BIGGER
        "smaller", "small", "tiny", "-10", "down" -> SMALLER
        "default", "normal", "standard", "reset", "regular" -> "100"
        else -> {
            val percent = text.removeSuffix("%").removeSuffix(" percent").trim().toIntOrNull()
                ?: throw IllegalArgumentException("Say bigger, smaller or a size from ${LauncherSettings.MIN_ICON_SIZE}% to ${LauncherSettings.MAX_ICON_SIZE}%.")
            require(percent in LauncherSettings.MIN_ICON_SIZE..LauncherSettings.MAX_ICON_SIZE) {
                "Icons can be ${LauncherSettings.MIN_ICON_SIZE}% to ${LauncherSettings.MAX_ICON_SIZE}% of their normal size."
            }
            percent.toString()
        }
    }

    private fun number(text: String): Int = text.removeSuffix(" columns").removeSuffix(" column").trim().let { word ->
        word.toIntOrNull() ?: NUMBER_WORDS[word] ?: throw IllegalArgumentException("How many columns?")
    }

    private val RESET_WORDS = setOf("default", "theme", "the theme's own", "theme's own", "original", "reset", "none", "auto", "automatic", "normal")
    private val HOME_COLUMNS = 4..5
    val NUMBER_WORDS = mapOf("one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7)

    /** Names people use for each theme; the first is the name Settings shows. */
    private val THEME_NAMES: List<Pair<String, AppTheme>> = listOf(
        "material you" to AppTheme.MATERIAL_YOU, "dynamic" to AppTheme.MATERIAL_YOU,
        "classic" to AppTheme.CLASSIC, "default" to AppTheme.CLASSIC,
        "amoled" to AppTheme.AMOLED, "black" to AppTheme.AMOLED,
        "colourful" to AppTheme.COLORFUL, "colorful" to AppTheme.COLORFUL,
        "neon" to AppTheme.NEON,
        "mono" to AppTheme.MONOCHROME, "monochrome" to AppTheme.MONOCHROME, "black and white" to AppTheme.MONOCHROME,
        "cyber minimal" to AppTheme.CYBER_TECH, "cyber tech" to AppTheme.CYBER_TECH, "cyber" to AppTheme.CYBER_TECH,
        "system monitor" to AppTheme.SYSTEM_MONITOR, "monitor" to AppTheme.SYSTEM_MONITOR,
        "ai core" to AppTheme.AI_CORE,
        "system terminal" to AppTheme.TERMINAL, "terminal" to AppTheme.TERMINAL, "hacker" to AppTheme.TERMINAL,
        "graphite" to AppTheme.GRAPHITE,
        "amoled pro" to AppTheme.AMOLED_PRO,
        // "frosted glass" is the Frosted Glass preset (1.25), on the Liquid Glass theme.
        "liquid glass" to AppTheme.LIQUID_GLASS, "glass" to AppTheme.LIQUID_GLASS,
        "studio" to AppTheme.STUDIO,
    )

}

/** What a [ToolCommand.ChangeLook] would do to the current settings. */
sealed interface LookOutcome {
    /**
     * [apply] makes the change (on the settings as they are when it is written), [holds] checks it
     * afterwards, [done] says what changed and [undo] is a request that changes it back, when one can.
     */
    data class Change(
        val apply: (LauncherSettings) -> LauncherSettings,
        val holds: (LauncherSettings) -> Boolean,
        val done: String,
        val undo: String?,
    ) : LookOutcome

    data class Unchanged(val message: String) : LookOutcome
    data class Rejected(val reason: String) : LookOutcome
}

/** AI_ACTIONS (1.24): the look changes the assistant makes, worked out without Android. */
object LookChanges {

    fun plan(settings: LauncherSettings, change: ToolCommand.ChangeLook, features: LookFeatures): LookOutcome {
        val value = try {
            LookValues.normalize(change.option, change.value)
        } catch (e: IllegalArgumentException) {
            return LookOutcome.Rejected(e.message ?: "That isn't a value I can use.")
        }
        return when (change.option) {
            LookOption.ACCENT -> accent(settings, value, features)
            LookOption.THEME -> theme(settings, value, features)
            LookOption.THEME_MODE -> mode(settings, ThemeMode.valueOf(value.uppercase(Locale.ROOT)))
            LookOption.DRAWER_COLUMNS -> drawerColumns(settings, value.toInt(), features)
            LookOption.DRAWER_STYLE -> drawerStyle(settings, DrawerStyle.valueOf(value), features)
            LookOption.HOME_COLUMNS -> homeColumns(settings, value.toInt())
            LookOption.ICON_SIZE -> iconSize(settings, value, features)
            LookOption.APP_NAMES -> appNames(settings, value == "on", features)
            LookOption.CONTRAST -> contrast(settings, ContrastLevel.valueOf(value), features)
            LookOption.TEXTURE -> texture(settings, Texture.valueOf(value), features)
        }
    }

    private fun accent(settings: LauncherSettings, value: String, features: LookFeatures): LookOutcome {
        if (!features.themeStudio) return LookOutcome.Rejected("This version can't change the accent colour.")
        val rgb = if (value == LookValues.THEME_ACCENT) null else ThemeStudio.parseHex(value)
        val before = settings.studio.accent
        val name = AccentPalette.nameOf(rgb)
        if (before == rgb) return LookOutcome.Unchanged("The accent colour is already $name.")
        return LookOutcome.Change(
            apply = { it.copy(studio = it.studio.copy(accent = rgb).cleaned()) },
            holds = { it.studio.accent == rgb },
            done = if (rgb == null) "The accent colour is the theme's own again." else "The accent colour is now $name.",
            undo = if (before == null) "reset the accent colour" else "set the accent colour to ${ThemeStudio.hex(before)}",
        )
    }

    private fun theme(settings: LauncherSettings, value: String, features: LookFeatures): LookOutcome {
        val preset = if (value.startsWith(LookValues.PRESET_PREFIX)) ThemePreset.byId(value.removePrefix(LookValues.PRESET_PREFIX)) else null
        val theme = preset?.theme ?: AppTheme.valueOf(value)
        val name = LookValues.themeName(value)
        val unavailable = theme.technical && !features.techUi || theme.studio && !features.themeStudio ||
            preset != null && (!features.themeStudio || preset in ThemePreset.SECOND && !features.presets2)
        if (unavailable) {
            return LookOutcome.Rejected("This version doesn't have the $name theme.")
        }
        val before = settings.appTheme
        if (preset == null) {
            if (before == theme) return LookOutcome.Unchanged("You're already using the $name theme.")
            return LookOutcome.Change(
                apply = { it.copy(appTheme = theme) },
                holds = { it.appTheme == theme },
                done = "Switched to the $name theme." + if (!theme.supportsLight) " It is always dark." else "",
                undo = "switch to the ${LookValues.themeName(before)} theme",
            )
        }
        val target = ThemeDraft.from(settings).with(preset).applyTo(settings)
        if (target.appTheme == before && target.studio == settings.studio && target.themeMode == settings.themeMode) {
            return LookOutcome.Unchanged("You're already using the $name look.")
        }
        // A preset sets its own accent, cards or background too, which one request can't put back.
        return LookOutcome.Change(
            apply = { ThemeDraft.from(it).with(preset).applyTo(it) },
            holds = { it.appTheme == target.appTheme && it.studio.accent == target.studio.accent && it.themeMode == target.themeMode },
            done = "Switched to the $name look: ${preset.description.replaceFirstChar { it.lowercase(Locale.ROOT) }}. Settings ▸ Theme can change it back.",
            undo = null,
        )
    }

    private fun mode(settings: LauncherSettings, mode: ThemeMode): LookOutcome {
        val word = mode.name.lowercase(Locale.ROOT)
        if (mode == ThemeMode.LIGHT && !settings.appTheme.supportsLight) {
            return LookOutcome.Rejected("The ${LookValues.themeName(settings.appTheme)} theme is always dark. Pick another theme for light mode.")
        }
        val before = settings.themeMode
        if (before == mode) return LookOutcome.Unchanged(if (mode == ThemeMode.SYSTEM) "Light or dark already follows the system." else "$word mode is already on.".replaceFirstChar { it.uppercase() })
        return LookOutcome.Change(
            apply = { it.copy(themeMode = mode) },
            holds = { it.themeMode == mode },
            done = if (mode == ThemeMode.SYSTEM) "Light or dark now follows the system." else "Switched to $word mode.",
            undo = when (before) {
                ThemeMode.SYSTEM -> "follow the system light or dark mode"
                else -> "use ${before.name.lowercase(Locale.ROOT)} mode"
            },
        )
    }

    private fun drawerColumns(settings: LauncherSettings, columns: Int, features: LookFeatures): LookOutcome {
        if (!features.drawerStyles) {
            if (columns !in 4..5) return LookOutcome.Rejected("The drawer can have 4 or 5 columns in this version.")
            val before = settings.gridColumns
            if (before == columns && settings.drawerLayout == DrawerLayout.GRID) {
                return LookOutcome.Unchanged("The drawer already has $columns columns.")
            }
            return LookOutcome.Change(
                apply = { it.copy(gridColumns = columns, drawerLayout = DrawerLayout.GRID) },
                holds = { it.gridColumns == columns },
                done = "The app drawer now has $columns columns.",
                undo = "set the drawer to $before columns",
            )
        }
        val look = settings.drawerLook
        if (look.style.hasColumns && look.gridColumns == columns) return LookOutcome.Unchanged("The drawer already has $columns columns.")
        val style = if (look.style.hasColumns) look.style else DrawerStyle.CLASSIC_GRID
        val undo = if (look.style.hasColumns) "set the drawer to ${look.gridColumns} columns" else "switch the drawer style to ${look.style.label.lowercase(Locale.ROOT)}"
        return LookOutcome.Change(
            apply = { it.withDrawerLook(it.drawerLook.copy(style = style, columns = columns)) },
            holds = { it.drawerLook.style == style && it.drawerLook.gridColumns == columns },
            done = if (style == look.style) "The app drawer now has $columns columns." else "The app drawer is now a ${style.label.lowercase(Locale.ROOT)} with $columns columns.",
            undo = undo,
        )
    }

    private fun drawerStyle(settings: LauncherSettings, style: DrawerStyle, features: LookFeatures): LookOutcome {
        if (!features.drawerStyles) {
            val layout = if (style.grid) DrawerLayout.GRID else DrawerLayout.LIST
            if (style != DrawerStyle.CLASSIC_GRID && style != DrawerStyle.LIST) return LookOutcome.Rejected("This version's drawer is a grid or a list.")
            val before = settings.drawerLayout
            if (before == layout) return LookOutcome.Unchanged("The drawer is already a ${style.label.lowercase(Locale.ROOT)}.")
            return LookOutcome.Change(
                apply = { it.copy(drawerLayout = layout) },
                holds = { it.drawerLayout == layout },
                done = "The app drawer is now a ${style.label.lowercase(Locale.ROOT)}.",
                undo = "switch the drawer style to ${if (before == DrawerLayout.GRID) "grid" else "list"}",
            )
        }
        val before = settings.drawerLook.style
        if (before == style) return LookOutcome.Unchanged("The drawer already uses the ${style.label.lowercase(Locale.ROOT)} style.")
        return LookOutcome.Change(
            apply = { it.withDrawerLook(it.drawerLook.copy(style = style)) },
            holds = { it.drawerLook.style == style },
            done = "The app drawer now uses the ${style.label.lowercase(Locale.ROOT)} style.",
            undo = "switch the drawer style to ${before.label.lowercase(Locale.ROOT)}",
        )
    }

    private fun homeColumns(settings: LauncherSettings, columns: Int): LookOutcome {
        val before = settings.homeGridColumns
        if (before == columns) return LookOutcome.Unchanged("The home screen already has $columns columns.")
        return LookOutcome.Change(
            apply = { it.copy(homeGridColumns = columns) },
            holds = { it.homeGridColumns == columns },
            done = "The home screen now has $columns columns.",
            undo = "set the home screen to $before columns",
        )
    }

    private fun iconSize(settings: LauncherSettings, value: String, features: LookFeatures): LookOutcome {
        if (!features.iconCustomization) return LookOutcome.Rejected("This version can't change the icon size.")
        val before = settings.iconSizePercent
        val target = when (value) {
            LookValues.BIGGER -> before + LookValues.ICON_STEP
            LookValues.SMALLER -> before - LookValues.ICON_STEP
            else -> value.toInt()
        }.coerceIn(LauncherSettings.MIN_ICON_SIZE, LauncherSettings.MAX_ICON_SIZE)
        if (target == before) {
            return LookOutcome.Unchanged(
                when (value) {
                    LookValues.BIGGER -> "Icons are already as big as they go ($before%)."
                    LookValues.SMALLER -> "Icons are already as small as they go ($before%)."
                    else -> "Icons are already $before%."
                },
            )
        }
        return LookOutcome.Change(
            apply = { it.copy(iconSizePercent = target) },
            holds = { it.iconSizePercent == target },
            done = "Icons are now $target% of their normal size.",
            undo = "set the icon size to $before%",
        )
    }

    private fun appNames(settings: LauncherSettings, show: Boolean, features: LookFeatures): LookOutcome {
        if (!features.iconCustomization) return LookOutcome.Rejected("This version can't hide app names.")
        if (settings.showHomeLabels == show) return LookOutcome.Unchanged(if (show) "App names already show on the home screen." else "App names are already hidden on the home screen.")
        return LookOutcome.Change(
            apply = { it.copy(showHomeLabels = show) },
            holds = { it.showHomeLabels == show },
            done = if (show) "App names show on the home screen again." else "The home screen shows icons only now; the drawer keeps its names.",
            undo = if (show) "hide app names" else "show app names",
        )
    }

    private fun contrast(settings: LauncherSettings, level: ContrastLevel, features: LookFeatures): LookOutcome {
        if (!features.themeStudio || !features.presets2) return LookOutcome.Rejected("This version doesn't have a contrast setting.")
        val before = settings.studio.contrast
        if (before == level) return LookOutcome.Unchanged(if (level == ContrastLevel.HIGH) "High contrast is already on." else "Contrast is already standard.")
        return LookOutcome.Change(
            apply = { it.copy(studio = it.studio.copy(contrast = level)) },
            holds = { it.studio.contrast == level },
            done = if (level == ContrastLevel.HIGH) {
                "High contrast is on: text reaches 7 to 1, outlines are stronger and gradients and textures quieter."
            } else {
                "Contrast is standard again."
            },
            undo = if (before == ContrastLevel.HIGH) "use high contrast" else "use standard contrast",
        )
    }

    private fun texture(settings: LauncherSettings, texture: Texture, features: LookFeatures): LookOutcome {
        if (!features.themeStudio || !features.textures) return LookOutcome.Rejected("This version doesn't have textures.")
        val before = settings.studio.texture.texture
        if (before == texture) return LookOutcome.Unchanged(if (texture == Texture.NONE) "There's no texture on." else "The ${texture.label.lowercase(Locale.ROOT)} texture is already on.")
        return LookOutcome.Change(
            apply = { it.copy(studio = it.studio.copy(texture = it.studio.texture.copy(texture = texture)).cleaned()) },
            holds = { it.studio.texture.texture == texture },
            done = if (texture == Texture.NONE) {
                "The texture is off."
            } else {
                "Added the ${texture.label.lowercase(Locale.ROOT)} texture. Settings ▸ Theme sets how strong it is."
            },
            undo = if (before == Texture.NONE) "remove the texture" else "use the ${before.label.lowercase(Locale.ROOT)} texture",
        )
    }
}
