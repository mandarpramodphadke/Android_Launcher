package com.ailauncher.domain.assistant

import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DayView
import com.ailauncher.domain.dayroutine.StepKind
import com.ailauncher.domain.dayroutine.StepState
import com.ailauncher.domain.model.AgendaEvent
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.PlannerBlock
import com.ailauncher.domain.model.Reminder
import com.ailauncher.domain.model.ReminderStatus
import com.ailauncher.domain.model.TodoItem
import com.ailauncher.domain.model.TodoPriority
import java.time.Instant
import java.time.ZonedDateTime
import java.util.Locale

/*
 * DAILY_ASSISTANT (1.21): "what should I do next?" and "prepare work mode", answered from the
 * user's own day (routine, calendar, planner, reminders, to-dos) on the phone, without the model.
 * Pure, so tests can check every suggestion against its inputs.
 */

/** Where one item of today's timeline stands. */
enum class TimelineState(val wire: String) { DONE("done"), MISSED("missed"), NOW("now"), NEXT("next"), LATER("later") }

/** Where a timeline item comes from (its icon on the card). */
enum class TimelineSource(val wire: String, val label: String) {
    EVENT("event", "Calendar"),
    PLANNER("planner", "Planner"),
    ROUTINE("routine", "Routine"),
    REMINDER("reminder", "Reminder"),
    ALARM("alarm", "Alarm"),
}

/** One item of today: [startMinutes] after midnight; [endMinutes] null for a moment (a reminder). */
data class TimelineItem(
    val startMinutes: Int,
    val endMinutes: Int?,
    val title: String,
    val source: TimelineSource,
    val state: TimelineState,
)

/** Why a to-do was picked. */
enum class TaskReason(val text: String) {
    OVERDUE("It's overdue"),
    DUE_TODAY("It's due today"),
    HIGH_PRIORITY("It's high priority"),
    WAITING("It's been on your list the longest"),
}

data class TaskPick(val todo: TodoItem, val reason: TaskReason)

/** Everything the assistant looks at, for one moment of one day. */
data class DayInputs(
    val now: ZonedDateTime,
    val routine: DayView? = null,
    val events: List<AgendaEvent> = emptyList(),
    val blocks: List<PlannerBlock> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
    val nextAlarmMillis: Long? = null,
    /** To-dos that are not done yet. */
    val todos: List<TodoItem> = emptyList(),
)

/** The answer to "what should I do next?". */
data class NextStep(
    val headline: String,
    val detail: String,
    /** The item on now (an event, a planner block or a routine step), if any. */
    val current: TimelineItem?,
    /** The first item after now. */
    val next: TimelineItem?,
    /** Free minutes before [next] (or before the evening when nothing is next); null while busy. */
    val freeMinutes: Int?,
    val task: TaskPick?,
    /** The rest of today: what is on now and what comes next, at most [DailyAssistant.MAX_TIMELINE]. */
    val timeline: List<TimelineItem>,
    val routineDone: Int,
    val routineTotal: Int,
    /** Routine steps whose time has passed without being ticked off. */
    val routineMissed: Int,
)

/** The answer to "prepare work mode". */
data class WorkPlan(
    val headline: String,
    val detail: String,
    val apps: List<AppInfo>,
    val tasks: List<TodoItem>,
    /** The event or planner block on now, or the next one today. */
    val focus: TimelineItem?,
    /** The routine's work or study step on now or next. */
    val routineStep: TimelineItem?,
)

object DailyAssistant {
    const val MAX_TIMELINE = 6
    const val MAX_WORK_APPS = 4
    const val MAX_WORK_TASKS = 5

    /** At least this much free time before a to-do is suggested. */
    const val MIN_FREE_FOR_TASK = 15

    /** Something starting this soon is what to get ready for. */
    const val SOON_MINUTES = 15

    /** When "the rest of the day" ends for free time with nothing else planned. */
    const val EVENING = 21 * 60

    private val TASK_FRIENDLY = setOf(StepKind.WORK, StepKind.STUDY, StepKind.FREE, StepKind.OTHER, StepKind.HOME)
    private val WORK_STEPS = setOf(StepKind.WORK, StepKind.STUDY)
    private val WORK_LIST = Regex("""\b(work|office|job|project|projects|client|clients)\b""", RegexOption.IGNORE_CASE)

