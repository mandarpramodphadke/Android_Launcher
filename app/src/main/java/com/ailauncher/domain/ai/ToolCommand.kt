package com.ailauncher.domain.ai

import com.ailauncher.domain.model.ContactActionType
import com.ailauncher.domain.model.FileActivityMode
import com.ailauncher.domain.model.FileTypeFilter
import com.ailauncher.domain.model.TodoPriority
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * A validated, strongly typed action produced by [ToolRouter] from the model's raw JSON tool call.
 * Executed by [com.ailauncher.domain.action.ActionExecutor].
 */
sealed interface ToolCommand {
    /** Tool name as declared to the model. */
    val toolName: String

    /** Side-effect free tools run automatically and feed their result back to the model. */
    val isReadOnly: Boolean get() = false

    /** AI_CORE's troubleshooting tools (get_system_health, get_app_details, get_model_performance). */
    val isTroubleshooting: Boolean get() = this is GetSystemHealth || this is GetAppDetails || this == GetModelPerformance

    /**
     * DAILY_ASSISTANT: the card already answers ("what should I do next?", "prepare work mode"),
     * worked out on the phone, so the model isn't woken to explain it.
     */
    val answersItself: Boolean get() = this == PlanNextStep || this == PrepareWorkMode || this is FindApp || this is ManageRoutine

    /**
     * AI_ACTIONS (1.24): launcher actions the phone plans and runs itself ("add Spotify to my
     * favourites", "switch the drawer to 2 columns"). Quick commands only: they are not declared to
     * the model, so its prompt and KV cache are unchanged.
     */
    val isLauncherAction: Boolean
        get() = this is FindApp || this is PinApp || this is AddAppToFolder || this is ChangeLook || this is OpenSettingsScreen

    data class SetAlarm(
        val hour: Int,
        val minute: Int,
        val label: String?,
        /** java.util.Calendar day constants (SUNDAY = 1 … SATURDAY = 7); empty = one-shot alarm. */
        val days: List<Int>,
    ) : ToolCommand {
        override val toolName get() = ToolNames.SET_ALARM
    }

    data class SetTimer(val seconds: Int, val label: String?) : ToolCommand {
        override val toolName get() = ToolNames.SET_TIMER
    }

    data class CreateReminder(val title: String, val timestampMillis: Long) : ToolCommand {
        override val toolName get() = ToolNames.CREATE_REMINDER
    }

    data class LaunchApp(val appName: String) : ToolCommand {
        override val toolName get() = ToolNames.LAUNCH_APP
    }

    data class ToggleSetting(val setting: DeviceSetting, val state: ToggleState) : ToolCommand {
        override val toolName get() = ToolNames.TOGGLE_SETTING
    }

    data object SortApps : ToolCommand {
        override val toolName get() = ToolNames.SORT_APPS
    }

    data object GetTodayAgenda : ToolCommand {
        override val toolName get() = ToolNames.GET_TODAY_AGENDA
        override val isReadOnly get() = true
    }

    /** This phone's specs and status, and which on-device AI models suit it. */
    data object GetDeviceInfo : ToolCommand {
        override val toolName get() = ToolNames.GET_DEVICE_INFO
        override val isReadOnly get() = true
    }

    /** AI_CORE: one area of this phone's health, read live, with what can't be read said so. */
    data class GetSystemHealth(val topic: HealthTopic) : ToolCommand {
        override val toolName get() = ToolNames.GET_SYSTEM_HEALTH
        override val isReadOnly get() = true
    }

    /** AI_CORE: an installed app's version, size, battery setting and permissions. */
    data class GetAppDetails(val appName: String, val aspect: AppAspect) : ToolCommand {
        override val toolName get() = ToolNames.GET_APP_DETAILS
        override val isReadOnly get() = true
    }

    /** AI_CORE: how the on-device model performs here (speed, backend, benchmarks, what slows it). */
    data object GetModelPerformance : ToolCommand {
        override val toolName get() = ToolNames.GET_MODEL_PERFORMANCE
        override val isReadOnly get() = true
    }

    /**
     * Things the user asked the assistant to remember (ASSISTANT_MEMORY). Listing is read-only;
     * saving runs at once (it is what the user just asked for, and easy to undo); forgetting asks.
     */
    data class ManageMemory(val action: MemoryAction, val text: String? = null) : ToolCommand {
        override val toolName get() = ToolNames.MANAGE_MEMORY
        override val isReadOnly get() = action == MemoryAction.LIST
    }

