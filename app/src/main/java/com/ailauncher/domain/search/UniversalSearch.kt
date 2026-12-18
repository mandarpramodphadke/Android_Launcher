package com.ailauncher.domain.search

import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.AudioRoute
import java.time.ZonedDateTime
import kotlin.math.max

/*
 * UNIVERSAL_SEARCH (1.13, full version first): one search across what AI Launcher can see on the
 * phone. Sources are read live (Room, MediaStore, the contacts provider, the app list) when the
 * user searches; nothing is copied into another index or sent anywhere. These rules are pure.
 */

/** Groups shown as filter chips. */
enum class SearchFilter(val label: String) {
    ALL("All"),
    APPS("Apps"),
    PEOPLE("People"),
    TASKS("Tasks"),
    FILES("Files"),
    CHATS("Chats"),
    MEMORIES("Memories"),
    SETTINGS("Settings"),
    NOTIFICATIONS("Notifications"),
}

enum class SearchKind(val label: String, val filter: SearchFilter) {
    ANSWER("Answer", SearchFilter.ALL),
    APP("App", SearchFilter.APPS),
    CONTACT("Contact", SearchFilter.PEOPLE),
    TODO("To-do", SearchFilter.TASKS),
    PLANNER("Planner", SearchFilter.TASKS),
    REMINDER("Reminder", SearchFilter.TASKS),
    FILE("File", SearchFilter.FILES),
    CHAT("Assistant chat", SearchFilter.CHATS),
    MEMORY("Memory", SearchFilter.MEMORIES),
    LAUNCHER_SETTING("AI Launcher setting", SearchFilter.SETTINGS),
    PHONE_SETTING("Phone setting", SearchFilter.SETTINGS),
    NOTIFICATION("Notification", SearchFilter.NOTIFICATIONS),
}

/**
 * One result. [ref] says what to open: a package name, an id, a content URI, a settings action
 * or a launcher page key, depending on [kind].
 */
data class SearchHit(
    val kind: SearchKind,
    val ref: String,
    val title: String,
    val subtitle: String? = null,
    val score: Double,
    val atMillis: Long? = null,
)

enum class QueryKind {
    EMPTY,

    /** "15% of 2400", "5 km in miles": answered on the spot. */
    CALCULATION,

    /** Digits that look like a phone number: contacts first. */
    PHONE_NUMBER,

    /** "how do I…", "what is…", ends with "?": the assistant may answer it better. */
    QUESTION,

    /** "set an alarm…", "remind me…", "open…": something to do, for the assistant. */
    COMMAND,
    TEXT,
}

object QueryClassifier {
    private val QUESTION = Regex("""^(?:what|what's|whats|how|why|when|where|who|which|is|are|can|could|should|does|do|explain|tell me)\b""")
    private val COMMAND = Regex("""^(?:set|remind|open|launch|call|text|message|send|turn|switch|start|play|add|create|schedule|block|remember|forget|find|show)\b""")
    private val PHONE = Regex("""^\+?[\d\s()-]{6,}$""")

    fun classify(query: String): QueryKind {
        val q = query.trim().lowercase()
        return when {
            q.isEmpty() -> QueryKind.EMPTY
            QuickAnswers.answer(q) != null -> QueryKind.CALCULATION
            PHONE.matches(q) && q.count { it.isDigit() } >= 6 -> QueryKind.PHONE_NUMBER
            q.endsWith("?") || (QUESTION.containsMatchIn(q) && q.split(' ').size >= 3) -> QueryKind.QUESTION
            COMMAND.containsMatchIn(q) && q.split(' ').size >= 2 -> QueryKind.COMMAND
            else -> QueryKind.TEXT
        }
    }
}

object SearchScoring {
    /** Below this, a fuzzy match is noise. */
    const val MIN_SCORE = 0.42