    // ================================================================================ timeline

    /** Today's items from every source, in time order, each with where it stands at [DayInputs.now]. */
    fun timeline(day: DayInputs): List<TimelineItem> {
        val now = minutesOf(day.now)
        val date = day.now.toLocalDate()
        val zone = day.now.zone
        val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        fun minute(millis: Long): Int = when {
            millis <= dayStart -> 0
            millis >= dayEnd -> DayRoutineRules.MINUTES_PER_DAY
            else -> minutesOf(Instant.ofEpochMilli(millis).atZone(zone))
        }
        fun timed(start: Int, end: Int?): TimelineState = when {
            end != null && end > start && now in start until end -> TimelineState.NOW
            end == null && start == now -> TimelineState.NOW
            (end ?: start) <= now -> TimelineState.DONE
            else -> TimelineState.LATER
        }

        val items = buildList {
            day.events.filter { !it.allDay && it.endMillis > dayStart && it.startMillis < dayEnd }.forEach { e ->
                val start = minute(e.startMillis)
                val end = minute(e.endMillis).coerceAtLeast(start)
                add(TimelineItem(start, end, e.title.ifBlank { "Event" }, TimelineSource.EVENT, timed(start, end)))
            }
            day.blocks.filter { it.date == date }.forEach { b ->
                val state = when {
                    b.completed -> TimelineState.DONE
                    b.endMinutes <= now -> TimelineState.MISSED
                    else -> timed(b.startMinutes, b.endMinutes)
                }
                add(TimelineItem(b.startMinutes, b.endMinutes, b.title, TimelineSource.PLANNER, state))
            }
            day.routine?.takeIf { it.date == date }?.steps?.forEachIndexed { i, view ->
                val step = view.step
                val steps = day.routine.steps
                val end = if (step.durationMinutes > 0) step.endMinutes else steps.getOrNull(i + 1)?.step?.startMinutes
                val state = when (view.state) {
                    StepState.DONE -> TimelineState.DONE
                    StepState.MISSED -> TimelineState.MISSED
                    StepState.NOW -> TimelineState.NOW
                    StepState.NEXT, StepState.LATER -> TimelineState.LATER
                }
                add(TimelineItem(step.startMinutes, end, step.title, TimelineSource.ROUTINE, state))
            }
            day.reminders.filter { it.status == ReminderStatus.SCHEDULED && it.triggerAtMillis in dayStart until dayEnd }.forEach { r ->
                val at = minute(r.triggerAtMillis)
                add(TimelineItem(at, null, r.title, TimelineSource.REMINDER, if (at < now) TimelineState.DONE else timed(at, null)))
            }
            day.nextAlarmMillis?.takeIf { it in dayStart until dayEnd }?.let { millis ->
                val at = minute(millis)
                if (at > now) add(TimelineItem(at, null, "Alarm", TimelineSource.ALARM, TimelineState.LATER))
            }
        }.sortedWith(compareBy({ it.startMinutes }, { it.source.ordinal }))

        // The first item still to come is "next".
        val nextIndex = items.indexOfFirst { it.state == TimelineState.LATER && it.startMinutes >= now }
        return items.mapIndexed { i, item -> if (i == nextIndex) item.copy(state = TimelineState.NEXT) else item }
    }

    // ================================================================================ next step

    /** The to-do to do first: overdue, then due today, then high priority, then the one waiting longest. */
    fun pickTask(todos: List<TodoItem>, now: ZonedDateTime): TaskPick? {
        val nowMillis = now.toInstant().toEpochMilli()
        val endOfDay = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        val open = todos.filter { !it.completed }
        if (open.isEmpty()) return null
        val urgent = compareBy<TodoItem>({ it.dueAtMillis ?: Long.MAX_VALUE }, { -it.priority.ordinal }, { it.createdAt }, { it.id })
        open.filter { it.dueAtMillis != null && it.dueAtMillis < nowMillis }.minWithOrNull(urgent)?.let { return TaskPick(it, TaskReason.OVERDUE) }
        open.filter { it.dueAtMillis != null && it.dueAtMillis < endOfDay }.minWithOrNull(urgent)?.let { return TaskPick(it, TaskReason.DUE_TODAY) }
        val waiting = compareBy<TodoItem>({ it.createdAt }, { it.id })
        open.filter { it.priority == TodoPriority.HIGH }.minWithOrNull(waiting)?.let { return TaskPick(it, TaskReason.HIGH_PRIORITY) }
        // Nothing urgent: the oldest one that isn't due on a later day, low priority last.
        return open.filter { it.dueAtMillis == null }
            .minWithOrNull(compareBy<TodoItem>({ it.priority == TodoPriority.LOW }).then(waiting))
            ?.let { TaskPick(it, TaskReason.WAITING) }
    }