    /** [inactiveDays] null = the user's default threshold from Settings. */
    data class ListUnusedApps(val inactiveDays: Int?) : ToolCommand {
        override val toolName get() = ToolNames.LIST_UNUSED_APPS
        override val isReadOnly get() = true
    }

    data class FindLargestFiles(val limit: Int, val fileType: FileTypeFilter) : ToolCommand {
        override val toolName get() = ToolNames.FIND_LARGEST_FILES
        override val isReadOnly get() = true
    }

    /**
     * Date filters are resolved to concrete days by the router. [unusedDays] null with
     * [FileActivityMode.UNUSED_SINCE] = the user's default stale-file threshold.
     */
    data class QueryFilesByActivity(
        val mode: FileActivityMode,
        val unusedDays: Int?,
        val startDate: LocalDate?,
        val endDate: LocalDate?,
        val fileType: FileTypeFilter,
    ) : ToolCommand {
        override val toolName get() = ToolNames.QUERY_FILES_BY_ACTIVITY
        override val isReadOnly get() = true
    }

    data class ManageTodo(
        val action: TodoAction,
        val title: String? = null,
        val listName: String? = null,
        val priority: TodoPriority? = null,
        val dueAtMillis: Long? = null,
        val todoId: Long? = null,
    ) : ToolCommand {
        override val toolName get() = ToolNames.MANAGE_TODO
        override val isReadOnly get() = action == TodoAction.LIST
    }

    data class ManagePlanner(
        val action: PlannerAction,
        val date: LocalDate? = null,
        /** Minutes after midnight. */
        val startMinutes: Int? = null,
        val durationMinutes: Int? = null,
        val title: String? = null,
        val blockId: Long? = null,
    ) : ToolCommand {
        override val toolName get() = ToolNames.MANAGE_PLANNER
        override val isReadOnly get() = action == PlannerAction.GET_DAY_PLAN
    }

    /**
     * ROUTINE_ASSISTANT (1.34): the Daily routine in AI Launcher (the user's own repeating steps),
     * not the calendar. [days] picks the schedule ("weekdays", "Saturday"); null is today's.
     */
    data class ManageRoutine(
        val action: RoutineAction,
        val days: Set<DayOfWeek>? = null,
        /** The step to add, or the one to change, remove or tick off. */
        val title: String? = null,
        /** Minutes after midnight. */
        val startMinutes: Int? = null,
        val durationMinutes: Int? = null,
        val newTitle: String? = null,
        /** ORGANIZE: when the day starts and ends (minutes after midnight), when the user said. */
        val wakeMinutes: Int? = null,
        val bedMinutes: Int? = null,
        /**
         * ROUTINE_HOLIDAYS (1.38): the holiday's first and last day (the same for one day). For
         * ADD_HOLIDAY and REMOVE_HOLIDAY; [title] is then the holiday's name, if any.
         */
        val holidayStart: LocalDate? = null,
        val holidayEnd: LocalDate? = null,
    ) : ToolCommand {
        override val toolName get() = ToolNames.MANAGE_ROUTINE

        /** ORGANIZE only shows what it would change; APPLY_ORGANIZE saves it. */
        override val isReadOnly get() = action == RoutineAction.SHOW || action == RoutineAction.ORGANIZE || action == RoutineAction.SHOW_HOLIDAYS
    }

    /**
     * DAILY_ASSISTANT: what to do next, from today's routine, calendar, planner, reminders and
     * to-dos. A quick command only: not declared to the model, so its prompt is unchanged.
     */
    data object PlanNextStep : ToolCommand {
        override val toolName get() = ToolNames.PLAN_NEXT_STEP
        override val isReadOnly get() = true
    }

    /**
     * DAILY_ASSISTANT: the work apps, work to-dos and next meeting or planner block. Reading only;
     * Do Not Disturb is offered as a separate card that asks first. A quick command only.
     */
    data object PrepareWorkMode : ToolCommand {
        override val toolName get() = ToolNames.PREPARE_WORK_MODE
        override val isReadOnly get() = true
    }