    /** How strongly each kind ranks against the others for the same match quality. */
    private val WEIGHT = mapOf(
        SearchKind.ANSWER to 1.3,
        SearchKind.APP to 1.15,
        SearchKind.CONTACT to 1.1,
        SearchKind.LAUNCHER_SETTING to 1.0,
        SearchKind.PHONE_SETTING to 0.95,
        SearchKind.TODO to 1.0,
        SearchKind.PLANNER to 0.95,
        SearchKind.REMINDER to 0.95,
        SearchKind.FILE to 0.9,
        SearchKind.MEMORY to 0.95,
        SearchKind.CHAT to 0.85,
        SearchKind.NOTIFICATION to 0.85,
    )

    /**
     * 0..1 for how well [query] matches [names] (the best of them), with up to +0.1 for something
     * from the last week; null when it doesn't match.
     */
    fun score(query: String, names: List<String?>, atMillis: Long? = null, nowMillis: Long = System.currentTimeMillis()): Double? {
        val q = FuzzyMatcher.normalize(query)
        if (q.isEmpty()) return null
        var best = 0
        for (name in names) {
            if (name.isNullOrBlank()) continue
            val n = FuzzyMatcher.normalize(name)
            // Long text (a chat message, a note): a whole-word or substring match is what counts.
            val s = if (n.length > 60) longTextScore(q, n) else FuzzyMatcher.score(q, n)
            best = max(best, s)
        }
        if (best <= 0) return null
        var score = best / 1000.0
        if (atMillis != null) {
            val days = (nowMillis - atMillis) / 86_400_000.0
            if (days in -30.0..7.0) score += 0.1 * (1 - (kotlin.math.abs(days) / 30.0).coerceIn(0.0, 1.0))
        }
        return score.takeIf { it >= MIN_SCORE }
    }

    private fun longTextScore(q: String, text: String): Int = when {
        Regex("""\b${Regex.escape(q)}\b""").containsMatchIn(text) -> 720
        text.contains(q) -> 620
        else -> 0
    }

    /**
     * The results to show: weighted by kind, the best few per kind (so one source can't crowd
     * out the others), then by score; only [filter]'s kinds unless it is ALL.
     */
    fun rank(hits: List<SearchHit>, filter: SearchFilter, perKind: Int = 4, limit: Int = 40, queryKind: QueryKind = QueryKind.TEXT): List<SearchHit> {
        val chosen = hits.filter { filter == SearchFilter.ALL || it.kind.filter == filter || it.kind == SearchKind.ANSWER }
        val boost: (SearchKind) -> Double = { kind ->
            when {
                queryKind == QueryKind.PHONE_NUMBER && kind == SearchKind.CONTACT -> 1.4
                queryKind == QueryKind.QUESTION && (kind == SearchKind.CHAT || kind == SearchKind.MEMORY) -> 1.15
                else -> 1.0
            }
        }
        return chosen
            .groupBy { it.kind }
            .flatMap { (kind, list) -> list.sortedByDescending { it.score }.take(if (filter == SearchFilter.ALL) perKind else limit).map { it to it.score * (WEIGHT[kind] ?: 1.0) * boost(kind) } }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    /** "…the agenda for tomorrow…": the part of a long text around the match, for the subtitle. */
    fun snippet(text: String, query: String, width: Int = 80): String {
        val flat = text.replace(Regex("\\s+"), " ").trim()
        if (flat.length <= width) return flat
        val at = flat.lowercase().indexOf(query.trim().lowercase()).coerceAtLeast(0)
        val start = (at - width / 3).coerceAtLeast(0)
        val end = (start + width).coerceAtMost(flat.length)
        return (if (start > 0) "…" else "") + flat.substring(start, end).trim() + (if (end < flat.length) "…" else "")
    }
}

/** A page of AI Launcher's own settings that search can open. */
data class LauncherSettingEntry(val title: String, val keywords: List<String>, val page: String)

/** AI Launcher's settings, so "dark mode" or "routines" finds the right page. */
object LauncherSettingsIndex {
    const val SETTINGS = "settings"
    const val ROUTINES = "routines"
    const val MODEL_LAB = "model_lab"
    const val MODEL = "model"
    const val SYSTEM_INFO = "system_info"
    const val ANDROID_LAB = "android_lab"
    const val PLANNER = "planner"
    const val PROFILE = "profile"
    const val PRIVACY_DATA = "privacy_data"
    const val FEATURE_HUB = "feature_hub"
    const val DAY_ROUTINE = "day_routine"
    const val THEME_STUDIO = "theme_studio"
    const val DRAWER_STYLE = "drawer_style"
    const val CLOCK_STUDIO = "clock_studio"
    const val BATTERY_STUDIO = "battery_studio"
    const val WALLPAPER_STUDIO = "wallpaper_studio"
    const val PERSONALIZATION_STUDIO = "personalization_studio"

