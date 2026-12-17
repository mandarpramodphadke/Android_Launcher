package com.ailauncher.domain.ai

import java.util.Locale

/**
 * AI_ACTIONS (1.24): one clause of a request as a launcher action, without the model:
 * "add Spotify to my favourites", "put it in my Music folder", "change the accent colour to blue",
 * "switch the drawer to 2 columns", "use dark mode", "open Bluetooth settings".
 *
 * App names may be "it" or "that" ([isPronoun]); [CommandPlanner] fills them in. Look values are
 * made canonical where they can be ([LookValues.normalize]); a value that can't be is kept as the
 * user wrote it, so the card says what was wrong with it instead of the request going unanswered.
 */
class LauncherActionParser {

    fun parse(input: String): ToolCommand? {
        val text = clean(input)
        if (text.isEmpty() || text.length > MAX_LENGTH) return null

        PIN_TO.matchEntire(text)?.let { return pin(it.groupValues[1], true) }
        UNPIN_FROM.matchEntire(text)?.let { return pin(it.groupValues[1], false) }
        MAKE_FAVOURITE.matchEntire(text)?.let { return pin(it.groupValues[1], true) }
        UNPIN.matchEntire(text)?.let { return pin(it.groupValues[1], false) }
        PIN.matchEntire(text)?.let { return pin(it.groupValues[1], true) }

        (TO_FOLDER_NAMED.matchEntire(text) ?: TO_FOLDER.matchEntire(text))?.let { m ->
            val app = appName(m.groupValues[1]) ?: return@let
            val folder = m.groupValues[2].trim().removeSuffix(" folder").trim()
            if (folder.isNotEmpty() && folder.lowercase(Locale.ROOT) !in NOT_FOLDERS) return ToolCommand.AddAppToFolder(app, folder.replaceFirstChar { it.titlecase(Locale.ROOT) })
        }

        if (ACCENT_RESET.matches(text)) return look(LookOption.ACCENT, LookValues.THEME_ACCENT)
        (ACCENT_TO.matchEntire(text) ?: ACCENT_USE.matchEntire(text))?.let { return look(LookOption.ACCENT, it.groupValues[1]) }

        MODE_SYSTEM.matchEntire(text)?.let { return look(LookOption.THEME_MODE, "system") }
        MODE_TURN.matchEntire(text)?.let { m ->
            val on = m.groupValues[1].ifEmpty { m.groupValues[4] }.lowercase(Locale.ROOT) != "off"
            val dark = m.groupValues[2].ifEmpty { m.groupValues[3] }.lowercase(Locale.ROOT) != "light"
            return look(LookOption.THEME_MODE, if (dark == on) "dark" else "light")
        }
        MODE.matchEntire(text)?.let { return look(LookOption.THEME_MODE, it.groupValues[1]) }

        (THEME_TO.matchEntire(text) ?: THEME_USE.matchEntire(text))?.let { m ->
            val name = m.groupValues[1].trim()
            // "use dark theme" is light or dark, not a theme.
            if (name in MODE_WORDS) return look(LookOption.THEME_MODE, name)
            return look(LookOption.THEME, name)
        }

        // THEME_PRESETS_2 / TEXTURES (1.25).
        (CONTRAST_USE.matchEntire(text) ?: CONTRAST_SET.matchEntire(text))?.let { return look(LookOption.CONTRAST, it.groupValues[1]) }
        CONTRAST_TURN.matchEntire(text)?.let { m -> return look(LookOption.CONTRAST, m.groupValues[1].ifEmpty { m.groupValues[2] }) }
        CONTRAST_MORE.matchEntire(text)?.let { m ->
            return look(LookOption.CONTRAST, if (m.groupValues[1].lowercase(Locale.ROOT) in setOf("increase", "raise", "boost")) "high" else "standard")
        }
        if (TEXTURE_OFF.matches(text)) return look(LookOption.TEXTURE, "none")
        (TEXTURE_USE.matchEntire(text) ?: TEXTURE_SET.matchEntire(text))?.let { return look(LookOption.TEXTURE, it.groupValues[1]) }

        (DRAWER_COLUMNS.matchEntire(text) ?: DRAWER_COLUMNS_IN.matchEntire(text) ?: DRAWER_COLUMNS_SET.matchEntire(text))?.let {
            return look(LookOption.DRAWER_COLUMNS, it.groupValues[1])
        }
        DRAWER_STYLE.matchEntire(text)?.let { return look(LookOption.DRAWER_STYLE, it.groupValues[1]) }
        (HOME_COLUMNS.matchEntire(text) ?: HOME_COLUMNS_ON.matchEntire(text))?.let { return look(LookOption.HOME_COLUMNS, it.groupValues[1]) }

        (ICON_SIZE.matchEntire(text) ?: ICON_SIZE_SET.matchEntire(text) ?: ICON_SIZE_BARE.matchEntire(text))?.let {
            return look(LookOption.ICON_SIZE, it.groupValues[1])
        }
        NAMES_SHOW.matchEntire(text)?.let { return look(LookOption.APP_NAMES, it.groupValues[1]) }
        NAMES_TURN.matchEntire(text)?.let { m -> return look(LookOption.APP_NAMES, m.groupValues[1].ifEmpty { m.groupValues[2] }) }

        if (WALLPAPER.matches(text)) return ToolCommand.OpenSettingsScreen(SettingsScreen.WALLPAPER)
        SETTINGS.matchEntire(text)?.let { m -> settingsScreen(m.groupValues[1])?.let { return ToolCommand.OpenSettingsScreen(it) } }
        return null
    }