    fun nextStep(day: DayInputs, use24Hour: Boolean): NextStep {
        val now = minutesOf(day.now)
        val all = timeline(day)
        val onNow = all.filter { it.state == TimelineState.NOW }
        val current = onNow.firstOrNull { it.source == TimelineSource.EVENT }
            ?: onNow.firstOrNull { it.source == TimelineSource.PLANNER }
            ?: onNow.firstOrNull { it.source == TimelineSource.ROUTINE }
        val next = all.firstOrNull { it.state == TimelineState.NEXT }
        val routine = day.routine?.takeIf { it.date == day.now.toLocalDate() }
        val routineItem = current?.takeIf { it.source == TimelineSource.ROUTINE }
        val routineStep = routine?.current?.takeIf { routineItem != null }
        val busy = current != null && current.source != TimelineSource.ROUTINE
        val untilMinutes = next?.startMinutes ?: EVENING.coerceAtLeast(now)
        val free = if (busy) null else (untilMinutes - now).coerceAtLeast(0)
        val taskTime = routineStep == null || routineStep.step.kind in TASK_FRIENDLY
        val task = pickTask(day.todos, day.now)?.takeIf { !busy && taskTime && (free ?: 0) >= MIN_FREE_FOR_TASK }

        fun at(item: TimelineItem) = DayRoutineRules.timeText(item.startMinutes, use24Hour)
        fun until(item: TimelineItem) = item.endMinutes?.takeIf { it < DayRoutineRules.MINUTES_PER_DAY }?.let { " until ${DayRoutineRules.timeText(it, use24Hour)}" } ?: ""
        fun then(after: String) = next?.let { "Then ${quote(it)} at ${at(it)}." } ?: "Nothing else is planned $after."
        val freeText = free?.let { DayRoutineRules.durationText(it) }

        val (headline, detail) = when {
            current != null && current.source == TimelineSource.EVENT ->
                "You're in ${quote(current)}${until(current)}" to then("after it")
            current != null && current.source == TimelineSource.PLANNER ->
                "Planned now: ${quote(current)}${until(current)}" to then("after it")
            routineItem != null && task == null ->
                "Routine: ${routineItem.title} now" to "It's in your ${routine?.schedule?.name ?: "daily"} routine${until(routineItem)}. ${then("after it today")}"
            task != null -> {
                val time = if (next != null) "You have $freeText before ${quote(next)} at ${at(next)}." else "Nothing else is planned for today."
                val fits = routineStep?.let { " It fits your ${it.step.title.lowercase(Locale.getDefault())} time." } ?: ""
                "Do “${task.todo.title}” now" to "${task.reason.text}. $time$fits"
            }
            next != null && next.startMinutes - now <= SOON_MINUTES -> {
                val minutes = next.startMinutes - now
                "Get ready for ${quote(next)}" to (if (minutes <= 0) "It starts now." else "It starts at ${at(next)}, in ${DayRoutineRules.durationText(minutes)}.")
            }
            next != null ->
                "Next: ${quote(next)} at ${at(next)}" to "You're free until then ($freeText). No to-do needs you right now."
            else -> "Nothing needs you right now" to "No events, planner blocks, routine steps or to-dos are waiting for the rest of today."
        }
        val upcoming = all.filter { it.state == TimelineState.NOW || it.state == TimelineState.NEXT || it.state == TimelineState.LATER }
        return NextStep(
            headline = headline,
            detail = detail,
            current = current,
            next = next,
            freeMinutes = free,
            task = task,
            timeline = upcoming.take(MAX_TIMELINE),
            routineDone = routine?.done ?: 0,
            routineTotal = routine?.total ?: 0,
            routineMissed = routine?.steps?.count { it.state == StepState.MISSED } ?: 0,
        )
    }

