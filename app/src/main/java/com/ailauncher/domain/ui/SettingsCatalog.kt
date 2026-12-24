package com.ailauncher.domain.ui

/**
 * SETTINGS_SECTIONS (1.22): the settings page in 14 sections, and what search looks for.
 *
 * Every setting the page shows is one [SettingEntry] here, in the order its section page lists it.
 * The page draws an entry only when this build and this phone have it (the caller passes the ids
 * it can draw), so a section without any of them is left out. Pure Kotlin, tested on the JVM.
 */
enum class SettingsSection(val title: String, val summary: String) {
    HOME("Home screen", "Layout, clock, text, dock and grid, command bar"),
    DRAWER("App drawer", "Style, opening tab, suggestions, Private Space, categories"),
    WIDGETS("Widgets", "Adding, resizing and styling widgets"),
    APPEARANCE("Appearance", "Theme, light or dark, icons, clock style, blur"),
    GESTURES("Gestures", "Swipes and double-tap, locking the screen"),
    ASSISTANT("AI assistant", "Answers, memory, voice, calendars, notification digest"),
    ON_DEVICE_AI("On-device AI", "Model, processor, context window, memory use"),
    DAILY_ROUTINE("Daily routine", "Weekday and weekend steps, reminders"),
    AUTOMATION("Smart automation", "Smart Routines"),
    DASHBOARD("Device dashboard", "System info, refresh rate, battery history, overheating"),
    DEVELOPER("Developer mode", "Android Lab and the technical log"),
    PRIVACY("Privacy & data", "Permissions, what is kept, deleting it"),
    PROFILE("User profile", "Export, import, recovery snapshots"),
    ABOUT("About", "Version, Feature Hub, privacy policy, licences"),
}

/**
 * One setting (or a small group drawn together, such as the gesture list).
 *
 * @param group a heading over this entry and the ones after it on its section page.
 * @param keywords other words people use for it; search also matches the title and the section.
 */
data class SettingEntry(
    val id: String,
    val section: SettingsSection,
    val title: String,
    val keywords: List<String> = emptyList(),
    val group: String? = null,
)

