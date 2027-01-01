package com.ailauncher.domain.ai

import com.ailauncher.domain.model.ContactActionType
import com.ailauncher.domain.model.FileActivityMode
import com.ailauncher.domain.model.FileTypeFilter
import com.ailauncher.domain.model.TodoItem
import com.ailauncher.domain.model.TodoPriority
import java.time.ZonedDateTime
import java.util.Locale

/**
 * Deterministic fast path for the most common launcher commands ("open spotify", "timer 5 min",
 * "alarm at 7am", "flashlight on"). They execute instantly, work before the model is downloaded
 * and never wake the LLM; anything else falls through to Qwen3.
 */
class QuickCommandParser(
    /**
     * The BETTER_ANSWERS commands: "battery level", "phone specs", "how much storage do I have" →
     * get_device_info, and "when am I free tomorrow?" → that day's plan with its free slots.
     */
    private val betterAnswers: Boolean = false,
    /** ASSISTANT_MEMORY: "remember (that) …", "what do you remember?", "forget …". */
    private val memory: Boolean = false,
    /**
     * AI_CORE: "why is my phone hot?", "what's draining my battery?", "why is the AI slow?" → the
     * troubleshooting tools, whose readings the model then explains.
     */
    private val troubleshooting: Boolean = false,
    /**
     * DAILY_ASSISTANT: "what should I do next?" → plan_next_step, "prepare work mode" →
     * prepare_work_mode, and more ways of saying the phone is slow for the health check.
     */
    private val dailyAssistant: Boolean = false,
    /**
     * ROUTINE_ASSISTANT: messages about the Daily routine ("add gym at 7 to my routine") →
     * manage_routine; they are never read as any other quick command.
     */
    private val routine: Boolean = false,
    /**
     * ROUTINE_HOLIDAYS (1.38, with [routine]): "tomorrow is a holiday", "I'm on leave from 24 to
     * 28 Dec", "remove Friday's holiday", "show my holidays" → manage_routine's holiday actions.
     */
    private val holidays: Boolean = false,
    private val now: () -> ZonedDateTime = { ZonedDateTime.now() },
) {
    private val routines = RoutineCommandParser { now().toLocalDate() }
    private val holidayPhrases = HolidayPhrases { now().toLocalDate() }

    /** ROUTINE_HOLIDAYS: the holiday request in [input], or null. */
    private fun holiday(input: String): ToolCommand.ManageRoutine? = if (routine && holidays) holidayPhrases.parse(input) else null

    /** ROUTINE_ASSISTANT: whether [input] is about the Daily routine (then only [routineSteps] reads it). */
    fun isRoutine(input: String): Boolean = routine && (routines.mentionsRoutine(clean(input)) || holiday(clean(input)) != null)

    /** ROUTINE_ASSISTANT: the routine steps [input] asks for (one or more), or null for the model. */
    fun routineSteps(input: String): List<ToolCommand>? =
        if (routine) holiday(clean(input))?.let(::listOf) ?: routines.parse(clean(input)) else null

    /**
     * ROUTINE_ASSISTANT (1.35): [input] as the answer to the routine's last question (the day's
     * times for [pending], or "apply it" after a preview), or null.
     */
    fun routineReply(input: String, pending: ToolCommand.ManageRoutine, askedForTimes: Boolean): ToolCommand? =
        if (routine) routines.reply(clean(input), pending, askedForTimes) else null

    /**
     * ROUTINE_ASSISTANT (1.36): [input] as a follow-up to the routine request [last] that names
     * other days only ("what about weekends?", "same for Saturday"), or null.
     */
    fun routineFollowUp(input: String, last: ToolCommand.ManageRoutine): ToolCommand? =
        if (routine) routines.followUp(clean(input), last) else null

    fun parse(input: String): ToolCommand? {
        val text = clean(input).lowercase(Locale.ROOT)
        if (text.isEmpty() || text.length > MAX_LENGTH) return null
        // Same cleanup without lower-casing, for groups whose case matters (messages, task titles).
        val original = clean(input)
        // Longer inputs are only quick commands when they are clearly a message or a task.
        if (memory) memoryCommand(text, original)?.let { return it }
        holiday(original)?.let { return it }
        if (routine && routines.mentionsRoutine(original)) return routines.parse(original)?.singleOrNull()
        if (text.length > SHORT_LENGTH) return parseDictated(original) ?: troubleshootQuestion(text) ?: deviceQuestion(text) ?: scheduleQuestion(text)

        ORGANIZE.matchEntire(text)?.let { return ToolCommand.SortApps }
        AGENDA.matchEntire(text)?.let { return ToolCommand.GetTodayAgenda }
        if (dailyAssistant) {
            // Before OPEN, which would take "start work mode" for an app called "work mode".
            if (NEXT_STEP.matches(text)) return ToolCommand.PlanNextStep
            if (WORK_MODE.matches(text)) return ToolCommand.PrepareWorkMode
        }
        troubleshootQuestion(text)?.let { return it }
        if (betterAnswers) DEVICE_INFO.matchEntire(text)?.let { return ToolCommand.GetDeviceInfo }

        TOGGLE.matchEntire(text)?.let { m ->
            val setting = DeviceSetting.fromWire(m.groupValues[3]) ?: return@let
            val state = m.groupValues[1].ifEmpty { m.groupValues[4] }
            return ToolCommand.ToggleSetting(setting, ToggleState.fromWire(state))
        }
        TOGGLE_SUFFIX.matchEntire(text)?.let { m ->
            val setting = DeviceSetting.fromWire(m.groupValues[1]) ?: return@let
            return ToolCommand.ToggleSetting(setting, ToggleState.fromWire(m.groupValues[2]))
        }

        TIMER.matchEntire(text)?.let { m ->
            val seconds = toSeconds(m.groupValues[1].toDouble(), m.groupValues[2]) ?: return@let
            if (seconds in 1..86_400) return ToolCommand.SetTimer(seconds, null)
        }
        TIMER_SUFFIX.matchEntire(text)?.let { m ->
            val seconds = toSeconds(m.groupValues[1].toDouble(), m.groupValues[2]) ?: return@let
            if (seconds in 1..86_400) return ToolCommand.SetTimer(seconds, null)
        }

        ALARM.matchEntire(text)?.let { m ->
            val time = clock(m.groupValues[1], m.groupValues[2], m.groupValues[3]) ?: return@let
            return ToolCommand.SetAlarm(time.first, time.second, null, emptyList())
        }

        REMIND_IN.matchEntire(text)?.let { m ->
            val amount = m.groupValues[1].toDouble()
            val seconds = toSeconds(amount, m.groupValues[2]) ?: return@let
            val title = m.groupValues[4].trim().replaceFirstChar { it.titlecase(Locale.getDefault()) }
            val at = now().plusSeconds(seconds.toLong()).toInstant().toEpochMilli()
            return ToolCommand.CreateReminder(title, at)
        }

        parseLauncherTools(text, original)?.let { return it }

        OPEN.matchEntire(text)?.let { m ->
            val name = m.groupValues[2].removePrefix("the ").removePrefix("my ").removeSuffix(" app").trim()
            if (name.isNotEmpty() && name !in NOT_APPS) return ToolCommand.LaunchApp(name)
        }
        return null
    }

    /** To-dos, planner, storage insights, notifications and contacts. */
    private fun parseLauncherTools(text: String, original: String): ToolCommand? {
        val today = now().toLocalDate()

        UNUSED_APPS.firstNotNullOfOrNull { it.matchEntire(text) }?.let { m ->
            val days = m.groupValues.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..3650 }
            return ToolCommand.ListUnusedApps(days)
        }
        LARGEST_FILES.matchEntire(text)?.let { m ->
            val limit = m.groupValues[1].toIntOrNull()?.coerceIn(1, 50) ?: 15
            return ToolCommand.FindLargestFiles(limit, FileTypeFilter.fromWire(m.groupValues[3]) ?: FileTypeFilter.ALL)
        }
        if (STORAGE_HOG.matches(text)) return ToolCommand.FindLargestFiles(15, FileTypeFilter.ALL)
        STALE_FILES.matchEntire(text)?.let { m ->
            val days = m.groupValues[2].toIntOrNull()?.takeIf { it in 1..3650 }
            return ToolCommand.QueryFilesByActivity(FileActivityMode.UNUSED_SINCE, days, null, null, fileType(m.groupValues[1]))
        }
        (DOWNLOADED.matchEntire(text) ?: DOWNLOADED_QUESTION.matchEntire(text))?.let { m ->
            val span = DateRangeParser.parse(m.groupValues[2], today) ?: return@let
            val end = if (span.endInclusive.isAfter(today)) today else span.endInclusive
            return ToolCommand.QueryFilesByActivity(FileActivityMode.DOWNLOADED, null, span.start, end, fileType(m.groupValues[1]))
        }

        if (TODO_LIST.matches(text)) return ToolCommand.ManageTodo(TodoAction.LIST)
        NAMED_LIST.matchEntire(text)?.let { m ->
            val name = m.groupValues[1]
            if (name !in NOT_LISTS) return ToolCommand.ManageTodo(TodoAction.LIST, listName = name.replaceFirstChar { it.titlecase(Locale.getDefault()) })
        }
        parseTodo(original)?.let { return it }

        DAY_PLAN.matchEntire(text)?.let { m ->
            val day = m.groupValues[1].ifBlank { "today" }
            val date = DateRangeParser.parseDay(day, today, preferFuture = true) ?: return@let
            return ToolCommand.ManagePlanner(PlannerAction.GET_DAY_PLAN, date)
        }
        if (betterAnswers) {
            FREE_TIME.matchEntire(text)?.let { m ->
                val day = m.groupValues[1].ifBlank { "today" }
                val date = DateRangeParser.parseDay(day, today, preferFuture = true) ?: return@let
                return ToolCommand.ManagePlanner(PlannerAction.GET_DAY_PLAN, date)
            }
        }

        NOTIFICATIONS.matchEntire(text)?.let { m ->
            return ToolCommand.SummarizeNotifications(m.groupValues[1].trim().takeIf { it.isNotEmpty() })
        }
        if (WHAT_DID_I_MISS.matches(text)) return ToolCommand.SummarizeNotifications(null)

        parseMessage(original)?.let { return it }
        CALL.matchEntire(original)?.let { m ->
            var name = m.groupValues[1].trim()
            val viaWhatsApp = name.endsWith(" on whatsapp", ignoreCase = true)
            name = name.removeSuffix(" on whatsapp").removeSuffix(" on WhatsApp").removeSuffix(" on Whatsapp")
                .replace(Regex("^my\\s+", RegexOption.IGNORE_CASE), "").trim()
            if (name.isNotEmpty() && !NOT_CONTACT.containsMatchIn(name.lowercase(Locale.ROOT))) {
                return ToolCommand.ContactAction(if (viaWhatsApp) ContactActionType.WHATSAPP else ContactActionType.CALL, name, null)
            }
        }
        return deviceQuestion(text) ?: scheduleQuestion(text)
    }

    /**
     * "Do I have any meetings tomorrow?", "what do I have on Friday?", "am I busy this afternoon?":
     * that day's plan with its free slots, or today's agenda. Replaying the real model showed the
     * BETTER_ANSWERS prompt often only promising to look ("I'll check your schedule"). Requests that
     * change the calendar stay with the model.
     */
    private fun scheduleQuestion(text: String): ToolCommand? {
        if (!betterAnswers || !SCHEDULE_QUESTION.containsMatchIn(text) || SCHEDULE_CHANGE.containsMatchIn(text)) return null
        val today = now().toLocalDate()
        val date = DAY_WORD.find(text)?.let { DateRangeParser.parseDay(it.value, today, preferFuture = true) } ?: today
        return if (date == today && !FREE_OR_BUSY.containsMatchIn(text)) {
            ToolCommand.GetTodayAgenda
        } else {
            ToolCommand.ManagePlanner(PlannerAction.GET_DAY_PLAN, date)
        }
    }

    /** "Remember that my car is on level 3", "what do you remember about me?", "forget my car". */
    private fun memoryCommand(text: String, original: String): ToolCommand? {
        if (MEMORY_LIST.matches(text)) return ToolCommand.ManageMemory(MemoryAction.LIST)
        MEMORY_SAVE.matchEntire(original)?.let { m ->
            val fact = m.groupValues[1].trim()
            // "Remember to buy milk" is a reminder or a to-do, not a fact; questions aren't facts either.
            if (fact.isNotEmpty() && !fact.startsWith("to ", ignoreCase = true) && !fact.endsWith("?")) {
                return ToolCommand.ManageMemory(MemoryAction.SAVE, fact)
            }
        }
        MEMORY_SAVE_AFTER.matchEntire(original)?.let { m ->
            val fact = m.groupValues[1].trim().trimEnd(',', ' ').replace(FACT_PREAMBLE, "")
            if (fact.isNotEmpty() && !fact.endsWith("?") && !ASKS_IF_REMEMBERED.containsMatchIn(fact)) {
                return ToolCommand.ManageMemory(MemoryAction.SAVE, fact)
            }
        }
        MEMORY_FORGET.matchEntire(original)?.let { m ->
            val what = m.groupValues[1].trim()
            // "Forget it" / "forget that" means "never mind".
            if (what.lowercase(Locale.ROOT) !in NOT_A_MEMORY) return ToolCommand.ManageMemory(MemoryAction.FORGET, what)
        }
        return null
    }

    /**
     * A question about this phone's hardware ("which LLM can my phone run?", "is my battery running
     * low?", "does my phone have enough RAM for games?"). It reads the phone's details first; the
     * model then answers the question with them (read-only results are fed back), instead of
     * deciding by itself whether to look, which a 1.7B model often doesn't.
     */
    private fun deviceQuestion(text: String): ToolCommand? = ToolCommand.GetDeviceInfo.takeIf {
        betterAnswers && DEVICE_SUBJECT.containsMatchIn(text) && DEVICE_TOPIC.containsMatchIn(text) && !DEVICE_TASK.containsMatchIn(text)
    }

    /**
     * AI_CORE: a troubleshooting question about the phone or the assistant. Each pattern names
     * the phone (or a part of it), so "is it hot outside?" stays a general question, and requests
     * to do something (set an alarm, send a text) stay with their own tools.
     */
    private fun troubleshootQuestion(text: String): ToolCommand? {
        if (!troubleshooting) return null
        appQuestion(text)?.let { return it }
        if (TROUBLE_TASK.containsMatchIn(text)) return null
        val phone = PHONE_WORD.containsMatchIn(text)
        return when {
            MODEL_SPEED.containsMatchIn(text) -> ToolCommand.GetModelPerformance
            THERMAL_ALWAYS.containsMatchIn(text) || (phone && THERMAL_WORD.containsMatchIn(text)) -> ToolCommand.GetSystemHealth(HealthTopic.THERMAL)
            BATTERY_TROUBLE.containsMatchIn(text) -> ToolCommand.GetSystemHealth(HealthTopic.BATTERY)
            STORAGE_TROUBLE.containsMatchIn(text) -> ToolCommand.GetSystemHealth(HealthTopic.STORAGE)
            MEMORY_TROUBLE.containsMatchIn(text) -> ToolCommand.GetSystemHealth(HealthTopic.MEMORY)
            NETWORK_TROUBLE.containsMatchIn(text) -> ToolCommand.GetSystemHealth(HealthTopic.NETWORK)
            CPU_TROUBLE.containsMatchIn(text) -> ToolCommand.GetSystemHealth(HealthTopic.CPU)
            phone && CAPABILITY.containsMatchIn(text) -> ToolCommand.GetSystemHealth(HealthTopic.CAPABILITIES)
            OVERVIEW.containsMatchIn(text) -> ToolCommand.GetSystemHealth(HealthTopic.OVERVIEW)
            dailyAssistant && SLOW_PHONE.containsMatchIn(text) -> ToolCommand.GetSystemHealth(HealthTopic.OVERVIEW)
            else -> null
        }
    }

    /**
     * AI_CORE: "is Instagram allowed to use my camera?", "what permissions does WhatsApp have?",
     * "how much space does Spotify take up?". Replaying the real model showed it answering these
     * from general knowledge (often wrongly) instead of reading the phone.
     */
    private fun appQuestion(text: String): ToolCommand? {
        APP_PERMISSION.firstNotNullOfOrNull { it.matchEntire(text) }?.let { m ->
            appName(m.groupValues[1])?.let { return ToolCommand.GetAppDetails(it, AppAspect.PERMISSIONS) }
        }
        APP_DETAILS.firstNotNullOfOrNull { it.matchEntire(text) }?.let { m ->
            appName(m.groupValues[1])?.let { return ToolCommand.GetAppDetails(it, AppAspect.DETAILS) }
        }
        return null
    }

    private fun appName(raw: String): String? = raw.trim()
        .removePrefix("the ").removePrefix("my ").removeSuffix(" app").removeSuffix(" on my phone").trim()
        .takeIf { it.isNotEmpty() && it !in NOT_AN_APP && !PHONE_WORD.containsMatchIn(it) }

    /** Commands that can legitimately be long: a message to send or a task to add. */
    private fun parseDictated(original: String): ToolCommand? = parseMessage(original) ?: parseTodo(original)

    private fun parseTodo(original: String): ToolCommand? {
        TODO_ADD_TO_LIST.matchEntire(original)?.let { m ->
            val title = m.groupValues[1].trim().trim('"', '\'')
            val list = m.groupValues[2].trim()
            if (title.isNotEmpty() && title.length <= MAX_TITLE && list.lowercase(Locale.ROOT) !in NOT_LISTS) {
                val listName = if (GENERIC_LIST.matches(list.lowercase(Locale.ROOT))) TodoItem.DEFAULT_LIST else list.replaceFirstChar { it.titlecase(Locale.getDefault()) }
                return ToolCommand.ManageTodo(TodoAction.ADD, title.replaceFirstChar { it.titlecase(Locale.getDefault()) }, listName, TodoPriority.MEDIUM)
            }
        }
        TODO_ADD.matchEntire(original)?.let { m ->
            val title = m.groupValues[1].trim().trim('"', '\'')
            if (title.isNotEmpty() && title.length <= MAX_TITLE && !GENERIC_LIST.matches(title.lowercase(Locale.ROOT)) && title.lowercase(Locale.ROOT) != "list") {
                return ToolCommand.ManageTodo(TodoAction.ADD, title.replaceFirstChar { it.titlecase(Locale.getDefault()) }, TodoItem.DEFAULT_LIST, TodoPriority.MEDIUM)
            }
        }
        return null
    }

    private fun parseMessage(original: String): ToolCommand? {
        val m = MESSAGE.matchEntire(original) ?: return null
        val action = if (m.groupValues[1].equals("whatsapp", ignoreCase = true)) ContactActionType.WHATSAPP else ContactActionType.SMS
        val name = m.groupValues[2].trim().replace(Regex("^my\\s+", RegexOption.IGNORE_CASE), "")
        val message = m.groupValues[3].trim()
        return if (name.isNotEmpty() && name.length <= 40 && message.isNotEmpty()) ToolCommand.ContactAction(action, name, message) else null
    }

    private fun fileType(word: String): FileTypeFilter = FileTypeFilter.fromWire(word) ?: FileTypeFilter.ALL

    private fun clean(input: String) = input.trim()
        .replace("a.m.", "am").replace("p.m.", "pm").replace("A.M.", "AM").replace("P.M.", "PM")
        .removeSuffix(".").removeSuffix("!").removeSuffix("please").removeSuffix("Please").trim()
        .replace(Regex("^(please|hey)\\s+", RegexOption.IGNORE_CASE), "")
        .trim()

    private fun toSeconds(amount: Double, unit: String): Int? = when {
        unit.startsWith("h") -> (amount * 3600).toInt()
        unit.startsWith("m") -> (amount * 60).toInt()
        unit.startsWith("s") -> amount.toInt()
        else -> null
    }

    private fun clock(hourText: String, minuteText: String, meridiem: String): Pair<Int, Int>? {
        var hour = hourText.toIntOrNull() ?: return null
        val minute = minuteText.ifEmpty { "0" }.toIntOrNull() ?: return null
        when (meridiem.replace(".", "")) {
            "pm" -> if (hour < 12) hour += 12
            "am" -> if (hour == 12) hour = 0
        }
        return if (hour in 0..23 && minute in 0..59) hour to minute else null
    }

    private companion object {
        val ORGANIZE = Regex("""^(organi[sz]e|sort|categori[sz]e|tidy( up)?|clean up)\s+(all\s+)?(my\s+)?(apps|app drawer|home screen)$""")
        val AGENDA = Regex("""^(summari[sz]e my day|what'?s (on )?my (day|schedule|agenda)( today)?|my (day|schedule|agenda)( today)?|what do i have today)\??$""")
        /**
         * DAILY_ASSISTANT. Only explicit forms: a bare "what now?" or "what should I do?" usually
         * follows the conversation (a recipe, a problem), so those stay with the model.
         */
        val NEXT_STEP = Regex(
            """^(?:so\s+|ok(?:ay)?\s+|and\s+)?(?:""" +
                """what\s+(?:should|shall|can|do)\s+i\s+do\s+(?:next|first(?:\s+today)?|today)""" +
                """|what\s+(?:should|shall)\s+i\s+(?:work\s+on|focus\s+on|start\s+with)(?:\s+(?:next|now|today|first))?""" +
                """|what(?:'s|\s+is)\s+next\s+(?:for\s+me|today|on\s+my\s+(?:list|day|schedule))""" +
                """|what(?:'s|\s+is)\s+my\s+next\s+(?:task|step|thing|move)""" +
                """|(?:plan|suggest|pick)\s+my\s+next\s+(?:step|task|move)""" +
                """|what\s+to\s+do\s+next""" +
                """)\??$""",
        )
        val WORK_MODE = Regex(
            """^(?:""" +
                """(?:prepare|prep|start|enter|begin|turn\s+on|switch\s+(?:on|to)|enable|activate|set\s+up|go\s+into|put\s+me\s+in(?:to)?)\s+(?:the\s+|my\s+)?work\s*mode(?:\s+(?:on|now))?""" +
                """|work\s*mode(?:\s+(?:on|please|now))?""" +
                """|(?:get|getting)\s+(?:me\s+)?ready\s+for\s+work|prepare\s+(?:me\s+)?for\s+work""" +
                """|start\s+(?:my\s+)?work\s*day|i'?m\s+starting\s+(?:work|my\s+work\s*day)|(?:time\s+to|let'?s)\s+(?:start\s+)?work(?:ing)?""" +
                """)$""",
        )
        val DEVICE_INFO = Regex(
            """^(?:(?:what are|show|tell me)\s+)?(?:my\s+|this\s+)?(?:phone|device|system|mobile)\s+(?:specs|specifications|info|information|details)\??$""" +
                """|^(?:what(?:'s| is)\s+my\s+)?battery(?:\s+(?:level|status|percentage|health))?\??$""" +
                """|^how much (?:battery|charge)(?:\s+(?:do i have|is)?\s*left)?\??$""" +
                """|^how much (?:free\s+)?(?:storage|space|ram|memory)(?:\s+(?:do i have|is (?:left|free)|is there))?\??$""",
        )
        val TOGGLE = Regex("""^(?:turn|switch|toggle)\s+(on|off)?\s*(the\s+)?(flashlight|torch|wi-?fi|bluetooth|dnd|do not disturb)\s*(on|off)?$""")
        val TOGGLE_SUFFIX = Regex("""^(flashlight|torch|wi-?fi|bluetooth|dnd|do not disturb)\s+(on|off)$""")
        val TIMER = Regex("""^(?:set\s+)?(?:a\s+)?timer\s+(?:for\s+)?(\d+(?:\.\d+)?)\s*(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h)$""")
        val TIMER_SUFFIX = Regex("""^(?:set\s+)?(?:a\s+)?(\d+(?:\.\d+)?)\s*(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h)\s+timer$""")
        val ALARM = Regex("""^(?:set\s+)?(?:an?\s+)?(?:alarm|wake me up|wake me)\s+(?:for|at)\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?$""")
        val REMIND_IN = Regex("""^remind me in\s+(\d+(?:\.\d+)?)\s*(minutes?|mins?|m|hours?|hrs?|h|seconds?|secs?|s)\s+(to\s+|about\s+)?(.+)$""")
        val OPEN = Regex("""^(open|launch|start|run)\s+(.+)$""")
        val NOT_APPS = setOf("a timer", "an alarm", "the timer", "the alarm", "settings for")

        const val MAX_LENGTH = 240
        const val SHORT_LENGTH = 80
        const val MAX_TITLE = 160
        private const val DAYS = """(?:\s+(?:for|in|over|from|since)\s+(?:the\s+)?(?:last\s+|past\s+)?(\d+)\s+days?)?"""
        val UNUSED_APPS = listOf(
            Regex("""^(?:show|list|find|which|what)?\s*(?:are\s+)?(?:me\s+)?(?:my\s+)?(?:unused|inactive)\s+apps$DAYS\??$"""),
            Regex("""^(?:show\s+|list\s+|find\s+|which\s+)?(?:me\s+)?apps\s+(?:i\s+)?(?:haven'?t|have\s+not|didn'?t|never|not|don'?t)\s+(?:been\s+)?(?:use|used|open|opened)$DAYS\??$"""),
        )
        val LARGEST_FILES = Regex(
            """^(?:show|find|list|what\s+are)?\s*(?:me\s+)?(?:my\s+)?(?:the\s+)?(?:(\d+)\s+)?(biggest|largest|large|huge|heaviest)\s+""" +
                """(files?|videos?|photos?|images?|pictures?|documents?|pdfs?|archives?|zips?|audio|songs?|music|recordings?)""" +
                """(?:\s+(?:on\s+(?:my\s+)?(?:phone|storage)|taking\s+(?:up\s+)?space))?\??$""",
        )
        val STORAGE_HOG = Regex("""^what'?s?\s+(?:is\s+)?(?:taking\s+up|using|eating|filling)\s+(?:all\s+)?(?:my\s+)?(?:space|storage)( on my phone)?\??$""")
        val STALE_FILES = Regex(
            """^(?:show|find|list)?\s*(?:me\s+)?(?:my\s+)?(?:old|stale|unused|forgotten)\s+(files|videos|photos|documents|downloads|pdfs)""" +
                """(?:\s+(?:older\s+than|not\s+(?:used|opened|touched)\s+(?:in|for))\s+(\d+)\s+days?)?\??$""",
        )
        val DOWNLOADED = Regex("""^(?:show\s+|list\s+|find\s+)?(?:me\s+)?(?:my\s+)?(?:the\s+)?(files|pdfs|videos|photos|documents|stuff|things)?\s*(?:i\s+)?downloaded\s+(.+?)\??$""")
        val TODO_ADD_TO_LIST = Regex("""^add\s+(.+?)\s+to\s+(?:my\s+|the\s+)?(.+?)\s+list$""", RegexOption.IGNORE_CASE)
        val TODO_ADD = Regex("""^(?:add\s+(?:a\s+)?(?:to-?do|task)|new\s+(?:to-?do|task)|to-?do|task)\s*[:\-]?\s+(.+)$""", RegexOption.IGNORE_CASE)
        val GENERIC_LIST = Regex("""^(to-?do|todos?|tasks?|task|my)$""")
        val TODO_LIST = Regex(
            """^(?:(?:show|list|open|view|see|check)\s+)?(?:me\s+)?(?:my\s+)?(?:to-?dos?|tasks|to-?do\s+list|task\s+list)\??$|""" +
                """^what'?s?\s+(?:is\s+)?on\s+my\s+(?:to-?do|task)\s+list\??$|^what\s+do\s+i\s+(?:still\s+)?(?:need|have)\s+to\s+do\??$""",
        )
        val NAMED_LIST = Regex("""^(?:show|open|view|see|check)\s+(?:me\s+)?(?:my\s+)?([a-z]+)\s+list$""")
        val NOT_LISTS = setOf("to", "my", "the", "play", "contact", "contacts", "favorites", "favourites", "block", "black", "white", "guest", "mailing", "email")
        val MEMORY_SAVE = Regex("""^(?:(?:remember|keep in mind|don'?t forget)(?:\s+that)?|note\s+that)[:,]?\s+(.+)$""", RegexOption.IGNORE_CASE)
        /** "<fact>, remember that", "<fact>. Make a note of it.", "<fact>. Save that." */
        val MEMORY_SAVE_AFTER = Regex(
            """^(.+?)[,.!]?\s+(?:please\s+)?(?:(?:remember|keep in mind|don'?t forget|save|make a note of)\s+(?:that|this|it)|""" +
                """(?:keep|note|write) (?:that|this|it) (?:in mind|down))(?:\s+for later)?[.!]?$""",
            RegexOption.IGNORE_CASE,
        )

        /** "FYI", "just so you know": not part of the fact. */
        val FACT_PREAMBLE = Regex("""^(?:fyi|btw|by the way|just so you know|for your information|for the record)[,:]?\s+""", RegexOption.IGNORE_CASE)
        val ASKS_IF_REMEMBERED = Regex("""^(?:do|did|can|could|will|would|don't|didn't)\s+you\b""", RegexOption.IGNORE_CASE)
        val MEMORY_LIST = Regex(
            """^(?:what do you (?:remember|know)(?: about me)?|what have you remembered|what did i ask you to remember|""" +
                """(?:show|list)(?: me)?(?: my| your)? memories|my memories)\??$""",
        )
        val MEMORY_FORGET = Regex("""^forget(?:\s+(?:that|about))?\s+(.+)$""", RegexOption.IGNORE_CASE)
        val NOT_A_MEMORY = setOf("it", "that", "this", "about it", "it then", "that then", "everything i said", "what i said")

        /** This phone, or one of its parts ("my battery"). Used with [DEVICE_TOPIC]. */
        val DEVICE_SUBJECT = Regex(
            """\b(?:my|this)\s+(?:phone|device|mobile|smartphone|handset)\b|\bmy\s+(?:battery|ram|memory|storage|processor|cpu|gpu|chip(?:set)?|specs?|specifications)\b|\b(?:device|phone)\s+(?:specs?|specifications)\b""",
        )

        /** What [deviceQuestion] can answer: hardware, its status, and which models or apps it can run. */
        val DEVICE_TOPIC = Regex(
            """\b(?:battery|ram|memory|storage|space left|free space|processor|cpu|gpu|chip(?:set)?|specs?|specifications|android version|llms?|ai models?|models?|run|handle|powerful|fast enough|enough)\b""",
        )

        /** Things to do with the phone's contents or settings: left to the model and the other tools. */
        val DEVICE_TASK = Regex(
            """\b(?:free up|clean|clear|delete|remove|largest|biggest|files?|photos?|pictures?|videos?|music|downloads?|apps?|wallpaper|ringtone|call|text|message|remind(?:er)?|alarm|timer|open|launch|turn|switch|toggle|wi-?fi|bluetooth|flashlight|torch|back ?up|reset|root|unlock)\b""",
        )

        // ---- AI_CORE troubleshooting questions ([troubleshootQuestion])
        private const val PHONE = """(?:phone|device|mobile|smartphone|handset)"""
        val PHONE_WORD = Regex("""\b$PHONE\b""")
        val TROUBLE_TASK = Regex("""\b(?:remind(?:er)?|alarm|timer|text|message|call|open|launch|turn|switch|toggle|delete|uninstall|write|email|remember|forget)\b""")
        val MODEL_SPEED = Regex(
            """\bwhy\s+(?:is|are)\s+(?:the\s+|your\s+|my\s+)?(?:ai|assistant|model|llm|aura|replies|answers|responses)\b.*\b(?:slow|laggy|taking)\b""" +
                """|\bhow\s+fast\s+(?:is|are)\s+(?:the\s+|your\s+|my\s+)?(?:ai|assistant|model|llm|aura|replies)\b""" +
                """|\b(?:ai|model|llm|inference)\s+(?:speed|performance)\b|\btokens?\s+(?:per|a)\s+second\b""" +
                """|\bwhy\s+(?:are|do)\s+you\s+(?:so\s+)?(?:slow|take\s+so\s+long)\b""" +
                """|\b(?:your|the\s+ai'?s?|the\s+assistant'?s?)\s+(?:answers?|replies|reply|responses?)\s+(?:take|takes|are|is)\s+(?:so\s+|too\s+)?(?:forever|long|slow|ages)\b""" +
                """|\byou(?:'re|\s+are)\s+(?:so\s+|really\s+|too\s+)?slow\b|\byou\s+take\s+(?:forever|ages|so\s+long)\b""",
        )
        val THERMAL_ALWAYS = Regex(
            """\b(?:overheat\w*|throttl\w*)\b|\b(?:cpu|processor|battery|chip)\s+(?:temp|temperature|heat)\b""" +
                """|\b(?:warm|hot|heats?\s+up)\b.*\bcharg\w*|\bcharg\w*\b.*\b(?:warm|hot|heats?\s+up)\b""",
        )
        val THERMAL_WORD = Regex("""\b(?:hot|warm|heat(?:s|ing)?\s+up|temperature)\b""")
        val BATTERY_TROUBLE = Regex(
            """\bbattery\b.*\b(?:drain\w*|dies|dying|life|lasts?|lasting|runs?\s+out|running\s+out|going\s+down|health|cycles?|capacity|condition)\b""" +
                """|\b(?:drain\w*|improve|extend|save|saving)\b.*\bbattery\b|\bwhat(?:'s|\s+is)\s+(?:draining|eating|using)\s+(?:my\s+|the\s+)?battery\b""",
        )
        val STORAGE_TROUBLE = Regex(
            """\b(?:which|what)\s+apps?\s+(?:are\s+|is\s+)?(?:use|uses|using|take|takes|taking|hog\w*|eat\w*)\s+(?:up\s+)?(?:the\s+most\s+|most\s+|all\s+|so\s+much\s+|a\s+lot\s+of\s+)?(?:my\s+|the\s+)?(?:storage|space)\b""" +
                """|\b(?:storage|$PHONE)\s+(?:is\s+)?(?:almost\s+|nearly\s+)?full\b|\b(?:biggest|largest)\s+apps?\b|\bapp\s+sizes?\b""",
        )
        val MEMORY_TROUBLE = Regex(
            """\b(?:ram|memory)\s+(?:usage|use|used|free|left|available|pressure)\b|\b(?:free|available|used)\s+(?:ram|memory)\b""" +
                """|\bhow\s+much\s+(?:ram|memory)\s+(?:is\s+)?(?:free|left|used|available|in\s+use)\b|\bwhat(?:'s|\s+is)\s+using\s+(?:my\s+|the\s+)?(?:ram|memory)\b""",
        )
        val NETWORK_TROUBLE = Regex(
            """\bwi-?fi\s+(?:signal|strength|speed|quality|connection)\b|\bsignal\s+(?:strength|quality)\b""" +
                """|\bis\s+(?:my\s+|the\s+)?(?:wi-?fi|internet|connection)\s+(?:good|ok|okay|working|strong|weak|slow|fast)\b""" +
                """|\bwhy\s+is\s+(?:my\s+|the\s+)?(?:wi-?fi|internet|connection|network)\s+(?:so\s+)?(?:slow|bad|weak|not\s+working)\b|\bnetwork\s+(?:status|info|details)\b""",
        )
        private const val APP = """([a-z0-9][\w .&'+-]{0,40}?)"""
        private const val DATA = """(?:camera|microphone|mic|location|contacts|photos|pictures|files|storage|sms|texts|messages|calendar|call\s+logs?)"""
        val APP_PERMISSION = listOf(
            Regex("""^(?:is|does|can|could)\s+$APP\s+(?:allowed\s+to\s+|able\s+to\s+|have\s+(?:access\s+to|permission\s+(?:to\s+(?:use\s+|access\s+)?|for)))?(?:use|access|see|read|track)?\s*(?:my\s+)?$DATA(?:\s+access)?\??$"""),
            Regex("""^(?:what|which)\s+permissions\s+(?:does|has)\s+$APP\s+(?:have|got|use|need|get)\??$"""),
            Regex("""^(?:what|which)\s+permissions\s+(?:does|has)\s+$APP\??$"""),
            Regex("""^what\s+can\s+$APP\s+access(?:\s+on\s+my\s+phone)?\??$"""),
        )
        val APP_DETAILS = listOf(
            Regex("""^how\s+much\s+(?:space|storage|room)\s+(?:does|is)\s+$APP\s+(?:take|taking|use|using|need)(?:\s+up)?(?:\s+on\s+my\s+phone)?\??$"""),
            // "How big is the sun?" stays a general question: the app has to be named as one.
            Regex("""^how\s+big\s+is\s+$APP\s+(?:app|on\s+my\s+phone)\??$"""),
            Regex("""^what\s+version\s+of\s+$APP\s+(?:do\s+i\s+have|is\s+(?:this|installed|on\s+my\s+phone))\??$"""),
            Regex("""^when\s+(?:was|did)\s+$APP\s+(?:last\s+)?(?:updated|update|installed)\??$"""),
        )
        private val NOT_AN_APP = setOf("it", "this", "that", "my", "the", "i", "we", "you", "storage", "space", "android", "ram", "memory", "ai", "assistant")
        /** DAILY_ASSISTANT: "my phone is so slow", "why does my phone lag?". */
        val SLOW_PHONE = Regex(
            """\b(?:my|this|the)\s+$PHONE\s+(?:is|feels|seems|has\s+been|keeps|is\s+getting)\s+(?:so\s+|really\s+|very\s+|too\s+|kind\s+of\s+|a\s+bit\s+|super\s+)?(?:slow|laggy|lagging|sluggish|hanging|freezing|stuttering)\b""" +
                """|\bwhy\s+(?:does|is|do)\s+(?:my|this|the)\s+$PHONE\s+(?:keep\s+)?(?:lag|lagging|hang|hanging|freeze|freezing|stutter|stuttering|slow\s+down|slowing\s+down)\b""" +
                """|\b(?:speed\s+up|make\s+faster)\s+(?:my|this|the)\s+$PHONE\b|\bmake\s+(?:my|this|the)\s+$PHONE\s+faster\b""",
        )
        val CPU_TROUBLE = Regex("""\b(?:cpu|processor)\s+(?:usage|load|use|speed)\b|\bhow\s+busy\s+is\s+(?:the\s+|my\s+)?(?:cpu|processor)\b""")
        val CAPABILITY = Regex(
            """\b(?:gam(?:e|es|ing)|gamer|pubg|genshin|fortnite|free\s+fire|call\s+of\s+duty|capabilit\w*|vulkan|hdr|refresh\s+rate)\b""",
        )
        val OVERVIEW = Regex(
            """\bhealth\s+check\b|\bcheck\s+(?:up\s+)?(?:on\s+)?(?:my\s+|the\s+|this\s+)$PHONE\b|\b$PHONE(?:'s)?\s+health\b|\bdiagnos\w*\b""" +
                """|\bwhy\s+is\s+(?:my|this|the)\s+$PHONE\s+(?:so\s+|being\s+)?(?:slow|laggy|lagging|sluggish)\b""" +
                """|\bis\s+(?:my|this)\s+$PHONE\s+(?:ok|okay|healthy|fine|alright|all\s+right)\b|\bwhat(?:'s|\s+is)\s+wrong\s+with\s+(?:my|this)\s+$PHONE\b""",
        )

        private const val DAY = """(?:today|tonight|tomorrow|(?:next\s+|this\s+)?(?:mon|tues|wednes|thurs|fri|satur|sun)day)"""
        val DAY_WORD = Regex("""\b$DAY\b""")

        /** A question about the user's own time (see [scheduleQuestion]). */
        val SCHEDULE_QUESTION = Regex(
            """\bam i (?:free|busy|available)\b""" +
                """|\bdo i have (?:any |some )?(?:free time|plans|meetings?|appointments?|events?|anything (?:on|planned|scheduled|going on))\b""" +
                """|\bwhat(?:'s| is)(?: (?:on|planned|scheduled))?(?: (?:for|on|in))? my (?:schedule|calendar|agenda|plans?|day)\b""" +
                """|\bwhat do i have (?:on |planned |scheduled |going on )?(?:for |on )?$DAY\b""" +
                """|\bwhat(?:'s| is) on (?:for )?$DAY\b""" +
                """|\b(?:anything|something) (?:on|in) my (?:calendar|schedule)\b""",
        )

        /** Adding, moving or cancelling: a request for the model, not a question. */
        val SCHEDULE_CHANGE = Regex("""\b(?:add|book|schedule (?:a|an|my)|create|set|remind|move|cancel|delete|remove|reschedule|block|invite|put)\b""")
        val FREE_OR_BUSY = Regex("""\b(?:free|busy|available)\b""")

        /** "when am I free tomorrow?", "do I have any free time on Friday afternoon?" */
        val FREE_TIME = Regex(
            """^(?:when am i free|am i free|when do i have (?:any |some )?free time|do i have (?:any |some )?free time|what free time do i have)""" +
                """(?:\s+(?:on|for))?\s*(today|tomorrow|tonight|(?:next\s+|this\s+)?(?:mon|tues|wednes|thurs|fri|satur|sun)day)?(?:\s+(?:morning|afternoon|evening))?\??$""",
        )
        val DAY_PLAN = Regex("""^(?:show\s+(?:me\s+)?|what'?s\s+|what\s+is\s+)?(?:my\s+)?(?:day\s+plan|plan|planner|time\s+blocks)(?:\s+for)?\s*(today|tomorrow|tonight|(?:next\s+|this\s+)?(?:mon|tues|wednes|thurs|fri|satur|sun)day)?\??$""")
        val NOTIFICATIONS = Regex("""^(?:summari[sz]e|show|read|check)\s+(?:me\s+)?(?:my\s+)?(?:recent\s+|latest\s+|today'?s\s+)?notifications(?:\s+from\s+(.+))?$""")
        val WHAT_DID_I_MISS = Regex("""^what\s+did\s+i\s+miss(\s+today)?\??$""")
        val MESSAGE = Regex("""^(text|sms|message|whatsapp)\s+(.+?)\s*(?:[:,]|\s+saying|\s+that)\s+(.+)$""", RegexOption.IGNORE_CASE)
        val CALL = Regex("""^(?:call|phone|dial|ring)\s+(.+)$""", RegexOption.IGNORE_CASE)
        val NOT_CONTACT = Regex("""^(me|it|back|a|an|the|for|someone|somebody|911|112|999|100|108)\b""")
        val DOWNLOADED_QUESTION = Regex("""^what\s+(files\s+|pdfs\s+|videos\s+|photos\s+)?did\s+i\s+download\s+(.+?)\??$""")
    }
}
