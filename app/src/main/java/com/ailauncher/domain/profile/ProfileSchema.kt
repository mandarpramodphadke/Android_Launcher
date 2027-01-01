package com.ailauncher.domain.profile

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * USER_PROFILE (1.14, full version first): the user profile file, schema version 1. JSON is the
 * canonical form; XML carries the same tree. These classes are the file's own schema, separate
 * from the Room entities, so the database can change without breaking old profiles.
 */

/** What a profile can hold; each is exported and imported on its own. */
enum class ProfileCategory(
    val key: String,
    val label: String,
    /** What personal information it holds, shown before export and import. */
    val description: String,
    /** Selected for a new export unless the user changes it. */
    val selectedByDefault: Boolean,
    /** Holds personal content (not just preferences). */
    val personal: Boolean,
) {
    LAUNCHER("launcher", "Home screen and drawer", "Pages, app and folder positions, folders and their descriptions, smart folder rules, the dock, grid, icon pack, shapes and sizes, renamed and hidden apps", true, false),
    APPEARANCE("appearance", "Appearance", "Theme, light or dark, clock, fonts, blur, minimal mode, wallpaper text colour. Not your wallpaper or chat background picture", true, false),
    GESTURES("gestures", "Gestures", "What swipe down, double tap and two-finger swipe do", true, false),
    AI_CONFIGURATION("ai_configuration", "AI settings", "Model choice, context, CPU or GPU, reply profile, the assistant's name, reply style and your instructions to it. Never the model file itself", true, true),
    AI_MEMORIES("ai_memories", "Memories", "Everything you asked the assistant to remember, with categories and dates", false, true),
    ASSISTANT_HISTORY("assistant_history", "Assistant chats", "Your conversations with the assistant, with times", false, true),
    PRODUCTIVITY("productivity", "To-dos, planner and reminders", "Your to-do lists, planner blocks, upcoming reminders and daily routine made in AI Launcher. Not your calendar's events or your contacts", true, true),
    AUTOMATION("automation", "Smart Routines", "Your routines (imported routines start switched off)", true, false),
    APP_ORGANIZATION("app_organization", "App organisation", "App categories (yours and the AI's) and app nicknames", true, false),
    SEARCH_PREFERENCES("search_preferences", "Search", "Search options, and your recent searches if you choose to include them", true, false),
    PRIVACY_PREFERENCES("privacy_preferences", "Privacy preferences", "Which features are on: notification digest, memory, battery history, technical logs. Permissions are never granted by an import", true, false),
    ;

    companion object {
        fun fromKey(key: String): ProfileCategory? = entries.firstOrNull { it.key == key }
    }
}

@Serializable
data class ProfileMetadata(
    val application: String = APPLICATION,
    @SerialName("profile_name") val profileName: String,
    @SerialName("schema_version") val schemaVersion: Int = SCHEMA_VERSION,
    /** The app version that wrote it. */
    @SerialName("export_version") val exportVersion: String,
    /** ISO-8601 instant. */
    @SerialName("exported_at") val exportedAt: String,
    val format: String = FORMAT,
    /** Keys of the categories this file holds. */
    val categories: List<String> = emptyList(),
) {
    companion object {
        const val APPLICATION = "AI Launcher"
        const val FORMAT = "ailauncher-profile"
        const val SCHEMA_VERSION = 1
    }
}

@Serializable
data class ProfileFile(
    val metadata: ProfileMetadata,
    val categories: ProfileCategories = ProfileCategories(),
)