    // ================================================================================ work mode

    /** The apps for work: the most used productivity apps, then communication ones, at most [MAX_WORK_APPS]. */
    fun workApps(apps: List<AppInfo>): List<AppInfo> {
        val visible = apps.filter { !it.isHidden }.distinctBy { it.packageName }
        val used = compareByDescending<AppInfo> { it.launchCount }.thenByDescending { it.lastLaunchedAt }.thenBy { it.label.lowercase(Locale.ROOT) }
        val productivity = visible.filter { it.category == AppCategory.PRODUCTIVITY }.sortedWith(used)
        val communication = visible.filter { it.category == AppCategory.COMMUNICATION }.sortedWith(used)
        val picked = productivity.take(MAX_WORK_APPS - 1) + communication
        return (picked + productivity.drop(MAX_WORK_APPS - 1)).distinctBy { it.packageName }.take(MAX_WORK_APPS)
    }

    /** To-dos for work: on a work list, high priority, or due today (overdue first). */
    fun workTasks(todos: List<TodoItem>, now: ZonedDateTime): List<TodoItem> {
        val nowMillis = now.toInstant().toEpochMilli()
        val endOfDay = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        fun rank(t: TodoItem): Int = when {
            t.dueAtMillis != null && t.dueAtMillis < nowMillis -> 0
            t.dueAtMillis != null && t.dueAtMillis < endOfDay -> 1
            t.priority == TodoPriority.HIGH -> 2
            else -> 3
        }
        return todos
            .filter { !it.completed && (WORK_LIST.containsMatchIn(it.listName) || rank(it) < 3) }
            .sortedWith(compareBy<TodoItem>({ rank(it) }, { it.dueAtMillis ?: Long.MAX_VALUE }, { -it.priority.ordinal }, { it.createdAt }, { it.id }))
            .take(MAX_WORK_TASKS)
    }

    fun workPlan(apps: List<AppInfo>, day: DayInputs, use24Hour: Boolean, dndOn: Boolean?): WorkPlan {
        val all = timeline(day)
        val meetings = all.filter { it.source == TimelineSource.EVENT || it.source == TimelineSource.PLANNER }
        val focus = meetings.firstOrNull { it.state == TimelineState.NOW } ?: meetings.firstOrNull { it.state == TimelineState.NEXT || it.state == TimelineState.LATER }
        val routineStep = day.routine?.steps
            ?.firstOrNull { (it.state == StepState.NOW || it.state == StepState.NEXT) && it.step.kind in WORK_STEPS }
            ?.let { view -> all.firstOrNull { it.source == TimelineSource.ROUTINE && it.title == view.step.title && it.startMinutes == view.step.startMinutes } }
        val workApps = workApps(apps)
        val tasks = workTasks(day.todos, day.now)
        val parts = buildList {
            add(count(workApps.size, "app"))
            add(count(tasks.size, "task"))
        }
        val focusText = focus?.let {
            val at = DayRoutineRules.timeText(it.startMinutes, use24Hour)
            if (it.state == TimelineState.NOW) "Now: ${quote(it)}." else "Next: ${quote(it)} at $at."
        } ?: "No meetings or planner blocks left today."
        val dndText = when (dndOn) {
            true -> " Do Not Disturb is already on."
            false -> " Turn on Do Not Disturb to keep notifications quiet?"
            null -> ""
        }
        return WorkPlan(
            headline = "Work mode: ${parts.joinToString(" and ")}",
            detail = focusText + dndText,
            apps = workApps,
            tasks = tasks,
            focus = focus,
            routineStep = routineStep,
        )
    }

    // ================================================================================ helpers

    fun minutesOf(time: ZonedDateTime): Int = time.hour * 60 + time.minute

    private fun quote(item: TimelineItem) = if (item.source == TimelineSource.ALARM) "your alarm" else "“${item.title}”"

    private fun count(n: Int, noun: String) = "$n $noun${if (n == 1) "" else "s"}"
}
