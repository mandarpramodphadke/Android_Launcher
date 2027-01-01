package com.ailauncher.presentation

import com.ailauncher.domain.ai.ToolNames
import com.ailauncher.domain.assistant.AssistantCards
import com.ailauncher.domain.assistant.DailyAssistant
import com.ailauncher.domain.assistant.DayInputs
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.OrganizeOutcome
import com.ailauncher.domain.dayroutine.RoutineCards
import com.ailauncher.domain.dayroutine.RoutineChange
import com.ailauncher.domain.dayroutine.RoutineEdit
import com.ailauncher.domain.dayroutine.RoutineEditOutcome
import com.ailauncher.domain.dayroutine.RoutineEdits
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.dayroutine.RoutineOrganizer
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.dayroutine.StepKind
import com.ailauncher.domain.model.AgendaEvent
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.ChatMessage
import com.ailauncher.domain.model.ChatRole
import com.ailauncher.domain.model.InferenceMode
import com.ailauncher.domain.model.MessageStatus
import com.ailauncher.domain.model.PlannerBlock
import com.ailauncher.domain.model.Reminder
import com.ailauncher.domain.model.ReminderStatus
import com.ailauncher.domain.model.TodoItem
import com.ailauncher.domain.model.TodoPriority
import com.ailauncher.domain.model.ToolInvocation
import com.ailauncher.domain.model.ToolStatus
import com.ailauncher.presentation.chat.ChatMessageUi
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * DAILY_ASSISTANT (1.21) screenshots: the cards are made by the real [DailyAssistant] and
 * [AssistantCards] from one fixed weekday morning (9:41), so what is drawn is what the phone shows.
 */
object DailyAssistantFixture {
    private val zone = ZoneId.of("UTC")
    private val date = LocalDate.of(2026, 11, 24)
    private fun at(h: Int, m: Int = 0) = ZonedDateTime.of(date.year, date.monthValue, date.dayOfMonth, h, m, 0, 0, zone)
    private fun millis(h: Int, m: Int = 0) = at(h, m).toInstant().toEpochMilli()

    private val now = at(9, 41)

    private val steps = listOf(
        RoutineStep(1, "Wake up", StepKind.WAKE, 6 * 60 + 30),
        RoutineStep(2, "Gym", StepKind.EXERCISE, 7 * 60, 60),
        RoutineStep(3, "Work", StepKind.WORK, 9 * 60, 8 * 60),
        RoutineStep(4, "Read", StepKind.STUDY, 21 * 60, 30),
    )

    val day = DayInputs(
        now = now,
        routine = DayRoutineRules.dayView(date, DaySchedule(1, "Weekdays", DayRoutineRules.WEEKDAYS, steps), mapOf(1L to 0L, 2L to 0L), 9 * 60 + 41),
        events = listOf(
            AgendaEvent("Design review", millis(11), millis(12), false, null),
            AgendaEvent("1:1 with Priya", millis(15), millis(15, 30), false, null),
        ),
        blocks = listOf(PlannerBlock(1, date, 13 * 60 + 30, 60, "Deep work: Q4 plan", null, false)),
        reminders = listOf(Reminder(1, "Pay rent", millis(18), null, ReminderStatus.SCHEDULED, 0)),
        todos = listOf(
            TodoItem(1, "Send the invoice to Acme", null, "Work", TodoPriority.HIGH, millis(9) - 86_400_000L, false, 1, null),
            TodoItem(2, "Review Sam's pull request", null, "Work", TodoPriority.MEDIUM, millis(17), false, 2, null),
            TodoItem(3, "Book the dentist", null, "Inbox", TodoPriority.LOW, null, false, 3, null),
        ),
    )

    private fun app(label: String, category: AppCategory, launches: Int) = AppInfo(
        componentKey = "com.example.${label.lowercase()}/.Main", packageName = "com.example.${label.lowercase()}", activityName = ".Main",
        systemLabel = label, customLabel = null, category = category, categorySource = null, isHidden = false, dockPosition = null,
        launchCount = launches, lastLaunchedAt = 0, isSystemApp = false, installedAt = 0, updatedAt = 0,
    )

    private val apps = listOf(
        app("Docs", AppCategory.PRODUCTIVITY, 80),
        app("Sheets", AppCategory.PRODUCTIVITY, 45),
        app("Notion", AppCategory.PRODUCTIVITY, 30),
        app("Slack", AppCategory.COMMUNICATION, 60),
        app("Gmail", AppCategory.COMMUNICATION, 20),
    )