/** Absent (null) means "not in this file"; empty means "in the file, and empty". */
@Serializable
data class ProfileCategories(
    val launcher: LauncherSection? = null,
    val appearance: JsonObject? = null,
    val gestures: JsonObject? = null,
    @SerialName("ai_configuration") val aiConfiguration: AiConfigurationSection? = null,
    @SerialName("ai_memories") val aiMemories: List<MemoryRecord>? = null,
    @SerialName("assistant_history") val assistantHistory: List<ChatRecord>? = null,
    val productivity: ProductivitySection? = null,
    val automation: List<RoutineRecord>? = null,
    @SerialName("app_organization") val appOrganization: AppOrganizationSection? = null,
    @SerialName("search_preferences") val searchPreferences: SearchSection? = null,
    @SerialName("privacy_preferences") val privacyPreferences: JsonObject? = null,
) {
    fun has(category: ProfileCategory): Boolean = when (category) {
        ProfileCategory.LAUNCHER -> launcher != null
        ProfileCategory.APPEARANCE -> appearance != null
        ProfileCategory.GESTURES -> gestures != null
        ProfileCategory.AI_CONFIGURATION -> aiConfiguration != null
        ProfileCategory.AI_MEMORIES -> aiMemories != null
        ProfileCategory.ASSISTANT_HISTORY -> assistantHistory != null
        ProfileCategory.PRODUCTIVITY -> productivity != null
        ProfileCategory.AUTOMATION -> automation != null
        ProfileCategory.APP_ORGANIZATION -> appOrganization != null
        ProfileCategory.SEARCH_PREFERENCES -> searchPreferences != null
        ProfileCategory.PRIVACY_PREFERENCES -> privacyPreferences != null
    }

    val present: Set<ProfileCategory> get() = ProfileCategory.entries.filter(::has).toSet()

    /** Only [keep]. */
    fun only(keep: Set<ProfileCategory>) = ProfileCategories(
        launcher = launcher.takeIf { ProfileCategory.LAUNCHER in keep },
        appearance = appearance.takeIf { ProfileCategory.APPEARANCE in keep },
        gestures = gestures.takeIf { ProfileCategory.GESTURES in keep },
        aiConfiguration = aiConfiguration.takeIf { ProfileCategory.AI_CONFIGURATION in keep },
        aiMemories = aiMemories.takeIf { ProfileCategory.AI_MEMORIES in keep },
        assistantHistory = assistantHistory.takeIf { ProfileCategory.ASSISTANT_HISTORY in keep },
        productivity = productivity.takeIf { ProfileCategory.PRODUCTIVITY in keep },
        automation = automation.takeIf { ProfileCategory.AUTOMATION in keep },
        appOrganization = appOrganization.takeIf { ProfileCategory.APP_ORGANIZATION in keep },
        searchPreferences = searchPreferences.takeIf { ProfileCategory.SEARCH_PREFERENCES in keep },
        privacyPreferences = privacyPreferences.takeIf { ProfileCategory.PRIVACY_PREFERENCES in keep },
    )
}

@Serializable
data class LauncherSection(
    /** Settings of this category (see ProfileSettingsMap), by setting name. */
    val settings: JsonObject = JsonObject(emptyMap()),
    val pages: Int = 1,
    @SerialName("home_items") val homeItems: List<HomeItemRecord> = emptyList(),
    val folders: List<FolderRecord> = emptyList(),
    /** Renamed, hidden and docked apps. */
    val apps: List<AppPrefRecord> = emptyList(),
)

@Serializable
data class HomeItemRecord(
    /** "app", "folder" or "launcher_widget". Android's own widgets can't be restored (they need binding again). */
    val type: String,
    val page: Int,
    val x: Int,
    val y: Int,
    @SerialName("span_x") val spanX: Int = 1,
    @SerialName("span_y") val spanY: Int = 1,
    /** "package/activity" of an app. */
    val app: String? = null,
    /** The folder's name (folders are matched by name, not id). */
    val folder: String? = null,
    /** An AI Launcher widget ("todo_list:Work"). */
    val widget: String? = null,
)

@Serializable
data class FolderRecord(
    val name: String,
    val description: String? = null,
    val accent: String = "BLUE",
    val order: Int = 0,
    val packages: List<String> = emptyList(),
    @SerialName("dock_position") val dockPosition: Int? = null,
    /** A smart folder's rule ("category:MEDIA"), as AI Launcher encodes it. */
    @SerialName("smart_rule") val smartRule: String? = null,
)