    val entries = listOf(
        LauncherSettingEntry("Theme and colours", listOf("theme", "dark mode", "light mode", "colours", "colors", "amoled", "material you", "appearance"), SETTINGS),
        LauncherSettingEntry("Minimal mode", listOf("minimal", "text only", "simple home"), SETTINGS),
        LauncherSettingEntry("Icon pack and icon shape", listOf("icon pack", "icons", "shape", "icon size"), SETTINGS),
        LauncherSettingEntry("Clock style", listOf("clock", "font", "date"), SETTINGS),
        LauncherSettingEntry("Gestures", listOf("swipe", "double tap", "gesture", "lock"), SETTINGS),
        LauncherSettingEntry("Dock and grid", listOf("dock", "grid", "columns", "rows"), SETTINGS),
        LauncherSettingEntry("Hidden apps", listOf("hide", "hidden", "private space"), SETTINGS),
        LauncherSettingEntry("Assistant name and instructions", listOf("assistant", "aura", "system prompt", "instructions", "behaviour", "behavior"), SETTINGS),
        LauncherSettingEntry("Saved memories", listOf("memory", "memories", "remember", "forget"), SETTINGS),
        LauncherSettingEntry("Replies read aloud", listOf("speech", "voice", "read aloud", "tts"), SETTINGS),
        LauncherSettingEntry("Notification digest", listOf("notifications", "digest", "retention", "blocked apps"), SETTINGS),
        LauncherSettingEntry("Calendars", listOf("calendar", "ics", "subscribe"), SETTINGS),
        LauncherSettingEntry("User profile, backup and restore", listOf("profile", "backup", "restore", "export", "import", "snapshot", "new phone"), PROFILE),
        LauncherSettingEntry("Privacy & data", listOf("privacy", "delete data", "clear data", "clear history", "stored data", "reset"), PRIVACY_DATA),
        LauncherSettingEntry(
            "Theme editor", listOf("theme editor", "accent", "accent colour", "accent color", "corners", "rounded", "font", "typography", "glass", "liquid glass", "studio", "cyber", "terminal", "density", "animations", "transparency", "cards"),
            THEME_STUDIO,
        ),
        LauncherSettingEntry(
            "Drawer style", listOf("drawer", "app drawer", "app list", "grid", "compact", "list", "category cards", "smart drawer", "columns", "sort apps", "most used", "newest", "letter index", "tabs"),
            DRAWER_STYLE,
        ),
        LauncherSettingEntry(
            "Clock Studio", listOf("clock face", "flip clock", "analog clock", "digital clock", "seconds", "time zone", "world clock", "clock size", "clock colour", "clock color"),
            CLOCK_STUDIO,
        ),
        LauncherSettingEntry(
            "Battery Studio", listOf("battery widget", "battery ring", "battery bar", "battery percentage", "charging animation", "low battery colour"),
            BATTERY_STUDIO,
        ),
        LauncherSettingEntry(
            "Wallpaper Studio", listOf("wallpaper", "lock screen", "lock screen wallpaper", "background picture", "set wallpaper", "blur wallpaper", "crop wallpaper"),
            WALLPAPER_STUDIO,
        ),
        LauncherSettingEntry(
            "Personalization Studio", listOf("personalization", "personalisation", "customise", "customize", "undo", "undo change", "reset look", "saved looks", "my looks"),
            PERSONALIZATION_STUDIO,
        ),
        LauncherSettingEntry("Daily routine", listOf("routine", "daily routine", "habits", "streak", "wake up", "gym", "schedule", "weekdays", "weekends"), DAY_ROUTINE),
        LauncherSettingEntry("Feature Hub", listOf("features", "all features", "what can it do", "help", "quick controls", "dashboard widgets"), FEATURE_HUB),
        LauncherSettingEntry("Home layout", listOf("layout", "dashboard", "focus", "minimal", "productivity", "technical", "agenda", "status line", "reduce motion", "animations"), SETTINGS),
        LauncherSettingEntry("Smart Routines", listOf("routine", "routines", "automation", "trigger", "bedtime"), ROUTINES),
        LauncherSettingEntry("AI model", listOf("model", "qwen", "download", "gpu", "cpu", "context"), MODEL),
        LauncherSettingEntry("Model Lab", listOf("benchmark", "profile", "temperature", "top-p", "model lab", "speed"), MODEL_LAB),
        LauncherSettingEntry("System info", listOf("battery", "ram", "storage", "cpu", "temperature", "sensors", "dashboard"), SYSTEM_INFO),
        LauncherSettingEntry("Android Lab", listOf("developer", "logs", "app inspector", "system explorer", "lab"), ANDROID_LAB),
        LauncherSettingEntry("To-dos and planner", listOf("todo", "to-do", "tasks", "planner", "agenda"), PLANNER),
    )