    /** Reads the opt-in notification digest (last 24 h); [appName] narrows it to one app. */
    data class SummarizeNotifications(val appName: String? = null) : ToolCommand {
        override val toolName get() = ToolNames.SUMMARIZE_NOTIFICATIONS
        override val isReadOnly get() = true
    }

    data class ContactAction(val action: ContactActionType, val contactName: String, val message: String?) : ToolCommand {
        override val toolName get() = ToolNames.CONTACT_ACTION
    }

    /** AI_ACTIONS: the installed apps that best match [query], each with why it matched. */
    data class FindApp(val query: String) : ToolCommand {
        override val toolName get() = ToolNames.FIND_APP
        override val isReadOnly get() = true
    }

    /** AI_ACTIONS: adds an app to the favourites row (the dock), or with [pin] false takes it off. */
    data class PinApp(val appName: String, val pin: Boolean = true) : ToolCommand {
        override val toolName get() = ToolNames.PIN_APP
    }

    /** AI_ACTIONS: puts an app in a folder, making the folder if there is none of that name. */
    data class AddAppToFolder(val appName: String, val folderName: String) : ToolCommand {
        override val toolName get() = ToolNames.ADD_APP_TO_FOLDER
    }

    /** AI_ACTIONS: one look setting; [value] is canonical ([LookValues.normalize]). */
    data class ChangeLook(val option: LookOption, val value: String) : ToolCommand {
        override val toolName get() = ToolNames.CHANGE_LOOK
    }

    /** AI_ACTIONS: opens one of Android's own settings screens (what the launcher may not change itself). */
    data class OpenSettingsScreen(val screen: SettingsScreen) : ToolCommand {
        override val toolName get() = ToolNames.OPEN_SETTINGS_SCREEN
    }
}

/** AI_ACTIONS: the look settings the assistant can change. */
enum class LookOption(val wireName: String, val label: String) {
    ACCENT("accent", "accent colour"),
    THEME("theme", "theme"),
    THEME_MODE("theme_mode", "light or dark"),
    DRAWER_COLUMNS("drawer_columns", "drawer columns"),
    DRAWER_STYLE("drawer_style", "drawer style"),
    HOME_COLUMNS("home_columns", "home screen columns"),
    ICON_SIZE("icon_size", "icon size"),
    APP_NAMES("app_names", "app names on the home screen"),
    /** THEME_PRESETS_2 (1.25): standard or high. */
    CONTRAST("contrast", "contrast"),
    /** TEXTURES (1.25): a texture's name, or none. */
    TEXTURE("texture", "texture"),
    ;

    companion object {
        fun fromWire(value: String?): LookOption? = entries.firstOrNull { it.wireName == value?.trim()?.lowercase() }
    }
}

/** AI_ACTIONS: Android settings screens the assistant can open (public intents, no permission). */
enum class SettingsScreen(val wireName: String, val label: String) {
    WIFI("wifi", "Wi-Fi"),
    BLUETOOTH("bluetooth", "Bluetooth"),
    DISPLAY("display", "Display"),
    BATTERY("battery", "Battery"),
    SOUND("sound", "Sound"),
    WALLPAPER("wallpaper", "Wallpaper"),
    APPS("apps", "Apps"),
    STORAGE("storage", "Storage"),
    LOCATION("location", "Location"),
    ACCESSIBILITY("accessibility", "Accessibility"),
    DATE_TIME("date_time", "Date and time"),
    LANGUAGE("language", "Language"),
    SECURITY("security", "Security"),
    PRIVACY("privacy", "Privacy"),
    AIRPLANE("airplane", "Airplane mode"),
    NFC("nfc", "NFC"),
    DEFAULT_APPS("default_apps", "Default apps"),
    ABOUT("about", "About phone"),
    DEVELOPER("developer", "Developer options"),
    ;

    companion object {
        fun fromWire(value: String?): SettingsScreen? = entries.firstOrNull { it.wireName == value?.trim()?.lowercase() }
    }
}

enum class TodoAction(val wireName: String) {
    ADD("add"), COMPLETE("complete"), DELETE("delete"), LIST("list");

    companion object {
        fun fromWire(value: String?): TodoAction? = when (value?.trim()?.lowercase()) {
            "add", "create", "new", "insert", "add_todo", "add_task" -> ADD
            "complete", "done", "finish", "check", "mark_done", "completed", "tick" -> COMPLETE
            "delete", "remove", "drop", "clear" -> DELETE
            "list", "show", "get", "read", "view", "all" -> LIST
            else -> null
        }
    }
}

