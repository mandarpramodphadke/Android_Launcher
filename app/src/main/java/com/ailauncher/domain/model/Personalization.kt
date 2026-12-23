package com.ailauncher.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * PERSONALIZATION_STUDIO (1.29): the hub's sections. Each is a group of [LauncherSettings]
 * fields (see [PersonalSections.PATHS]) that can be reset, undone or saved in a look together.
 */
@Serializable
enum class PersonalSection(val label: String, val description: String) {
    APPEARANCE("Appearance", "Theme, colours, textures, icons, blur and the home screen's text"),
    LAYOUT("Layout and gestures", "Home layout and grid, dock, labels, the app drawer and gestures"),
    MOTION("Motion", "Animation level, how apps open, animation speed and haptics"),
    CLOCKS("Clocks and battery", "Clock face and design, time format and the battery widget's style"),
    AI("AI behaviour", "The assistant's name, tone, reply length, your instructions and spoken replies"),
}

/**
 * Which settings each [PersonalSection] holds, and how to move a section's values from one
 * [LauncherSettings] to another. Settings are handled as JSON by name, so every field is either
 * in a section or deliberately [OUTSIDE] (PersonalizationTest checks), and a new setting can't
 * silently be left out of undo, reset and looks.
 */
object PersonalSections {

    /** Settings paths of each section; "a.b" is field b of the object a (the motion level inside the theme studio). */
    val PATHS: Map<PersonalSection, List<String>> = mapOf(
        PersonalSection.APPEARANCE to listOf(
            "themeMode", "appTheme", "studio", "minimalMode", "homeTextColor", "homeTextShade", "iconStyle", "iconPackPackage",
            "iconShape", "iconSizePercent", "blurEffects", "wallpaperParallax", "chatBackgroundDim", "notificationBadges",
        ),
        PersonalSection.LAYOUT to listOf(
            "homeLayout", "homeParts", "homeGridColumns", "homeRows", "dockStyle", "commandBarInDock", "showHomeLabels", "labelSize",
            "labelFont", "drawerLook", "drawerLayout", "drawerTab", "gridColumns", "showSuggestedApps", "showAiCommandBar", "emptyPageTip",
            "mediaControls", "doubleTapToLock", "swipeDownForNotifications", "swipeDownAction", "doubleTapAction", "twoFingerSwipeAction",
            "swipeDownApp", "doubleTapApp", "twoFingerApp",
        ),
        PersonalSection.MOTION to listOf("studio.motion", "motion", "reduceMotion", "hapticFeedback"),
        PersonalSection.CLOCKS to listOf("clockFace", "clockFont", "use24HourClock", "clockShowsBattery", "clockDesign", "batteryDesign"),
        PersonalSection.AI to listOf("assistant", "spokenReplies", "autoConfirmAppLaunch"),
    )

    /**
     * Settings that aren't about how the launcher looks or behaves: this phone's state, privacy and
     * data choices, search and productivity defaults. Undo, reset and looks never touch them.
     */
    val OUTSIDE: Set<String> = setOf(
        "onboardingCompleted", "modelSetupSeen", "chatBackground", "hiddenCalendarIds", "reminderCalendarId", "unusedAppThresholdDays",
        "staleFileThresholdDays", "notificationDigestEnabled", "instantSearch", "searchHistory", "searchChats", "searchMemories",
        "searchNotifications", "assistantMemory", "saveRemindersToCalendar", "digestRetentionHours", "digestPaused", "digestBlockedApps",
        "dashboardRefreshMillis", "batteryHistory", "overheatWarnings", "technicalLogs", "phoneSpace",
    )

