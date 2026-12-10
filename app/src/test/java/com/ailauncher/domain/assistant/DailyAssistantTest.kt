package com.ailauncher.domain.assistant

import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.DayView
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.dayroutine.StepKind
import com.ailauncher.domain.model.AgendaEvent
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.PlannerBlock
import com.ailauncher.domain.model.Reminder
import com.ailauncher.domain.model.ReminderStatus
import com.ailauncher.domain.model.TodoItem
import com.ailauncher.domain.model.TodoPriority
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** DAILY_ASSISTANT: "what should I do next?" and "prepare work mode", from the user's own day. */
class DailyAssistantTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val date = LocalDate.of(2026, 12, 10)

    private fun at(h: Int, m: Int = 0): ZonedDateTime = ZonedDateTime.of(date, LocalTime.of(h, m), zone)
    private fun millis(h: Int, m: Int = 0) = at(h, m).toInstant().toEpochMilli()
    private fun event(title: String, from: Pair<Int, Int>, to: Pair<Int, Int>) =
        AgendaEvent(title, millis(from.first, from.second), millis(to.first, to.second), false, null)
    private fun todo(id: Long, title: String, priority: TodoPriority = TodoPriority.MEDIUM, due: Long? = null, list: String = "Inbox", done: Boolean = false) =
        TodoItem(id, title, null, list, priority, due, done, id, null)
    private fun routine(nowMinutes: Int, vararg steps: RoutineStep, done: Map<Long, Long> = emptyMap()): DayView =
        DayRoutineRules.dayView(date, DaySchedule(1, "Weekdays", DayRoutineRules.WEEKDAYS, steps.toList()), done, nowMinutes)
    private fun app(label: String, category: AppCategory?, launches: Int, hidden: Boolean = false) = AppInfo(
        componentKey = "pkg.$label/.Main", packageName = "pkg.$label", activityName = ".Main", systemLabel = label, customLabel = null,
        category = category, categorySource = null, isHidden = hidden, dockPosition = null, launchCount = launches, lastLaunchedAt = 0,
        isSystemApp = false, installedAt = 0, updatedAt = 0,
    )

    @Test
    fun inAMeetingItSaysUntilWhenAndWhatComesNext() {
        val day = DayInputs(
            now = at(10, 10),
            events = listOf(event("Stand-up", 10 to 0, 10 to 30), event("Design review", 11 to 0, 12 to 0)),
            todos = listOf(todo(1, "Write report", due = millis(8))),
        )
        val step = DailyAssistant.nextStep(day, use24Hour = true)
        assertThat(step.headline).isEqualTo("You're in “Stand-up” until 10:30")
        assertThat(step.detail).isEqualTo("Then “Design review” at 11:00.")
        // Busy: no to-do is pushed while a meeting is on.
        assertThat(step.task).isNull()
        assertThat(step.freeMinutes).isNull()
        assertThat(step.timeline.map { it.title to it.state }).containsExactly(
            "Stand-up" to TimelineState.NOW,
            "Design review" to TimelineState.NEXT,
        ).inOrder()
    }

    @Test
    fun freeTimeGoesToTheMostUrgentToDo() {
        val day = DayInputs(
            now = at(9),
            events = listOf(event("Stand-up", 10 to 30, 11 to 0)),
            todos = listOf(
                todo(1, "Plan the offsite", priority = TodoPriority.HIGH),
                todo(2, "Send the invoice", due = millis(9) - 86_400_000L),
                todo(3, "Call the bank", due = millis(17)),
            ),
        )
        val step = DailyAssistant.nextStep(day, use24Hour = true)
        assertThat(step.task?.todo?.title).isEqualTo("Send the invoice")
        assertThat(step.task?.reason).isEqualTo(TaskReason.OVERDUE)
        assertThat(step.freeMinutes).isEqualTo(90)
        assertThat(step.headline).isEqualTo("Do “Send the invoice” now")
        assertThat(step.detail).isEqualTo("It's overdue. You have 1 h 30 min before “Stand-up” at 10:30.")
    }

    @Test
    fun theTaskOrderIsOverdueThenDueTodayThenHighThenWaitingLongest() {
        val now = at(12)
        val overdue = todo(5, "Overdue", due = millis(9))
        val today = todo(4, "Today", due = millis(18))
        val high = todo(6, "High", priority = TodoPriority.HIGH)
        val low = todo(1, "Low", priority = TodoPriority.LOW)
        val medium = todo(2, "Medium")
        val later = todo(0, "Next week", due = millis(9) + 7 * 86_400_000L)
        val all = listOf(low, medium, later, high, today, overdue)
        assertThat(DailyAssistant.pickTask(all, now)).isEqualTo(TaskPick(overdue, TaskReason.OVERDUE))
        assertThat(DailyAssistant.pickTask(all - overdue, now)).isEqualTo(TaskPick(today, TaskReason.DUE_TODAY))
        assertThat(DailyAssistant.pickTask(all - overdue - today, now)).isEqualTo(TaskPick(high, TaskReason.HIGH_PRIORITY))
        // Low priority waits behind a newer medium one; something due next week isn't "waiting".
        assertThat(DailyAssistant.pickTask(listOf(low, medium, later), now)).isEqualTo(TaskPick(medium, TaskReason.WAITING))
        assertThat(DailyAssistant.pickTask(listOf(later), now)).isNull()
        assertThat(DailyAssistant.pickTask(listOf(todo(9, "Done", done = true)), now)).isNull()
    }

    @Test
    fun somethingStartingSoonIsWhatToGetReadyFor() {
        val day = DayInputs(now = at(10, 20), events = listOf(event("Stand-up", 10 to 30, 11 to 0)), todos = listOf(todo(1, "Write report")))
        val step = DailyAssistant.nextStep(day, use24Hour = false)
        assertThat(step.task).isNull()
        assertThat(step.headline).isEqualTo("Get ready for “Stand-up”")
        assertThat(step.detail).isEqualTo("It starts at 10:30 AM, in 10 min.")
    }

    @Test
    fun aRoutineStepLeadsUnlessItIsTimeForWork() {
        val gym = RoutineStep(1, "Gym", StepKind.EXERCISE, 7 * 60, 60)
        val work = RoutineStep(2, "Work", StepKind.WORK, 9 * 60, 8 * 60)
        val todos = listOf(todo(1, "Write report"))

        val morning = DailyAssistant.nextStep(DayInputs(now = at(7, 30), routine = routine(7 * 60 + 30, gym, work), todos = todos), use24Hour = true)
        assertThat(morning.headline).isEqualTo("Routine: Gym now")
        assertThat(morning.detail).isEqualTo("It's in your Weekdays routine until 8:00. Then “Work” at 9:00.")
        assertThat(morning.task).isNull()

        val office = DailyAssistant.nextStep(DayInputs(now = at(9, 30), routine = routine(9 * 60 + 30, gym, work), todos = todos), use24Hour = true)
        assertThat(office.headline).isEqualTo("Do “Write report” now")
        assertThat(office.detail).isEqualTo("It's been on your list the longest. Nothing else is planned for today. It fits your work time.")
        assertThat(office.routineTotal).isEqualTo(2)
        assertThat(office.routineMissed).isEqualTo(1)
    }

    @Test
    fun aClearDaySaysSo() {
        val step = DailyAssistant.nextStep(DayInputs(now = at(15)), use24Hour = true)
        assertThat(step.headline).isEqualTo("Nothing needs you right now")
        assertThat(step.timeline).isEmpty()
        assertThat(step.task).isNull()
    }

    @Test
    fun theTimelineKeepsWhatIsStillAheadFromEverySource() {
        val day = DayInputs(
            now = at(13),
            events = listOf(event("Lunch with Sam", 12 to 0, 13 to 0), event("1:1", 15 to 0, 15 to 30)),
            blocks = listOf(
                PlannerBlock(1, date, 9 * 60, 60, "Inbox zero", null, completed = true),
                PlannerBlock(2, date, 14 * 60, 60, "Deep work", null, completed = false),
            ),
            reminders = listOf(
                Reminder(1, "Pay rent", millis(18), null, ReminderStatus.SCHEDULED, 0),
                Reminder(2, "Cancelled one", millis(19), null, ReminderStatus.CANCELLED, 0),
            ),
            nextAlarmMillis = millis(20),
        )
        val all = DailyAssistant.timeline(day)
        assertThat(all.map { it.title to it.state }).containsExactly(
            "Inbox zero" to TimelineState.DONE,
            "Lunch with Sam" to TimelineState.DONE,
            "Deep work" to TimelineState.NEXT,
            "1:1" to TimelineState.LATER,
            "Pay rent" to TimelineState.LATER,
            "Alarm" to TimelineState.LATER,
        ).inOrder()
        val step = DailyAssistant.nextStep(day, use24Hour = true)
        assertThat(step.timeline.map { it.title }).containsExactly("Deep work", "1:1", "Pay rent", "Alarm").inOrder()
        assertThat(step.headline).isEqualTo("Next: “Deep work” at 14:00")
    }

    @Test
    fun workAppsArePlainProductivityThenCommunication() {
        val apps = listOf(
            app("Docs", AppCategory.PRODUCTIVITY, 50),
            app("Sheets", AppCategory.PRODUCTIVITY, 30),
            app("Notion", AppCategory.PRODUCTIVITY, 20),
            app("Keep", AppCategory.PRODUCTIVITY, 10),
            app("Calendar", AppCategory.PRODUCTIVITY, 100, hidden = true),
            app("Slack", AppCategory.COMMUNICATION, 40),
            app("Gmail", AppCategory.COMMUNICATION, 5),
            app("Chess", AppCategory.GAMES, 999),
        )
        assertThat(DailyAssistant.workApps(apps).map { it.label }).containsExactly("Docs", "Sheets", "Notion", "Slack").inOrder()
        // Without communication apps, a fourth productivity app takes the place.
        assertThat(DailyAssistant.workApps(apps.filter { it.category == AppCategory.PRODUCTIVITY }).map { it.label })
            .containsExactly("Docs", "Sheets", "Notion", "Keep").inOrder()
    }

    @Test
    fun workTasksAreOnAWorkListHighOrDue() {
        val now = at(9)
        val todos = listOf(
            todo(1, "Report", list = "Work"),
            todo(2, "Groceries"),
            todo(3, "Taxes", priority = TodoPriority.HIGH),
            todo(4, "Call the bank", due = millis(17)),
            todo(5, "Old invoice", due = millis(8)),
            todo(6, "Done already", list = "Work", done = true),
            todo(7, "Client deck", list = "Clients"),
        )
        assertThat(DailyAssistant.workTasks(todos, now).map { it.title })
            .containsExactly("Old invoice", "Call the bank", "Taxes", "Report", "Client deck").inOrder()
    }

    @Test
    fun theWorkPlanNamesTheNextMeetingAndOffersDoNotDisturb() {
        val day = DayInputs(
            now = at(9),
            events = listOf(event("Stand-up", 10 to 30, 11 to 0)),
            todos = listOf(todo(1, "Report", list = "Work")),
        )
        val apps = listOf(app("Docs", AppCategory.PRODUCTIVITY, 5), app("Slack", AppCategory.COMMUNICATION, 3))
        val off = DailyAssistant.workPlan(apps, day, use24Hour = true, dndOn = false)
        assertThat(off.headline).isEqualTo("Work mode: 2 apps and 1 task")
        assertThat(off.detail).isEqualTo("Next: “Stand-up” at 10:30. Turn on Do Not Disturb to keep notifications quiet?")
        assertThat(off.focus?.title).isEqualTo("Stand-up")
        assertThat(DailyAssistant.workPlan(apps, day, use24Hour = true, dndOn = true).detail).endsWith("Do Not Disturb is already on.")
        assertThat(DailyAssistant.workPlan(emptyList(), DayInputs(now = at(19)), use24Hour = true, dndOn = null).detail)
            .isEqualTo("No meetings or planner blocks left today.")
    }
}