@Serializable
data class AppPrefRecord(
    /** "package/activity". */
    val app: String,
    @SerialName("package") val packageName: String,
    @SerialName("custom_label") val customLabel: String? = null,
    val hidden: Boolean = false,
    @SerialName("dock_position") val dockPosition: Int? = null,
)

@Serializable
data class AiConfigurationSection(
    val settings: JsonObject = JsonObject(emptyMap()),
    /** The model settings (ModelConfig), by name. */
    val model: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class MemoryRecord(
    val text: String,
    val category: String = "NOTE",
    val importance: String = "NORMAL",
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long = createdAt,
    @SerialName("expires_at") val expiresAt: Long? = null,
)

@Serializable
data class ChatRecord(
    val conversation: String = "default",
    /** "user" or "assistant". */
    val role: String,
    val text: String,
    val at: Long,
)

@Serializable
data class ProductivitySection(
    val settings: JsonObject = JsonObject(emptyMap()),
    val todos: List<TodoRecord> = emptyList(),
    val planner: List<PlannerRecord> = emptyList(),
    /** Reminders that are still to come (past ones aren't exported). */
    val reminders: List<ReminderRecord> = emptyList(),
    /** DAILY_ROUTINE (1.16): the day schedules and their steps (absent in older profiles). */
    @SerialName("day_routine") val dayRoutine: List<DayScheduleRecord>? = null,
    /** DAILY_ROUTINE: how each day went (the contribution grid). */
    @SerialName("day_routine_history") val dayRoutineHistory: List<DayRecordRecord>? = null,
    /** ROUTINE_HOLIDAYS (1.38): the routine's holidays (absent in older profiles). */
    @SerialName("day_routine_holidays") val dayRoutineHolidays: List<DayHolidayRecord>? = null,
)

@Serializable
data class DayHolidayRecord(
    val name: String = "",
    /** "2026-12-24". */
    val from: String,
    /** The last day, inclusive ("2026-12-28"); the same as [from] for one day. */
    val to: String,
)

@Serializable
data class DayScheduleRecord(
    val name: String,
    /** "MONDAY" … "SUNDAY". */
    val days: List<String>,
    val remind: Boolean = false,
    val steps: List<DayStepRecord> = emptyList(),
)

@Serializable
data class DayStepRecord(
    val title: String,
    val kind: String = "OTHER",
    /** "07:30". */
    val start: String,
    @SerialName("duration_minutes") val durationMinutes: Int = 0,
)

@Serializable
data class DayRecordRecord(
    /** "2026-12-04". */
    val date: String,
    val schedule: String,
    val total: Int,
    val done: Int,
)

@Serializable
data class TodoRecord(
    val title: String,
    val notes: String? = null,
    val list: String = "Inbox",
    /** "low", "medium" or "high". */
    val priority: String = "medium",
    val due: Long? = null,
    val completed: Boolean = false,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("completed_at") val completedAt: Long? = null,
)

@Serializable
data class PlannerRecord(
    /** ISO date, "2026-12-04". */
    val date: String,
    /** "16:00". */
    val start: String,
    @SerialName("duration_minutes") val durationMinutes: Int,
    val title: String,
    val completed: Boolean = false,
)

@Serializable
data class ReminderRecord(val title: String, val at: Long)

@Serializable
data class RoutineRecord(
    val name: String,
    val enabled: Boolean = false,
    @SerialName("ask_first") val askFirst: Boolean = true,
    /** The routine's trigger as AI Launcher stores it ({"type": "time", …}). */
    val trigger: JsonElement,
    val actions: JsonElement,
)

@Serializable
data class AppOrganizationSection(
    val categories: List<CategoryRecord> = emptyList(),
    val aliases: List<AliasRecord> = emptyList(),
)

@Serializable
data class CategoryRecord(
    @SerialName("package") val packageName: String,
    val category: String,
    /** "USER", "AI" or "HEURISTIC". */
    val source: String,
)

@Serializable
data class AliasRecord(val alias: String, val app: String)

@Serializable
data class SearchSection(
    val settings: JsonObject = JsonObject(emptyMap()),
    /** Only when the user chose to include it. */
    val history: List<String>? = null,
)