    val ALL: Set<PersonalSection> = PersonalSection.entries.toSet()

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = true
    }

    private val allPaths: List<String> = PATHS.values.flatten()

    fun toJson(settings: LauncherSettings): JsonObject = json.encodeToJsonElement(LauncherSettings.serializer(), settings).jsonObject

    /** The section a settings path belongs to, or null. */
    fun sectionOf(path: String): PersonalSection? = PATHS.entries.firstOrNull { path in it.value }?.key

    /**
     * The values of [sections] in [settings], by path. An object whose fields belong partly to
     * another section (the theme studio's motion level) leaves those fields out.
     */
    fun capture(settings: LauncherSettings, sections: Set<PersonalSection> = ALL): JsonObject {
        val tree = toJson(settings)
        val out = LinkedHashMap<String, JsonElement>()
        for (section in PersonalSection.entries) {
            if (section !in sections) continue
            for (path in PATHS.getValue(section)) read(tree, path)?.let { out[path] = withoutForeign(path, it) }
        }
        return JsonObject(out)
    }

    /**
     * [target] with [values] (by path, as [capture] makes them) for [sections]. Paths of other
     * sections and unknown paths are ignored, objects are merged field by field, and a value
     * that doesn't fit (from an older or edited file) keeps the current one.
     */
    fun apply(target: LauncherSettings, values: JsonObject, sections: Set<PersonalSection> = ALL): LauncherSettings {
        var tree = toJson(target)
        for (section in PersonalSection.entries) {
            if (section !in sections) continue
            for (path in PATHS.getValue(section)) {
                val value = values[path] ?: continue
                val candidate = write(tree, path, value)
                // One value at a time, so one bad value doesn't spoil the rest.
                if (runCatching { decode(candidate) }.isSuccess) tree = candidate
            }
        }
        return decode(tree)
    }

    /** [target] with [from]'s values for [sections]. */
    fun take(sections: Set<PersonalSection>, target: LauncherSettings, from: LauncherSettings): LauncherSettings =
        apply(target, capture(from, sections), sections)

    /** [settings] with [sections] back to how AI Launcher comes. */
    fun reset(sections: Set<PersonalSection>, settings: LauncherSettings): LauncherSettings = take(sections, settings, LauncherSettings())

    /** The sections whose values differ between [a] and [b]. */
    fun differences(a: LauncherSettings, b: LauncherSettings): Set<PersonalSection> {
        val left = capture(a)
        val right = capture(b)
        return PersonalSection.entries.filterTo(LinkedHashSet()) { section -> PATHS.getValue(section).any { left[it] != right[it] } }
    }

    /**
     * [before]'s values where [after] differs, for [sections]: only the paths that changed and,
     * in an object, only its changed fields, so putting them back leaves every other value alone.
     */
    fun delta(before: LauncherSettings, after: LauncherSettings, sections: Set<PersonalSection>): JsonObject {
        val left = capture(before, sections)
        val right = capture(after, sections)
        val out = LinkedHashMap<String, JsonElement>()
        for ((path, value) in left) {
            val other = right[path]
            if (value == other) continue
            out[path] = if (value is JsonObject && other is JsonObject) JsonObject(value.filter { (key, v) -> other[key] != v }) else value
        }
        return JsonObject(out)
    }

    /** The sections of [settings] changed from the defaults. */
    fun customised(settings: LauncherSettings): Set<PersonalSection> = differences(settings, LauncherSettings())

    /** The paths in [section] whose values differ between [a] and [b]. */
    fun changedPaths(section: PersonalSection, a: LauncherSettings, b: LauncherSettings): List<String> {
        val left = capture(a, setOf(section))
        val right = capture(b, setOf(section))
        return PATHS.getValue(section).filter { left[it] != right[it] }
    }

    private fun decode(tree: JsonObject): LauncherSettings = json.decodeFromJsonElement(LauncherSettings.serializer(), tree)

    private fun read(tree: JsonObject, path: String): JsonElement? {
        val parts = path.split('.')
        var node: JsonElement = tree
        for (part in parts) node = (node as? JsonObject)?.get(part) ?: return null
        return node
    }

    /** [tree] with [value] at [path]; an object is merged into the object already there. */
    private fun write(tree: JsonObject, path: String, value: JsonElement): JsonObject {
        val parts = path.split('.')
        fun put(node: JsonObject, i: Int): JsonObject {
            val key = parts[i]
            val next = if (i == parts.lastIndex) {
                val current = node[key]
                if (value is JsonObject && current is JsonObject) JsonObject(current + value) else value
            } else {
                put(node[key] as? JsonObject ?: JsonObject(emptyMap()), i + 1)
            }
            return JsonObject(node + (key to next))
        }
        return put(tree, 0)
    }

    /** [value] at [path] without the fields that other paths own ("studio" without "motion"). */
    private fun withoutForeign(path: String, value: JsonElement): JsonElement {
        if (value !is JsonObject) return value
        val children = allPaths.filter { it.startsWith("$path.") }.map { it.removePrefix("$path.").substringBefore('.') }.toSet()
        return if (children.isEmpty()) value else JsonObject(value.filterKeys { it !in children })
    }

    /** Every path with its value as text, nested objects flattened ("studio.accent"), for reading. */
    fun readable(values: JsonObject): List<Pair<String, String>> = buildList {
        fun walk(prefix: String, element: JsonElement) {
            when (element) {
                is JsonObject -> if (element.isEmpty()) add(prefix to "—") else element.forEach { (k, v) -> walk("$prefix.$k", v) }
                is JsonNull -> add(prefix to "automatic")
                is JsonPrimitive -> add(prefix to (if (prefix.endsWith("accent", ignoreCase = true) || prefix.endsWith("tint")) colour(element) else element.contentOrNull ?: "automatic"))
                else -> add(prefix to element.toString())
            }
        }
        values.forEach { (k, v) -> walk(k, v) }
    }

    private fun colour(value: JsonPrimitive): String = value.intOrNull?.let { ThemeStudio.hex(it) } ?: value.contentOrNull ?: "automatic"
}