object SettingsCatalog {
    val entries: List<SettingEntry> = listOf(
        // ------------------------------------------------------------------- Home screen
        SettingEntry("default_launcher", SettingsSection.HOME, "Home app", listOf("default launcher", "home button", "set default")),
        SettingEntry(
            "home_layout", SettingsSection.HOME, "Home layout",
            listOf("standard", "dashboard", "focus", "productivity", "technical", "parts", "agenda", "quick controls", "reduce motion", "animations", "empty page", "tip", "hint"),
        ),
        SettingEntry("home_text", SettingsSection.HOME, "Home screen text", listOf("text colour", "text color", "light text", "dark text", "wallpaper", "contrast"), group = "Text and clock"),
        SettingEntry("text_shade", SettingsSection.HOME, "Text shade", listOf("gradient", "shadow", "busy wallpaper", "readable")),
        SettingEntry("clock_format", SettingsSection.HOME, "Clock: 12 or 24 hours", listOf("24-hour", "12-hour", "time format", "am pm")),
        SettingEntry("home_columns", SettingsSection.HOME, "Home screen columns", listOf("grid", "columns", "icons per row"), group = "Grid and dock"),
        SettingEntry(
            "dock_grid", SettingsSection.HOME, "Dock, rows and app names",
            listOf("dock style", "pill", "glass", "rows", "app name size", "label size", "label font", "command bar in the dock"),
        ),
        SettingEntry("command_bar", SettingsSection.HOME, "AI command bar", listOf("search bar", "ask", "home search"), group = "Search and extras"),
        SettingEntry(
            "home_extras", SettingsSection.HOME, "Music controls and instant search",
            listOf("media", "now playing", "music", "play pause", "instant search", "calculator", "sums", "conversions", "units"),
        ),

        // ------------------------------------------------------------------- App drawer
        SettingEntry(
            "drawer_style", SettingsSection.DRAWER, "Drawer style",
            listOf("grid", "compact", "list", "category cards", "smart", "minimal text", "columns", "names", "sort", "order", "tabs", "letter index", "fast scroller"),
        ),
        SettingEntry("drawer_columns", SettingsSection.DRAWER, "App drawer columns", listOf("grid", "columns")),
        SettingEntry("drawer_tab", SettingsSection.DRAWER, "Drawer opens on", listOf("tab", "a-z", "alphabetical", "smart", "folders", "open on")),
        SettingEntry("suggested_apps", SettingsSection.DRAWER, "Suggested apps", listOf("predictions", "habits", "suggestions")),
        SettingEntry(
            "private_space",
            SettingsSection.DRAWER,
            "Private Space",
            listOf(
                "hidden apps", "hide apps", "lock", "fingerprint", "clone", "clone apps", "dual apps", "second account",
                "vault", "private files", "hide photos", "hide videos", "documents", "secure folder",
            ),
        ),
        SettingEntry("resort", SettingsSection.DRAWER, "Re-sort all apps with AI", listOf("categories", "categorise", "categorize", "sort"), group = "Categories"),
        SettingEntry("reset_categories", SettingsSection.DRAWER, "Reset automatic categories", listOf("categories")),

        // ------------------------------------------------------------------- Widgets
        SettingEntry(
            "widgets_help", SettingsSection.WIDGETS, "Adding and editing widgets",
            listOf("add widget", "resize", "widget style", "widget editor", "background", "glass", "transparent", "density", "to-do widget", "clock widget", "battery widget"),
        ),

        // ------------------------------------------------------------------- Appearance
        // PERSONALIZATION_STUDIO (1.29): open the hub.
        SettingEntry(
            "personalization_studio", SettingsSection.APPEARANCE, "Personalization Studio",
            listOf("personalization", "personalisation", "customise", "customize", "undo", "undo change", "reset", "reset look", "looks", "saved looks", "profiles", "backup"),
        ),
        SettingEntry(
            "theme", SettingsSection.APPEARANCE, "Theme",
            listOf("colours", "colors", "material you", "classic", "amoled", "neon", "monochrome", "cyber minimal", "liquid glass", "studio", "system terminal"),
        ),
        SettingEntry(
            "theme_studio", SettingsSection.APPEARANCE, "Theme editor",
            listOf("accent", "colour", "color", "background", "cards", "corners", "radius", "typography", "font", "motion", "animations", "density", "presets"),
        ),
        // THEME_PRESETS_2 / TEXTURES (1.25): opens the theme editor too.
        SettingEntry(
            "theme_backdrop", SettingsSection.APPEARANCE, "Gradient, texture and contrast",
            listOf(
                "gradient", "texture", "grain", "noise", "paper", "carbon", "dots", "grid", "waves", "fabric", "high contrast", "readability",
                "aurora", "midnight neon", "solar pop", "cyber violet", "frosted glass", "creative minimal", "fresh mint",
            ),
        ),
        SettingEntry("theme_mode", SettingsSection.APPEARANCE, "Light or dark", listOf("dark mode", "night mode", "light mode", "system theme")),
        SettingEntry("minimal_mode", SettingsSection.APPEARANCE, "Minimal mode", listOf("text only", "no icons")),
        SettingEntry("icon_style", SettingsSection.APPEARANCE, "App icons", listOf("themed icons", "greyscale", "grayscale", "monochrome icons"), group = "Icons and clock"),
        SettingEntry(
            "looks", SettingsSection.APPEARANCE, "Icon pack, shape and size, clock style, blur",
            listOf("icon pack", "icon shape", "circle", "squircle", "teardrop", "icon size", "app names", "labels", "clock style", "analog", "clock font", "battery by the date", "blur", "wallpaper motion", "parallax"),
        ),
        // CLOCK_STUDIO and BATTERY_STUDIO (1.27): open the studio.
        SettingEntry(
            "clock_studio", SettingsSection.APPEARANCE, "Clock Studio",
            listOf("clock face", "clock style", "flip clock", "analog", "digital", "seconds", "time zone", "world clock", "clock size", "clock font", "clock colour", "clock color"),
        ),
        SettingEntry(
            "battery_studio", SettingsSection.APPEARANCE, "Battery Studio",
            listOf("battery widget", "battery ring", "battery bar", "battery percentage", "charging", "low battery"),
        ),
        // WALLPAPER_STUDIO (1.28): open the studio.
        SettingEntry(
            "wallpaper_studio", SettingsSection.APPEARANCE, "Wallpaper Studio",
            listOf("wallpaper", "lock screen", "lock screen wallpaper", "background picture", "photo", "crop wallpaper", "blur wallpaper", "dim wallpaper", "vignette", "lock screen text", "restore wallpaper"),
        ),
        // MOTION_ENGINE (1.26)
        SettingEntry(
            "motion", SettingsSection.APPEARANCE, "Motion and app launch",
            listOf(
                "animation", "animation speed", "enhanced", "reduce motion", "app launch", "opening apps", "zoom", "fade", "slide up",
                "folders open", "haptics", "vibration", "vibrate", "battery saver", "low power", "low-power look", "power saving",
            ),
            group = "Motion",
        ),

        // ------------------------------------------------------------------- Gestures
        SettingEntry(
            "gestures", SettingsSection.GESTURES, "Gestures",
            listOf("swipe up", "swipe down", "double-tap", "double tap", "two fingers", "lock the screen", "lock", "notifications", "quick settings", "accessibility", "device admin", "command center", "control center"),
        ),

        // ------------------------------------------------------------------- AI assistant
        SettingEntry("auto_confirm_launch", SettingsSection.ASSISTANT, "Open apps without confirming", listOf("confirm", "launch apps", "ask first"), group = "Answers"),
        SettingEntry(
            "assistant_extras", SettingsSection.ASSISTANT, "Memory and spoken replies",
            listOf("remember", "memories", "saved memories", "forget", "read aloud", "text to speech", "voice", "speak"),
        ),
        SettingEntry("reminders_calendar", SettingsSection.ASSISTANT, "Save reminders to calendar", listOf("reminders", "calendar"), group = "Calendars"),
        SettingEntry("calendars", SettingsSection.ASSISTANT, "Calendars", listOf("outlook", "samsung", "ics", "subscribe", "calendar link", "agenda", "events")),
        SettingEntry(
            "notification_digest", SettingsSection.ASSISTANT, "Notification digest",
            listOf("notifications", "badges", "unread", "what did i miss", "smart pills", "keep notifications", "pause", "apps left out", "notification access"),
            group = "Notifications",
        ),
        SettingEntry("unused_threshold", SettingsSection.ASSISTANT, "\"Unused apps\" means not opened for", listOf("unused apps", "days"), group = "Tools"),
        SettingEntry("old_files_threshold", SettingsSection.ASSISTANT, "\"Old files\" means untouched for", listOf("old files", "stale files", "days")),
        SettingEntry("clear_chat", SettingsSection.ASSISTANT, "Clear chat history", listOf("delete conversations", "chats", "history")),

        // ------------------------------------------------------------------- On-device AI
        SettingEntry("model", SettingsSection.ON_DEVICE_AI, "AI model", listOf("download", "switch model", "qwen", "gguf", "model file")),
        SettingEntry(
            "model_lab", SettingsSection.ON_DEVICE_AI, "Model Lab",
            listOf("benchmark", "compatibility", "integrity", "file check", "profile", "inference monitor", "sampling", "temperature", "tokens per second"),
        ),
        SettingEntry("processor", SettingsSection.ON_DEVICE_AI, "Processor: CPU or GPU", listOf("gpu offload", "vulkan", "cpu", "accelerator", "graphics"), group = "Performance"),
        SettingEntry("context", SettingsSection.ON_DEVICE_AI, "Context window", listOf("tokens", "2048", "4096", "ram", "memory")),
        SettingEntry("threads", SettingsSection.ON_DEVICE_AI, "CPU threads", listOf("cores", "performance cores")),
        SettingEntry("idle_unload", SettingsSection.ON_DEVICE_AI, "Free RAM when idle", listOf("unload", "memory", "auto unload", "ram"), group = "Memory"),
        SettingEntry("unload_now", SettingsSection.ON_DEVICE_AI, "Free model memory now", listOf("unload", "ram", "memory")),
        SettingEntry("reasoning", SettingsSection.ON_DEVICE_AI, "Reasoning mode by default", listOf("think", "thinking", "step by step"), group = "Answers"),

        // ------------------------------------------------------------------- Daily routine
        SettingEntry(
            "day_routine", SettingsSection.DAILY_ROUTINE, "Daily routine",
            listOf("schedule", "weekday", "weekend", "steps", "habits", "contribution grid", "streak", "routine reminders"),
        ),

        // ------------------------------------------------------------------- Smart automation
        SettingEntry(
            "smart_routines", SettingsSection.AUTOMATION, "Smart Routines",
            listOf("automation", "triggers", "low battery", "headphones", "car", "bluetooth", "meeting", "when then", "if this"),
        ),

        // ------------------------------------------------------------------- Device dashboard
        SettingEntry("system_info", SettingsSection.DASHBOARD, "System info", listOf("dashboard", "processor", "cpu", "ram", "memory", "storage", "battery", "temperature", "sensors", "specs")),
        SettingEntry("dashboard_refresh", SettingsSection.DASHBOARD, "Live readings refresh every", listOf("refresh rate", "update interval", "seconds")),
        SettingEntry("battery_history", SettingsSection.DASHBOARD, "Battery and temperature history", listOf("battery history", "temperature history", "charging sessions", "discharge", "7 days")),
        SettingEntry("overheat_warnings", SettingsSection.DASHBOARD, "Overheating warnings", listOf("overheat", "hot", "temperature", "thermal", "notification")),

        // ------------------------------------------------------------------- Developer mode
        SettingEntry(
            "android_lab", SettingsSection.DEVELOPER, "Android Lab",
            listOf("system explorer", "app inspector", "log center", "logs", "android environment", "developer", "packages"),
        ),
        SettingEntry("technical_log", SettingsSection.DEVELOPER, "Technical log", listOf("log center", "logs", "troubleshooting", "timings", "errors")),

        // ------------------------------------------------------------------- Privacy & data
        SettingEntry("privacy_data", SettingsSection.PRIVACY, "Privacy & data", listOf("delete", "clear", "what is kept", "storage", "erase", "wipe")),
        SettingEntry("usage_access", SettingsSection.PRIVACY, "Usage access", listOf("permission", "last used", "app usage"), group = "Permissions"),
        SettingEntry("search_folders", SettingsSection.PRIVACY, "Folders to search", listOf("files", "folders", "documents", "permission")),
        SettingEntry("media_access", SettingsSection.PRIVACY, "Photos, videos & audio", listOf("files", "media", "permission", "storage")),
        SettingEntry("all_files", SettingsSection.PRIVACY, "All files access", listOf("files", "pdf", "zip", "documents", "permission", "storage")),
        SettingEntry("contacts_access", SettingsSection.PRIVACY, "Contacts", listOf("permission", "people", "call", "message", "text")),

        // ------------------------------------------------------------------- User profile
        SettingEntry(
            "user_profile", SettingsSection.PROFILE, "User profile",
            listOf("export", "import", "backup", "restore", "json", "xml", "markdown", "encrypted", "snapshot", "transfer"),
        ),
        SettingEntry("backup_export", SettingsSection.PROFILE, "Export encrypted backup", listOf("backup", "export", "save", "file")),
        SettingEntry("backup_import", SettingsSection.PROFILE, "Import backup", listOf("backup", "import", "restore", "file")),

        // ------------------------------------------------------------------- About
        SettingEntry("version", SettingsSection.ABOUT, "Version", listOf("about", "llama.cpp", "qwen", "build")),
        SettingEntry("feature_hub", SettingsSection.ABOUT, "Feature Hub", listOf("features", "what can it do", "help", "guide")),
        SettingEntry("privacy_policy", SettingsSection.ABOUT, "Privacy policy", listOf("privacy", "data", "policy")),
        SettingEntry("licences", SettingsSection.ABOUT, "Open-source licences", listOf("licenses", "licences", "open source", "credits")),
    )