    /** "find Spotify", "where is my banking app": the app (or kind of app) to look for, if this asks for one. */
    fun findQuery(input: String): FindRequest? {
        val m = FIND.matchEntire(clean(input)) ?: return null
        val raw = m.groupValues[1].trim()
        val query = raw.removeSuffix("?").trim().replace(TRAILING_APP, "").trim()
        if (query.isEmpty() || query.split(' ').size > MAX_FIND_WORDS || query.lowercase(Locale.ROOT) in NOT_APPS) return null
        return FindRequest(query, saysApp = TRAILING_APP.containsMatchIn(raw) || raw.lowercase(Locale.ROOT).startsWith("app "))
    }

    /** A find request; [saysApp] when the words say it is an app ("the Spotify app"). */
    data class FindRequest(val query: String, val saysApp: Boolean)

    private fun pin(name: String, pin: Boolean): ToolCommand? = appName(name)?.let { ToolCommand.PinApp(it, pin) }

    private fun look(option: LookOption, raw: String): ToolCommand.ChangeLook {
        val value = runCatching { LookValues.normalize(option, raw) }.getOrDefault(raw.trim())
        return ToolCommand.ChangeLook(option, value)
    }

    private fun appName(raw: String): String? {
        val name = raw.trim().replace(LEADING_ARTICLE, "").replace(TRAILING_APP, "").trim()
        if (isPronoun(name)) return name.lowercase(Locale.ROOT)
        return name.takeUnless { it.isEmpty() || it.lowercase(Locale.ROOT) in NOT_APPS }
    }

    private fun settingsScreen(words: String): SettingsScreen? {
        val key = words.lowercase(Locale.ROOT).replace(LEADING_ARTICLE, "").trim()
        return SETTINGS_WORDS.entries.firstOrNull { (names, _) -> key in names }?.value
    }

    private fun clean(input: String): String = input.trim()
        .removeSuffix(".").removeSuffix("!").removeSuffix("?").trim()
        .replace(POLITE_START, "")
        .replace(POLITE_END, "")
        .trim()