/** One change to the personalization settings, with what they were before, so it can be undone. */
@Serializable
data class PersonalChange(
    val id: Long,
    val atMillis: Long,
    val sections: Set<PersonalSection>,
    val label: String,
    /** The changed values as they were before the change ([PersonalSections.delta]). */
    val before: JsonObject,
)

/** The rules of the hub's change history: newest first, at most [MAX] entries. */
object PersonalHistory {
    const val MAX = 20

    /** The change from [before] to [after], or null when no section changed. */
    fun change(id: Long, atMillis: Long, before: LauncherSettings, after: LauncherSettings, label: String? = null): PersonalChange? {
        val sections = PersonalSections.differences(before, after)
        if (sections.isEmpty()) return null
        return PersonalChange(id, atMillis, sections, label ?: describe(sections), PersonalSections.delta(before, after, sections))
    }

    fun describe(sections: Set<PersonalSection>): String = when (sections.size) {
        0 -> "Nothing changed"
        PersonalSection.entries.size -> "Everything changed"
        else -> sections.joinToString(" and ") { it.label } + " changed"
    }

    fun add(history: List<PersonalChange>, change: PersonalChange): List<PersonalChange> = (listOf(change) + history).take(MAX)

    /** "Just now", "5 min ago", "3 h ago", "Yesterday", "4 days ago": when a change was made. */
    fun ago(atMillis: Long, nowMillis: Long): String {
        val minutes = (nowMillis - atMillis).coerceAtLeast(0) / MINUTE_MILLIS
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "$minutes min ago"
            minutes < 24 * 60 -> "${minutes / 60} h ago"
            minutes < 2 * 24 * 60 -> "Yesterday"
            else -> "${minutes / (24 * 60)} days ago"
        }
    }

    private const val MINUTE_MILLIS = 60_000L

    /** [current] with the values [change] made put back as they were; later changes to other values stay. */
    fun undo(change: PersonalChange, current: LauncherSettings): LauncherSettings =
        PersonalSections.apply(current, change.before, change.sections)
}

/** A saved look: the values of some or all [PersonalSection]s, under a name. */
@Serializable
data class PersonalLook(
    val id: Long,
    val name: String,
    val savedAtMillis: Long,
    /** By settings path ([PersonalSections.capture]). */
    val values: JsonObject,
) {
    /** The sections this look holds. */
    val sections: Set<PersonalSection>
        get() = PersonalSection.entries.filterTo(LinkedHashSet()) { s -> PersonalSections.PATHS.getValue(s).any { it in values } }
}

/** The rules of saved looks. */
object PersonalLooks {
    const val MAX_LOOKS = 12
    const val MAX_NAME = 40
    const val DEFAULT_NAME = "My look"

    fun cleanName(name: String): String = name.replace('\n', ' ').replace('\r', ' ').trim().take(MAX_NAME)

    /** A look of [settings]'s [sections]. */
    fun capture(id: Long, name: String, settings: LauncherSettings, savedAtMillis: Long, sections: Set<PersonalSection> = PersonalSections.ALL): PersonalLook =
        PersonalLook(id, cleanName(name).ifEmpty { DEFAULT_NAME }, savedAtMillis, PersonalSections.capture(settings, sections))