    private val byId: Map<String, SettingEntry> = entries.associateBy { it.id }

    fun entry(id: String): SettingEntry? = byId[id]

    /** The entries of [section] that this page can draw ([available] ids), in page order. */
    fun inSection(section: SettingsSection, available: Set<String>): List<SettingEntry> =
        entries.filter { it.section == section && it.id in available }

    /** The sections with at least one entry the page can draw, in page order. */
    fun sections(available: Set<String>): List<SettingsSection> =
        SettingsSection.entries.filter { section -> entries.any { it.section == section && it.id in available } }

    /**
     * The entries matching [query], best first. Every word of the query must start a word of the
     * entry's title, keywords or section ("notif" finds the digest); a trailing "s" is ignored
     * ("notifications" finds "notification"). Ties keep page order.
     */
    fun search(query: String, available: Set<String>): List<SettingEntry> {
        val words = words(query)
        if (words.isEmpty()) return emptyList()
        val phrase = words.joinToString(" ")
        return entries.asSequence()
            .filter { it.id in available }
            .mapIndexedNotNull { index, entry -> score(entry, words, phrase)?.let { Triple(entry, it, index) } }
            .sortedWith(compareByDescending<Triple<SettingEntry, Int, Int>> { it.second }.thenBy { it.third })
            .map { it.first }
            .toList()
    }

    private fun score(entry: SettingEntry, query: List<String>, phrase: String): Int? {
        val title = words(entry.title)
        val keywords = entry.keywords.map(::words)
        val section = words(entry.section.title)
        var score = 0
        for (word in query) {
            score += when {
                title.any { it.matches(word) } -> 10
                keywords.any { kw -> kw.any { it.matches(word) } } -> 5
                section.any { it.matches(word) } -> 2
                else -> return null
            }
        }
        val titleText = title.joinToString(" ")
        if (titleText.startsWith(phrase)) score += 40 else if (titleText.contains(phrase)) score += 20
        if (keywords.any { kw -> kw.joinToString(" ").startsWith(phrase) }) score += 10
        return score
    }

    private fun String.matches(queryWord: String): Boolean {
        if (startsWith(queryWord)) return true
        val stem = queryWord.removeSuffix("s")
        return stem.length >= 3 && stem != queryWord && startsWith(stem)
    }

    /** Lower-case words; "24-hour" is "24" and "hour", "A–Z" is "a" and "z". */
    internal fun words(text: String): List<String> =
        text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
}