enum class MemoryAction(val wireName: String) {
    SAVE("save"), LIST("list"), FORGET("forget");

    companion object {
        fun fromWire(value: String?): MemoryAction? = when (value?.trim()?.lowercase()?.replace(' ', '_')) {
            "save", "add", "remember", "store", "keep", "note", "create" -> SAVE
            "list", "show", "get", "read", "view", "all", "recall" -> LIST
            "forget", "delete", "remove", "clear", "erase" -> FORGET
            else -> null
        }
    }
}

enum class PlannerAction(val wireName: String) {
    SCHEDULE_BLOCK("schedule_block"), RESCHEDULE("reschedule"), REMOVE_BLOCK("remove_block"), GET_DAY_PLAN("get_day_plan");

    companion object {
        fun fromWire(value: String?): PlannerAction? = when (value?.trim()?.lowercase()?.replace(' ', '_')) {
            "schedule_block", "schedule", "add", "add_block", "plan", "create", "block" -> SCHEDULE_BLOCK
            "reschedule", "move", "update", "change", "move_block", "reschedule_block" -> RESCHEDULE
            "remove_block", "remove", "delete", "cancel", "delete_block" -> REMOVE_BLOCK
            "get_day_plan", "get", "show", "list", "view", "day_plan", "get_plan", "plan_for_day" -> GET_DAY_PLAN
            else -> null
        }
    }
}

/** ROUTINE_ASSISTANT: what manage_routine does. [holiday]: only with ROUTINE_HOLIDAYS. */
enum class RoutineAction(val wireName: String, val forModel: Boolean = true, val holiday: Boolean = false) {
    SHOW("show"), ADD_STEP("add_step"), CHANGE_STEP("change_step"), REMOVE_STEP("remove_step"), MARK_DONE("mark_done"),

    /** 1.35: fill in the regular steps and fix overlaps and idle time (shown first, not saved). */
    ORGANIZE("organize"),

    /** The Apply and Undo buttons under an organized routine; not offered to the model. */
    APPLY_ORGANIZE("apply_organize", forModel = false),
    UNDO_ORGANIZE("undo_organize", forModel = false),

    /** 1.38 (ROUTINE_HOLIDAYS): days off, when no schedule applies. */
    ADD_HOLIDAY("add_holiday", holiday = true),
    REMOVE_HOLIDAY("remove_holiday", holiday = true),
    SHOW_HOLIDAYS("show_holidays", holiday = true),
    ;

    companion object {
        fun fromWire(value: String?): RoutineAction? = when (value?.trim()?.lowercase()?.replace(' ', '_')?.replace('-', '_')) {
            "show", "get", "list", "view", "read", "show_routine", "get_routine" -> SHOW
            "add_step", "add", "create", "insert", "new", "add_to_routine" -> ADD_STEP
            "change_step", "change", "update", "move", "edit", "reschedule", "rename", "update_step", "move_step" -> CHANGE_STEP
            "remove_step", "remove", "delete", "drop", "delete_step" -> REMOVE_STEP
            "mark_done", "done", "complete", "check", "tick", "tick_off", "check_off", "finish" -> MARK_DONE
            "organize", "organise", "reorganize", "tidy", "fix", "fill", "fill_gaps", "complete_routine", "organize_routine", "fix_routine" -> ORGANIZE
            "apply_organize" -> APPLY_ORGANIZE
            "undo_organize" -> UNDO_ORGANIZE
            "add_holiday", "holiday", "mark_holiday", "set_holiday", "add_holidays", "day_off", "add_day_off", "vacation", "add_vacation" -> ADD_HOLIDAY
            "remove_holiday", "delete_holiday", "cancel_holiday", "unmark_holiday", "remove_holidays", "remove_day_off" -> REMOVE_HOLIDAY
            "show_holidays", "list_holidays", "holidays", "get_holidays", "show_holiday", "list_holiday" -> SHOW_HOLIDAYS
            else -> null
        }
    }
}

enum class DeviceSetting(val wireName: String, val displayName: String) {
    WIFI("wifi", "Wi-Fi"),
    BLUETOOTH("bluetooth", "Bluetooth"),
    FLASHLIGHT("flashlight", "Flashlight"),
    DND("dnd", "Do Not Disturb"),
    ;

