package com.ailauncher.domain.ai

/** When an action asks before it runs. */
enum class Confirmation {
    /** Runs at once: it only reads, or it is what the user just asked for, shown and undoable. */
    NEVER,

    /** Shows a card with Confirm first. */
    ALWAYS,

    /**
     * Depends on the request or a setting: opening an app asks unless "Open apps without asking" is
     * on; saving a memory runs at once and forgetting one asks.
     */
    SETTING,
}

/**
 * One action the assistant can take: what it needs, whether it asks first, which permission or
 * access it depends on, how the result is checked and what the user is told when it fails.
 */
data class ActionSpec(
    val name: String,
    val parameters: List<String>,
    val confirmation: Confirmation,
    /** The permission or special access it needs; null when it needs none. */
    val permission: String?,
    /** How the result is checked before the card says it worked. */
    val verification: String,
    /** What the card says when it can't be done. */
    val onFailure: String,
    /** Declared to the model (false: quick commands and plans only, so the prompt stays the same). */
    val modelTool: Boolean,
)

/**
 * AI_ACTIONS (1.24): every action in one table. ChatAgent asks [autoRuns] whether a step runs at
 * once; the table is also what the README's action list and its tests are written from.
 */
object ActionRegistry {
    val ALL: List<ActionSpec> = listOf(
        ActionSpec(ToolNames.SET_ALARM, listOf("hour", "minute", "label?", "days?"), Confirmation.ALWAYS, null, "Android's next alarm (AI_CORE)", "No clock app can set alarms", true),
        ActionSpec(ToolNames.SET_TIMER, listOf("seconds", "label?"), Confirmation.ALWAYS, null, "The clock app accepted it", "No clock app can start timers", true),
        ActionSpec(ToolNames.CREATE_REMINDER, listOf("title", "timestampMillis"), Confirmation.ALWAYS, "Calendar (optional), exact alarms (optional)", "Saved in the calendar or the app", "Says when timing can't be exact", true),
        ActionSpec(ToolNames.LAUNCH_APP, listOf("appName"), Confirmation.SETTING, null, "The app or folder opened", "Did you mean … (the closest names)", true),
        ActionSpec(ToolNames.TOGGLE_SETTING, listOf("setting", "state"), Confirmation.ALWAYS, "Do Not Disturb access", "State read back (AI_CORE)", "Opens the Android panel instead", true),
        ActionSpec(ToolNames.SORT_APPS, emptyList(), Confirmation.ALWAYS, null, "Categorisation started", "Already organised", true),
        ActionSpec(ToolNames.GET_TODAY_AGENDA, emptyList(), Confirmation.NEVER, "Calendar (optional)", "Read only", "Says what couldn't be read", true),
        ActionSpec(ToolNames.GET_DEVICE_INFO, emptyList(), Confirmation.NEVER, null, "Read only", "Says what couldn't be read", true),
        ActionSpec(ToolNames.GET_SYSTEM_HEALTH, listOf("topic"), Confirmation.NEVER, null, "Read only", "Says what Android doesn't report", true),
        ActionSpec(ToolNames.GET_APP_DETAILS, listOf("appName", "aspect"), Confirmation.NEVER, "Usage access (optional)", "Read only", "Did you mean …", true),
        ActionSpec(ToolNames.GET_MODEL_PERFORMANCE, emptyList(), Confirmation.NEVER, null, "Read only", "No model yet", true),
        ActionSpec(ToolNames.MANAGE_MEMORY, listOf("action", "text?"), Confirmation.SETTING, null, "Saved memory read back", "Nothing to forget", true),
        ActionSpec(ToolNames.LIST_UNUSED_APPS, listOf("inactiveDays?"), Confirmation.NEVER, "Usage access", "Read only", "Asks for usage access", true),
        ActionSpec(ToolNames.FIND_LARGEST_FILES, listOf("limit", "fileType"), Confirmation.NEVER, "Files (all files or a picked folder)", "Read only", "Asks for file access", true),
        ActionSpec(ToolNames.QUERY_FILES_BY_ACTIVITY, listOf("filterMode", "dates", "fileType"), Confirmation.NEVER, "Files (all files or a picked folder)", "Read only", "Asks for file access", true),
        ActionSpec(ToolNames.MANAGE_TODO, listOf("action", "title?", "list?", "priority?", "due?"), Confirmation.ALWAYS, null, "Saved to-do read back", "No such to-do", true),
        ActionSpec(ToolNames.MANAGE_PLANNER, listOf("action", "date?", "start?", "duration?", "title?"), Confirmation.ALWAYS, null, "Saved block read back", "Overlaps are reported", true),
        ActionSpec(ToolNames.SUMMARIZE_NOTIFICATIONS, listOf("appName?"), Confirmation.NEVER, "Notification access (opt-in)", "Read only", "Asks for notification access", true),
        ActionSpec(ToolNames.CONTACT_ACTION, listOf("action", "contactName", "message?"), Confirmation.ALWAYS, "Contacts", "Dialer or messaging app opened", "No such contact", true),
        ActionSpec(ToolNames.MANAGE_ROUTINE, listOf("action", "days?", "title?", "startTime?", "durationMinutes?", "newTitle?", "wakeTime?", "bedTime?", "date?"), Confirmation.SETTING, null, "Saved routine read back; organize shows the result before saving; holidays read back", "No such step / day clash / which schedule? / when does the day start and end? / which day is the holiday?", true),
        ActionSpec(ToolNames.PLAN_NEXT_STEP, emptyList(), Confirmation.NEVER, null, "Read only", "Nothing planned", false),
        ActionSpec(ToolNames.PREPARE_WORK_MODE, emptyList(), Confirmation.NEVER, null, "Read only", "Nothing for work", false),
        ActionSpec(ToolNames.FIND_APP, listOf("query"), Confirmation.NEVER, null, "Read only", "No app matches, closest names", false),
        ActionSpec(ToolNames.PIN_APP, listOf("appName", "pin"), Confirmation.NEVER, null, "The dock read back", "Dock full / which app?", false),
        ActionSpec(ToolNames.ADD_APP_TO_FOLDER, listOf("appName", "folderName"), Confirmation.NEVER, null, "The folder read back", "Smart folder / which app?", false),
        ActionSpec(ToolNames.CHANGE_LOOK, listOf("option", "value"), Confirmation.NEVER, null, "Settings read back, with Undo", "Value out of range / not in this version", false),
        ActionSpec(ToolNames.OPEN_SETTINGS_SCREEN, listOf("screen"), Confirmation.NEVER, null, "Android opened the screen", "This phone has no such screen", false),
    )

    private val byName = ALL.associateBy { it.name }

    fun spec(name: String): ActionSpec? = byName[name]

    /**
     * Whether [command] runs without a Confirm tap: reading tools, saving a memory (what the user
     * just asked for, shown on the card and easy to undo), opening an app when the user allowed
     * it, and the AI_ACTIONS launcher actions (asked for in so many words, checked, undoable).
     */
    fun autoRuns(command: ToolCommand, openAppsWithoutAsking: Boolean): Boolean {
        if (command.isReadOnly) return true
        return when (spec(command.toolName)?.confirmation) {
            Confirmation.NEVER -> true
            Confirmation.SETTING -> when (command) {
                is ToolCommand.LaunchApp -> openAppsWithoutAsking
                is ToolCommand.ManageMemory -> command.action == MemoryAction.SAVE
                // Ticking a step off is what the user just said they did, and is unticked in one tap.
                // Apply and Undo are the buttons under an organized routine the user has just seen.
                is ToolCommand.ManageRoutine -> command.action == RoutineAction.MARK_DONE ||
                    command.action == RoutineAction.APPLY_ORGANIZE || command.action == RoutineAction.UNDO_ORGANIZE
                else -> false
            }
            Confirmation.ALWAYS, null -> false
        }
    }
}