    companion object {
        private const val MAX_LENGTH = 120
        private const val MAX_FIND_WORDS = 4
        private val O = RegexOption.IGNORE_CASE

        private val PRONOUNS = setOf("it", "that", "this", "this app", "that app", "the app", "that one", "this one")

        /** "it", "that app": the app the request before mentioned. */
        fun isPronoun(name: String): Boolean = name.trim().lowercase(Locale.ROOT) in PRONOUNS

        private val POLITE_START = Regex("^(?:(?:please|hey|ok|okay|also|and|then|now|can you|could you|would you|will you|i want to|i'd like to|let's)\\s+)+", O)
        private val POLITE_END = Regex("\\s+(?:please|for me|now|too|as well)$", O)
        private val LEADING_ARTICLE = Regex("^(?:the|my|a|an)\\s+", O)
        private val TRAILING_APP = Regex("\\s+(?:app|application)$", O)

        private const val FAV = "(?:favou?rites?(?:\\s+(?:row|bar|apps))?|favou?rite\\s+apps|(?:home\\s+)?dock)"
        val PIN_TO = Regex("^(?:add|put|pin|move|place|stick)\\s+(.+?)\\s+(?:to|on|in|into|onto)\\s+(?:my\\s+|the\\s+)?$FAV$", O)
        val UNPIN_FROM = Regex("^(?:remove|unpin|take|delete|drop)\\s+(.+?)\\s+(?:from|off|out\\s+of)\\s+(?:my\\s+|the\\s+)?$FAV$", O)
        val MAKE_FAVOURITE = Regex("^make\\s+(.+?)\\s+(?:a|my)\\s+favou?rite$", O)
        // Not "pin it to the home screen" (a home page, not the dock).
        val UNPIN = Regex("^unpin\\s+(?!.*\\s(?:from|off)\\s)(.+)$", O)
        val PIN = Regex("^(?:pin|favou?rite)\\s+(?!.*\\s(?:to|on|onto)\\s)(.+)$", O)

        private const val FOLDER_VERB = "(?:add|put|move|place|drop)"
        val TO_FOLDER = Regex("^$FOLDER_VERB\\s+(.+?)\\s+(?:to|in|into|inside)\\s+(?:my\\s+|the\\s+|a\\s+|an\\s+)?(?:new\\s+)?(.+?)\\s+folder$", O)
        val TO_FOLDER_NAMED = Regex("^$FOLDER_VERB\\s+(.+?)\\s+(?:to|in|into|inside)\\s+(?:my\\s+|the\\s+|a\\s+)?(?:new\\s+)?folder\\s+(?:called\\s+|named\\s+)?(.+)$", O)
        private val NOT_FOLDERS = setOf("a", "the", "my", "new", "this", "that")

        // Longest first: "accent" alone would leave "colour to blue" as the colour.
        private const val ACCENT = "(?:accent\\s+colou?r|theme\\s+colou?r|highlight\\s+colou?r|main\\s+colou?r|accent)"
        val ACCENT_TO = Regex("^(?:change|set|make|switch|turn)\\s+(?:the\\s+|my\\s+)?$ACCENT\\s+(?:to\\s+|as\\s+|into\\s+)?(.+)$", O)
        val ACCENT_USE = Regex("^(?:use|try|pick|choose)\\s+(?:an?\\s+)?(.+?)\\s+(?:as\\s+(?:the\\s+|my\\s+)?)?$ACCENT$", O)
        val ACCENT_RESET = Regex("^reset\\s+(?:the\\s+|my\\s+)?$ACCENT$", O)

        private val MODE_WORDS = setOf("dark", "light", "night", "day")
        val MODE = Regex("^(?:switch\\s+to|change\\s+to|use|turn\\s+on|enable|go|set|activate|switch\\s+on)\\s+(?:the\\s+)?(dark|light|night|day)\\s+(?:mode|theme)$", O)
        val MODE_TURN = Regex("^(?:(?:turn|switch)\\s+(on|off)\\s+(?:the\\s+)?(dark|light|night)\\s+(?:mode|theme)|(dark|light|night)\\s+(?:mode|theme)\\s+(on|off))$", O)
        val MODE_SYSTEM = Regex(
            "^(?:follow|use|match)\\s+(?:the\\s+)?system(?:'s)?\\s+(?:light\\s+or\\s+dark\\s+|dark\\s+|light\\s+)?(?:mode|theme|setting)$",
            O,
        )

        val THEME_TO = Regex("^(?:change|set|switch)\\s+(?:the\\s+|my\\s+)?theme\\s+(?:to\\s+)?(.+)$", O)
        val THEME_USE = Regex("^(?:switch\\s+to|change\\s+to|use|apply|try)\\s+(?:the\\s+|a\\s+)?(.+?)\\s+(?:theme|preset|look)$", O)

        private const val LEVEL = "(high|higher|standard|normal|default)"
        val CONTRAST_USE = Regex("^(?:turn\\s+on|use|enable|switch\\s+to|switch\\s+on|go\\s+to)\\s+(?:the\\s+)?$LEVEL\\s+contrast(?:\\s+mode)?$", O)
        val CONTRAST_SET = Regex("^(?:set|change|make|put)\\s+(?:the\\s+)?contrast\\s+(?:to\\s+)?$LEVEL$", O)
        val CONTRAST_TURN = Regex("^(?:(?:turn|switch)\\s+(on|off)\\s+(?:the\\s+)?high\\s+contrast(?:\\s+mode)?|high\\s+contrast(?:\\s+mode)?\\s+(on|off))$", O)
        val CONTRAST_MORE = Regex("^(increase|raise|boost|reduce|lower|decrease)\\s+(?:the\\s+)?contrast$", O)

        private const val BACKGROUND = "(?:\\s+(?:on|to|for)\\s+(?:the\\s+|my\\s+)?(?:home\\s+screen|background|wallpaper|launcher))?"
        val TEXTURE_USE = Regex("^(?:add|use|apply|try|turn\\s+on|put|switch\\s+to)\\s+(?:a\\s+|an\\s+|the\\s+|some\\s+)?(.+?)\\s+texture$BACKGROUND$", O)
        val TEXTURE_SET = Regex("^(?:set|change|switch)\\s+(?:the\\s+)?texture\\s+to\\s+(?:a\\s+|the\\s+)?(.+)$", O)
        val TEXTURE_OFF = Regex("^(?:(?:remove|turn\\s+off|hide|clear|disable|drop)\\s+(?:the\\s+)?texture$BACKGROUND|no\\s+texture)$", O)

        private const val DRAWER = "(?:the\\s+|my\\s+)?(?:app\\s+)?drawer"
        private const val COUNT = "(\\d|one|two|three|four|five|six|seven)"
        val DRAWER_COLUMNS = Regex("^(?:switch|set|change|make|put|turn)\\s+$DRAWER\\s+(?:to|at|with|into)\\s+$COUNT\\s+columns?$", O)
        val DRAWER_COLUMNS_IN = Regex("^(?:use\\s+|show\\s+)?$COUNT\\s+columns?\\s+(?:in|for)\\s+$DRAWER$", O)
        val DRAWER_COLUMNS_SET = Regex("^(?:set|change)\\s+$DRAWER\\s+columns?\\s+to\\s+$COUNT$", O)
        val DRAWER_STYLE = Regex("^(?:switch|set|change|make|turn)\\s+$DRAWER(?:\\s+style|\\s+layout)?\\s+(?:to|into)\\s+(?:a\\s+|the\\s+)?(.+?)$", O)

        private const val HOME = "(?:the\\s+|my\\s+)?home(?:\\s+screen)?(?:\\s+grid)?"
        val HOME_COLUMNS = Regex("^(?:switch|set|change|make|put)\\s+$HOME\\s+(?:to|at|with)\\s+$COUNT\\s+columns?$", O)
        val HOME_COLUMNS_ON = Regex("^(?:use\\s+)?$COUNT\\s+columns?\\s+on\\s+$HOME$", O)

        private const val ICONS = "(?:the\\s+|my\\s+)?(?:app\\s+|home\\s+)?icons?"
        private const val SIZE = "(bigger|larger|smaller|big|small|default|normal|\\d{2,3}\\s*%?(?:\\s+percent)?)"
        val ICON_SIZE = Regex("^(?:make|set|change|turn)\\s+$ICONS\\s+(?:size\\s+)?(?:to\\s+)?(?:a\\s+(?:bit|little)\\s+)?$SIZE$", O)
        val ICON_SIZE_SET = Regex("^(?:set|change)\\s+(?:the\\s+)?icon\\s+size\\s+(?:to\\s+)?$SIZE$", O)
        val ICON_SIZE_BARE = Regex("^(bigger|larger|smaller)\\s+(?:app\\s+)?icons$", O)

        private const val NAMES = "(?:app\\s+)?(?:names|labels)"
        val NAMES_SHOW = Regex("^(show|hide)\\s+(?:the\\s+)?$NAMES(?:\\s+(?:on|from)\\s+(?:the\\s+)?home(?:\\s+screen)?)?$", O)
        val NAMES_TURN = Regex("^turn\\s+(?:(on|off)\\s+(?:the\\s+)?$NAMES|(?:the\\s+)?$NAMES\\s+(on|off))$", O)

        val WALLPAPER = Regex("^(?:change|set|pick|choose|open)\\s+(?:the\\s+|my\\s+|a\\s+)?(?:new\\s+)?wallpaper(?:\\s+picker)?$", O)
        val SETTINGS = Regex("^(?:open|go\\s+to|show(?:\\s+me)?|take\\s+me\\s+to|launch)\\s+(?:the\\s+|my\\s+)?(?:phone'?s?\\s+|android\\s+|system\\s+)?(.+?)\\s+settings?$", O)

        val FIND = Regex("^(?:find|search\\s+for|look\\s+for|locate|where\\s+is|where'?s)\\s+(?:the\\s+|my\\s+|an?\\s+)?(.+)$", O)
        private val NOT_APPS = setOf("it", "that", "this", "them", "something", "anything", "files", "my files", "photos", "apps", "app", "everything")

        private val SETTINGS_WORDS: Map<Set<String>, SettingsScreen> = linkedMapOf(
            setOf("wifi", "wi-fi", "wi fi", "wireless", "internet", "network", "network and internet") to SettingsScreen.WIFI,
            setOf("bluetooth", "bt") to SettingsScreen.BLUETOOTH,
            setOf("display", "screen", "brightness") to SettingsScreen.DISPLAY,
            setOf("battery", "power", "battery saver") to SettingsScreen.BATTERY,
            setOf("sound", "sounds", "volume", "audio", "ringtone") to SettingsScreen.SOUND,
            setOf("wallpaper", "wallpapers") to SettingsScreen.WALLPAPER,
            setOf("app", "apps", "application", "applications") to SettingsScreen.APPS,
            setOf("storage") to SettingsScreen.STORAGE,
            setOf("location", "gps") to SettingsScreen.LOCATION,
            setOf("accessibility") to SettingsScreen.ACCESSIBILITY,
            setOf("date and time", "date & time", "date", "time", "time zone") to SettingsScreen.DATE_TIME,
            setOf("language", "languages", "language and input", "keyboard") to SettingsScreen.LANGUAGE,
            setOf("security", "lock screen", "screen lock") to SettingsScreen.SECURITY,
            setOf("privacy") to SettingsScreen.PRIVACY,
            setOf("airplane", "airplane mode", "aeroplane mode", "flight mode") to SettingsScreen.AIRPLANE,
            setOf("nfc") to SettingsScreen.NFC,
            setOf("default apps", "default app", "home app", "default launcher", "default home app") to SettingsScreen.DEFAULT_APPS,
            setOf("about phone", "about", "phone info") to SettingsScreen.ABOUT,
            setOf("developer", "developer options", "developer mode") to SettingsScreen.DEVELOPER,
        )
    }
}