    fun search(query: String, now: Long = System.currentTimeMillis()): List<SearchHit> = entries.mapNotNull { entry ->
        SearchScoring.score(query, listOf(entry.title) + entry.keywords, nowMillis = now)?.let { score ->
            SearchHit(SearchKind.LAUNCHER_SETTING, entry.page, entry.title, "AI Launcher", score)
        }
    }
}

/** What the phone is doing now, for contextual app suggestions. */
data class SuggestionSignals(
    val now: ZonedDateTime,
    val audioRoute: AudioRoute = AudioRoute.SPEAKER,
    val batteryPercent: Int? = null,
    val charging: Boolean = false,
    /** Minutes until the next calendar event, if one starts within the hour. */
    val minutesToNextEvent: Long? = null,
    /** A category a Smart Routine asked to suggest. */
    val routineCategory: AppCategory? = null,
)

/** Why apps are being suggested right now, with the categories to suggest from; null when nothing stands out. */
data class ContextHint(val reason: String, val categories: List<AppCategory>)

object ContextualSuggestions {
    fun hint(signals: SuggestionSignals): ContextHint? = when {
        signals.routineCategory != null -> ContextHint("From your routine", listOf(signals.routineCategory))
        signals.audioRoute == AudioRoute.CAR -> ContextHint("In the car", listOf(AppCategory.TRAVEL, AppCategory.MEDIA))
        signals.minutesToNextEvent != null && signals.minutesToNextEvent in 0..30 ->
            ContextHint("Meeting in ${signals.minutesToNextEvent} min", listOf(AppCategory.PRODUCTIVITY, AppCategory.COMMUNICATION))
        signals.audioRoute == AudioRoute.HEADPHONES || signals.audioRoute == AudioRoute.BLUETOOTH_AUDIO -> ContextHint("Headphones connected", listOf(AppCategory.MEDIA))
        signals.batteryPercent != null && signals.batteryPercent <= 15 && !signals.charging -> ContextHint("Battery low", listOf(AppCategory.UTILITIES))
        else -> null
    }

    /** The apps of the hint's categories, most used first. */
    fun apps(hint: ContextHint, apps: List<AppInfo>, limit: Int = 5): List<AppInfo> = apps
        .filter { !it.isHidden && it.category in hint.categories }
        .distinctBy { it.packageName }
        .sortedWith(compareBy<AppInfo> { hint.categories.indexOf(it.category) }.thenByDescending { it.launchCount }.thenBy { it.label.lowercase() })
        .take(limit)
}