    companion object {
        fun fromWire(value: String?): DeviceSetting? {
            val v = value?.trim()?.lowercase() ?: return null
            return when (v) {
                "wifi", "wi-fi", "wlan", "internet" -> WIFI
                "bluetooth", "bt" -> BLUETOOTH
                "flashlight", "torch", "flash", "light" -> FLASHLIGHT
                "dnd", "do_not_disturb", "do not disturb", "silent", "focus" -> DND
                else -> null
            }
        }
    }
}

enum class ToggleState {
    ON, OFF, TOGGLE;

    companion object {
        fun fromWire(value: String?): ToggleState = when (value?.trim()?.lowercase()) {
            "on", "true", "enable", "enabled", "1" -> ON
            "off", "false", "disable", "disabled", "0" -> OFF
            else -> TOGGLE
        }
    }
}

object ToolNames {
    const val SET_ALARM = "set_alarm"
    const val SET_TIMER = "set_timer"
    const val CREATE_REMINDER = "create_reminder"
    const val LAUNCH_APP = "launch_app"
    const val TOGGLE_SETTING = "toggle_setting"
    const val SORT_APPS = "sort_apps"
    const val GET_TODAY_AGENDA = "get_today_agenda"
    const val LIST_UNUSED_APPS = "list_unused_apps"
    const val FIND_LARGEST_FILES = "find_largest_files"
    const val QUERY_FILES_BY_ACTIVITY = "query_files_by_activity"
    const val MANAGE_TODO = "manage_todo"
    const val MANAGE_PLANNER = "manage_planner"
    const val SUMMARIZE_NOTIFICATIONS = "summarize_notifications"
    const val CONTACT_ACTION = "contact_action"
    const val GET_DEVICE_INFO = "get_device_info"
    const val MANAGE_MEMORY = "manage_memory"
    const val GET_SYSTEM_HEALTH = "get_system_health"
    const val GET_APP_DETAILS = "get_app_details"
    const val GET_MODEL_PERFORMANCE = "get_model_performance"
    const val PLAN_NEXT_STEP = "plan_next_step"
    const val PREPARE_WORK_MODE = "prepare_work_mode"

    // ROUTINE_ASSISTANT (1.34): declared to the model only in builds that have it.
    const val MANAGE_ROUTINE = "manage_routine"

    // AI_ACTIONS (1.24): quick commands only, never declared to the model.
    const val FIND_APP = "find_app"
    const val PIN_APP = "pin_app"
    const val ADD_APP_TO_FOLDER = "add_app_to_folder"
    const val CHANGE_LOOK = "change_look"
    const val OPEN_SETTINGS_SCREEN = "open_settings_screen"
}

/** AI_CORE: what get_system_health reads. */
enum class HealthTopic(val wireName: String, val label: String) {
    OVERVIEW("overview", "phone health"),
    CPU("cpu", "processor"),
    MEMORY("memory", "memory (RAM)"),
    BATTERY("battery", "battery"),
    THERMAL("thermal", "temperature"),
    STORAGE("storage", "storage"),
    NETWORK("network", "network"),
    CAPABILITIES("capabilities", "capabilities"),
    ;

    companion object {
        fun fromWire(value: String?): HealthTopic? = when (value?.trim()?.lowercase()) {
            null, "" -> null
            "overview", "health", "all", "general", "summary", "system" -> OVERVIEW
            "cpu", "processor", "chip", "performance" -> CPU
            "memory", "ram" -> MEMORY
            "battery", "power", "charging" -> BATTERY
            "thermal", "temperature", "heat", "hot", "temp" -> THERMAL
            "storage", "space", "disk", "apps_storage" -> STORAGE
            "network", "wifi", "wi-fi", "internet", "connection" -> NETWORK
            "capabilities", "features", "gaming", "hardware", "specs" -> CAPABILITIES
            else -> null
        }
    }
}

/** AI_CORE: what get_app_details returns. */
enum class AppAspect(val wireName: String) {
    DETAILS("details"),
    PERMISSIONS("permissions"),
    ;

    companion object {
        fun fromWire(value: String?): AppAspect = if (value?.trim()?.lowercase()?.startsWith("perm") == true) PERMISSIONS else DETAILS
    }
}