    private fun message(id: Long, role: ChatRole, content: String, tools: List<ToolInvocation> = emptyList(), tps: Float? = null) = ChatMessageUi(
        ChatMessage(
            id = id,
            conversationId = "default",
            role = role,
            content = content,
            thinking = null,
            toolCalls = tools,
            status = MessageStatus.COMPLETE,
            mode = if (role == ChatRole.ASSISTANT) InferenceMode.FAST_ACTION else null,
            tokensPerSecond = tps,
            createdAt = 0,
        ),
    )

    private fun tool(name: String, summary: String, result: String, display: JsonObject?, status: ToolStatus = ToolStatus.SUCCEEDED) = ToolInvocation(
        id = name,
        name = name,
        arguments = JsonObject(emptyMap()),
        status = status,
        summary = summary,
        resultMessage = result.takeIf { status == ToolStatus.SUCCEEDED },
        displayData = display,
    )

    val nextStep: List<ChatMessageUi> = run {
        val step = DailyAssistant.nextStep(day, use24Hour = false)
        listOf(
            message(1, ChatRole.USER, "What should I do next?"),
            message(2, ChatRole.ASSISTANT, "", listOf(tool(ToolNames.PLAN_NEXT_STEP, "Work out what to do next", step.headline, AssistantCards.nextStepDisplay(step, use24Hour = false)))),
        )
    }

    val workMode: List<ChatMessageUi> = run {
        val plan = DailyAssistant.workPlan(apps, day, use24Hour = false, dndOn = false)
        listOf(
            message(1, ChatRole.USER, "Prepare work mode"),
            message(
                2,
                ChatRole.ASSISTANT,
                "",
                listOf(
                    tool(ToolNames.PREPARE_WORK_MODE, "Prepare work mode", plan.headline, AssistantCards.workDisplay(plan, use24Hour = false, dndOn = false)),
                    tool(ToolNames.TOGGLE_SETTING, "Turn on Do Not Disturb", "", null, ToolStatus.AWAITING_CONFIRMATION),
                ),
            ),
        )
    }

    /** ROUTINE_ASSISTANT: the routine shown, a step moved (with Undo), and an addition waiting for Confirm. */
    val routine: List<ChatMessageUi> = run {
        val weekdays = DaySchedule(1, "Weekdays", DayRoutineRules.WEEKDAYS, steps)
        val view = day.routine!!
        val shown = RoutineCards.display(listOf(RoutineCards.section(weekdays, use24Hour = false, view = view)))
        val move = RoutineEdits.apply(RoutineEdit(RoutineChange.CHANGE, title = "gym", startMinutes = 6 * 60 + 45), listOf(weekdays), date, use24Hour = false)
            as RoutineEditOutcome.Save
        val moved = move.schedules.single()
        val movedView = DayRoutineRules.dayView(date, moved, mapOf(1L to 0L, 2L to 0L), 9 * 60 + 41)
        val movedCard = RoutineCards.display(
            listOf(RoutineCards.section(moved, use24Hour = false, view = movedView, changed = move.after)),
            RoutineCards.undo(RoutineChange.CHANGE, move.before, move.after, moved.days),
        )
        listOf(
            message(1, ChatRole.USER, "What's my routine?"),
            message(2, ChatRole.ASSISTANT, "", listOf(tool(ToolNames.MANAGE_ROUTINE, "Show your routine for today", "Today's routine (Weekdays): 2 of 4 done · next Read at 9:00 PM", shown))),
            message(3, ChatRole.USER, "Move gym to 6:45 in my routine"),
            message(4, ChatRole.ASSISTANT, "", listOf(tool(ToolNames.MANAGE_ROUTINE, "Routine · Change “Gym” · to 6:45 AM", move.message, movedCard))),
            message(5, ChatRole.USER, "Add a 45 minute run at 8 am to my weekend routine"),
            message(6, ChatRole.ASSISTANT, "", listOf(tool(ToolNames.MANAGE_ROUTINE, "Routine · Add “Run” · 8:00 AM · 45 min · for the weekend", "", null, ToolStatus.AWAITING_CONFIRMATION))),
        )
    }