    /** [current] with [look]'s values for those of [sections] it holds. */
    fun apply(look: PersonalLook, current: LauncherSettings, sections: Set<PersonalSection> = PersonalSections.ALL): LauncherSettings =
        PersonalSections.apply(current, look.values, sections intersect look.sections)

    /** [name], or "[name] (2)" and so on when [taken] already has it (ignoring case). */
    fun uniqueName(name: String, taken: Collection<String>): String {
        val base = cleanName(name).ifEmpty { DEFAULT_NAME }
        val used = taken.map { it.lowercase() }.toSet()
        if (base.lowercase() !in used) return base
        var n = 2
        while (true) {
            val suffix = " ($n)"
            val candidate = base.take(MAX_NAME - suffix.length) + suffix
            if (candidate.lowercase() !in used) return candidate
            n++
        }
    }

    /** Only the known paths of [values], so a look from an edited or newer file holds nothing else. */
    fun knownValues(values: JsonObject): JsonObject = JsonObject(values.filterKeys { PersonalSections.sectionOf(it) != null })
}

class LooksException(message: String) : Exception(message)

/** The looks file: JSON, or Markdown for reading that carries the same JSON for importing. */
object LooksCodec {
    const val FORMAT = "ai-launcher-looks"
    const val VERSION = 1
    private const val FENCE = "```json"

    @Serializable
    data class LooksFile(
        val format: String = FORMAT,
        val version: Int = VERSION,
        val exportedAt: String = "",
        val appVersion: String = "",
        val looks: List<PersonalLook> = emptyList(),
    )

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = true
    }

    fun toJson(looks: List<PersonalLook>, exportedAt: String, appVersion: String): String =
        json.encodeToString(LooksFile.serializer(), LooksFile(exportedAt = exportedAt, appVersion = appVersion, looks = looks))

    fun toMarkdown(looks: List<PersonalLook>, exportedAt: String, appVersion: String): String = buildString {
        appendLine("# AI Launcher looks")
        appendLine()
        appendLine("Exported $exportedAt by AI Launcher $appVersion. ${looks.size} ${if (looks.size == 1) "look" else "looks"}.")
        appendLine()
        appendLine("> To bring these looks back, import this file in Personalization Studio ▸ Looks. Keep the data block at the end as it is.")
        for (look in looks) {
            appendLine()
            appendLine("## ${md(look.name)}")
            for (section in look.sections) {
                appendLine()
                appendLine("### ${section.label}")
                appendLine()
                appendLine("| Setting | Value |")
                appendLine("|---|---|")
                val own = JsonObject(look.values.filterKeys { PersonalSections.sectionOf(it) == section })
                PersonalSections.readable(own).forEach { (k, v) -> appendLine("| ${cell(k)} | ${cell(v)} |") }
            }
        }
        appendLine()
        appendLine("## Data for import")
        appendLine()
        appendLine(FENCE)
        appendLine(toJson(looks, exportedAt, appVersion))
        appendLine("```")
    }

    /** The looks in a JSON or Markdown looks file; throws [LooksException] with a reason the user can read. */
    fun read(text: String): List<PersonalLook> {
        val trimmed = text.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        val body = when {
            trimmed.startsWith("{") -> trimmed
            trimmed.contains(FENCE) -> trimmed.substringAfter(FENCE).substringBefore("```").trim()
            else -> throw LooksException("This isn't an AI Launcher looks file.")
        }
        val root = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: throw LooksException("The looks file is damaged.")
        if (root["format"]?.jsonPrimitive?.contentOrNull != FORMAT) throw LooksException("This isn't an AI Launcher looks file.")
        val version = root["version"]?.jsonPrimitive?.intOrNull ?: throw LooksException("The looks file is damaged.")
        if (version > VERSION) throw LooksException("These looks come from a newer AI Launcher. Update the app to import them.")
        val file = runCatching { json.decodeFromJsonElement(LooksFile.serializer(), root) }.getOrNull() ?: throw LooksException("The looks file is damaged.")
        return file.looks.mapNotNull { look ->
            val values = PersonalLooks.knownValues(look.values)
            if (values.isEmpty()) null else look.copy(name = PersonalLooks.cleanName(look.name).ifEmpty { PersonalLooks.DEFAULT_NAME }, values = values)
        }
    }

    private fun cell(text: String) = text.replace("|", "\\|").replace("\n", " ")
    private fun md(text: String) = text.replace("\n", " ").replace("#", "\\#")
}