    /**
     * ROUTINE_ASSISTANT (1.35): "update my routine" asks for the day's times (the routine has
     * none), a tapped answer shows the organized routine with what changes and Apply.
     */
    val routineOrganize: List<ChatMessageUi> = run {
        val weekdays = DaySchedule(
            1, "Weekdays", DayRoutineRules.WEEKDAYS,
            listOf(
                RoutineStep(1, "Gym", StepKind.EXERCISE, 7 * 60, 60),
                RoutineStep(2, "Breakfast", StepKind.MEAL, 7 * 60 + 30, 30),
                RoutineStep(3, "Work", StepKind.WORK, 9 * 60, 8 * 60),
                RoutineStep(4, "Study", StepKind.STUDY, 16 * 60, 90),
            ),
        )
        val ask = RoutineCards.display(
            sections = listOf(RoutineCards.section(weekdays, use24Hour = false)),
            ask = "What time does your day start and end?",
            replies = RoutineCards.dayWindowReplies(null, null, null),
        )
        val result = RoutineOrganizer.organize(weekdays, 6 * 60 + 30, 22 * 60 + 30) as OrganizeOutcome.Organized
        val preview = RoutineCards.display(
            listOf(RoutineCards.section(result.schedule, use24Hour = false, marked = result.changed)),
            notes = result.notes,
            apply = RoutineCards.APPLY_REQUEST,
        )
        listOf(
            message(1, ChatRole.USER, "Update my routine if anything is missing"),
            message(
                2, ChatRole.ASSISTANT, "",
                listOf(tool(ToolNames.MANAGE_ROUTINE, "Routine · Organize your day", "Your Weekdays routine has no wake-up time or bedtime yet.", ask)),
            ),
            message(3, ChatRole.USER, "Organize my routine from 6:30 AM to 10:30 PM"),
            message(
                4, ChatRole.ASSISTANT, "",
                listOf(
                    tool(
                        ToolNames.MANAGE_ROUTINE, "Routine · Organize your day · 6:30 AM to 10:30 PM",
                        "Here is Weekdays organized (${result.notes.size} changes). Nothing is saved until you tap Apply.", preview,
                    ),
                ),
            ),
        )
    }

    /** ROUTINE_HOLIDAYS (1.38): a holiday added (with Undo), then the upcoming ones listed. */
    val routineHolidays: List<ChatMessageUi> = run {
        val tomorrow = RoutineHoliday(1, "", date.plusDays(1))
        val added = RoutineCards.display(emptyList(), undo = RoutineCards.undoHoliday(tomorrow, date), holidays = listOf(RoutineCards.holiday(tomorrow, date, changed = true)))
        val upcoming = listOf(
            tomorrow,
            RoutineHoliday(2, "Christmas break", LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 31)),
            RoutineHoliday(3, "Republic Day", LocalDate.of(2027, 1, 26)),
        )
        val shown = RoutineCards.display(emptyList(), holidays = upcoming.map { RoutineCards.holiday(it, date) }, holidaysTitle = "Upcoming holidays")
        listOf(
            message(1, ChatRole.USER, "Tomorrow is a holiday"),
            message(
                2, ChatRole.ASSISTANT, "",
                listOf(
                    tool(
                        ToolNames.MANAGE_ROUTINE, "Routine · Holiday · Wed 25 Nov",
                        "Wed 25 Nov is now a holiday: your routine is blank that day, with no Weekdays steps and no reminders.", added,
                    ),
                ),
            ),
            message(3, ChatRole.USER, "Show my holidays"),
            message(
                4, ChatRole.ASSISTANT, "",
                listOf(tool(ToolNames.MANAGE_ROUTINE, "Show your holidays", "You have 3 upcoming holidays. Next: Holiday, Wed 25 Nov (tomorrow).", shown)),
            ),
        )
    }

    /** The phone-health readings as get_system_health returns them (see HealthReport). */
    private val overview = buildJsonObject {
        put("topic", "overview")
        put("battery", "38%, discharging")
        put("temperature", "41 °C (warm)")
        put("memory", "1.4 GB of 8 GB free (high pressure)")
        put("storage", "9.8 GB free of 128 GB")
        put("network", "Wi-Fi, strong signal, internet reachable")
        put("running_for", "11 days 3 h")
        putJsonArray("problems") {
            add("The phone is warm (41 °C), so Android slows the processor to cool it.")
            add("Memory is short: apps are being closed in the background to make room.")
            add("Storage is nearly full: 9.8 GB free.")
        }
        put("all_good", false)
    }

    /** The id of the reply that can be written again (copy and regenerate show under it). */
    const val REGENERABLE_ID = 4L

    val phoneSlow: List<ChatMessageUi> = listOf(
        message(1, ChatRole.USER, "Why is my phone slow?"),
        message(2, ChatRole.ASSISTANT, "", listOf(tool(ToolNames.GET_SYSTEM_HEALTH, "Check this phone's health", "3 things to look at", AssistantCards.deviceDisplay("phone health", overview)))),
        message(3, ChatRole.USER, "How can I make it faster?"),
        message(
            REGENERABLE_ID,
            ChatRole.ASSISTANT,
            "Three things from the readings: let it cool down (it's at 41 °C), close apps you aren't using so memory frees up, " +
                "and clear about 5 GB of storage. A restart also helps: it has been running for 11 days.",
            tps = 12.6f,
        ),
    )
}
