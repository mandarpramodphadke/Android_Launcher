package com.ailauncher.domain.dayroutine

import java.time.DayOfWeek
import java.time.LocalDate

/*
 * DAILY_ROUTINE (1.16): the user's own day — wake up, gym, work, breaks, study, bed — on a
 * schedule per kind of day (weekdays, weekends, or any days the user picks), independent of any
 * calendar. Each step is ticked off on the day; the history is shown as a contribution grid
 * (one square per day, darker when more was done) with streaks.
 */

/** What a step is, for its icon and the templates. */
enum class StepKind(val label: String) {
    WAKE("Wake up"),
    EXERCISE("Exercise"),
    WORK("Work"),
    BREAK("Break"),
    STUDY("Study"),
    MEAL("Meal"),
    HOME("Home"),
    FREE("Free time"),
    BED("Bed"),
    OTHER("Other"),
    ;

    companion object {
        fun fromName(name: String?): StepKind = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

/** One step of a schedule: at [startMinutes] after midnight, for [durationMinutes] (0 = a moment). */
data class RoutineStep(
    val id: Long = 0,
    val title: String,
    val kind: StepKind = StepKind.OTHER,
    val startMinutes: Int,
    val durationMinutes: Int = 0,
) {
    val endMinutes: Int get() = startMinutes + durationMinutes
}

/** A schedule for some days of the week (e.g. Weekdays: Monday–Friday). */
data class DaySchedule(
    val id: Long = 0,
    val name: String,
    val days: Set<DayOfWeek>,
    val steps: List<RoutineStep> = emptyList(),
    /** A notification when each step starts (off unless the user turns it on). */
    val remind: Boolean = false,
    val createdAt: Long = 0,
)

/** How one day went: [done] of [total] steps (a day without a schedule has total 0). */
data class DayRecord(val date: LocalDate, val scheduleName: String, val total: Int, val done: Int) {
    val complete: Boolean get() = total > 0 && done >= total
    val fraction: Float get() = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
}

/** Where a step stands right now. */
enum class StepState { DONE, NOW, NEXT, LATER, MISSED }

data class StepView(val step: RoutineStep, val state: StepState, val doneAt: Long? = null)

/** Today's routine: the schedule that applies, its steps in order, and the progress. */
data class DayView(
    val date: LocalDate,
    val schedule: DaySchedule?,
    val steps: List<StepView>,
) {
    val total: Int get() = steps.size
    val done: Int get() = steps.count { it.state == StepState.DONE }
    val fraction: Float get() = if (total == 0) 0f else done.toFloat() / total
    val current: StepView? get() = steps.firstOrNull { it.state == StepState.NOW }
    val next: StepView? get() = steps.firstOrNull { it.state == StepState.NEXT }
}

/** One square of the contribution grid; [level] is -1 for "no routine that day", else 0..4. */
data class GridCell(val date: LocalDate, val level: Int, val record: DayRecord?)

data class RoutineStats(
    val currentStreak: Int,
    val longestStreak: Int,
    /** Steps done ÷ steps scheduled over the last [WINDOW_DAYS] days, 0..1 (null with nothing scheduled). */
    val completion: Float?,
    val perfectDays: Int,
    val trackedDays: Int,
) {
    companion object {
        const val WINDOW_DAYS = 30
    }
}

object DayRoutineRules {
    const val MAX_SCHEDULES = 7
    const val MAX_STEPS = 30
    const val MAX_NAME = 40
    const val MAX_TITLE = 40
    const val MAX_DURATION = 12 * 60
    const val MINUTES_PER_DAY = 24 * 60

    /** How far the grid goes back (GitHub shows a year; a phone fits about half). */
    const val GRID_WEEKS = 26

    /** Days a missed record is filled in for, at most (the grid's length and a bit). */
    const val BACKFILL_DAYS = 200

    val WEEKDAYS: Set<DayOfWeek> = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
    val WEEKEND: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    /** The schedule for [date] (each day of the week belongs to at most one schedule). */
    fun scheduleFor(date: LocalDate, schedules: List<DaySchedule>): DaySchedule? = schedules.firstOrNull { date.dayOfWeek in it.days }

    fun sorted(steps: List<RoutineStep>): List<RoutineStep> = steps.sortedWith(compareBy({ it.startMinutes }, { it.id }))

    /** Why [schedule] can't be saved, or null. [others] are the user's other schedules. */
    fun problem(schedule: DaySchedule, others: List<DaySchedule>): String? {
        if (schedule.name.isBlank()) return "Give the schedule a name."
        if (schedule.name.length > MAX_NAME) return "Use a shorter name ($MAX_NAME characters at most)."
        if (schedule.days.isEmpty()) return "Pick at least one day."
        val clash = others.filter { it.id != schedule.id }.firstNotNullOfOrNull { other ->
            schedule.days.intersect(other.days).minOrNull()?.let { day -> day to other }
        }
        if (clash != null) return "${dayName(clash.first)} is already in \"${clash.second.name}\". Take it out there first."
        if (schedule.steps.size > MAX_STEPS) return "A schedule can have $MAX_STEPS steps at most."
        return schedule.steps.firstNotNullOfOrNull(::stepProblem)
    }

    fun stepProblem(step: RoutineStep): String? = when {
        step.title.isBlank() -> "Give the step a name."
        step.title.length > MAX_TITLE -> "Use a shorter name ($MAX_TITLE characters at most)."
        step.startMinutes !in 0 until MINUTES_PER_DAY -> "Pick a time of day."
        step.durationMinutes !in 0..MAX_DURATION -> "A step can last up to 12 hours."
        else -> null
    }

    /**
     * Today's steps and where each stands at [nowMinutes]: done (ticked), now (started and not
     * over), next (the first one still to come), later, or missed (over and not ticked). A step
     * without a duration lasts until the next one starts.
     */
    fun dayView(date: LocalDate, schedule: DaySchedule?, done: Map<Long, Long>, nowMinutes: Int?): DayView {
        val steps = sorted(schedule?.steps.orEmpty())
        var nextAssigned = false
        val views = steps.mapIndexed { index, step ->
            val end = if (step.durationMinutes > 0) step.endMinutes else steps.getOrNull(index + 1)?.startMinutes ?: MINUTES_PER_DAY
            val state = when {
                step.id in done -> StepState.DONE
                // A day that isn't today: before it nothing is due, after it everything was missed.
                nowMinutes == null -> StepState.LATER
                nowMinutes < 0 -> StepState.LATER
                nowMinutes >= MINUTES_PER_DAY -> StepState.MISSED
                nowMinutes in step.startMinutes until end -> StepState.NOW
                nowMinutes >= end -> StepState.MISSED
                !nextAssigned -> StepState.NEXT.also { nextAssigned = true }
                else -> StepState.LATER
            }
            StepView(step, state, done[step.id])
        }
        return DayView(date, schedule, views)
    }

    /** -1: no routine that day; 0: nothing done; 1..4: up to half, three quarters, nearly all, all. */
    fun level(record: DayRecord?): Int = when {
        record == null || record.total <= 0 -> -1
        record.done <= 0 -> 0
        record.complete -> 4
        record.fraction >= 0.75f -> 3
        record.fraction >= 0.5f -> 2
        else -> 1
    }

    /**
     * The contribution grid: [weeks] columns ending with the week of [today], each a list of seven
     * days starting on [firstDay]. Days after today are left out (null).
     */
    fun grid(records: Map<LocalDate, DayRecord>, today: LocalDate, weeks: Int = GRID_WEEKS, firstDay: DayOfWeek = DayOfWeek.MONDAY): List<List<GridCell?>> {
        val offset = (today.dayOfWeek.value - firstDay.value + 7) % 7
        val lastWeekStart = today.minusDays(offset.toLong())
        val start = lastWeekStart.minusWeeks((weeks - 1).toLong())
        return (0 until weeks).map { w ->
            (0 until 7).map { d ->
                val date = start.plusDays((w * 7 + d).toLong())
                if (date.isAfter(today)) null else GridCell(date, level(records[date]), records[date])
            }
        }
    }

    /**
     * Streaks of complete days. Days without a routine don't break a streak; today counts once it
     * is complete, and doesn't break the streak while it is still going.
     */
    fun stats(records: Map<LocalDate, DayRecord>, today: LocalDate): RoutineStats {
        var current = 0
        var day = today
        var guard = 0
        while (guard++ < 3_660) {
            val r = records[day]
            when {
                r == null && day.isBefore(records.keys.minOrNull() ?: today) -> break
                r == null || r.total <= 0 -> Unit
                r.complete -> current++
                day == today -> Unit
                else -> break
            }
            day = day.minusDays(1)
        }
        var longest = 0
        var run = 0
        records.keys.sorted().forEach { d ->
            val r = records.getValue(d)
            when {
                r.total <= 0 -> Unit
                r.complete -> {
                    run++
                    longest = maxOf(longest, run)
                }
                d == today -> Unit
                else -> run = 0
            }
        }
        val window = records.filterKeys { !it.isAfter(today) && it.isAfter(today.minusDays(RoutineStats.WINDOW_DAYS.toLong())) }.values.filter { it.total > 0 }
        val total = window.sumOf { it.total }
        return RoutineStats(
            currentStreak = current,
            longestStreak = maxOf(longest, current),
            completion = if (total == 0) null else window.sumOf { it.done.coerceAtMost(it.total) }.toFloat() / total,
            perfectDays = window.count { it.complete },
            trackedDays = window.size,
        )
    }

    /**
     * The days whose record should be filled in (as nothing done) because the user didn't open
     * the routine on them: from the day after [lastRecorded] (or [since]) to the day before
     * [today], at most [BACKFILL_DAYS].
     */
    fun daysToBackfill(lastRecorded: LocalDate?, since: LocalDate, today: LocalDate): List<LocalDate> {
        val from = maxOf(lastRecorded?.plusDays(1) ?: since, since, today.minusDays(BACKFILL_DAYS.toLong()))
        if (!from.isBefore(today)) return emptyList()
        return generateSequence(from) { it.plusDays(1) }.takeWhile { it.isBefore(today) }.toList()
    }

    /** "7:00" or "19:30" (24 h) or "7:00 AM" (12 h). */
    fun timeText(minutes: Int, use24Hour: Boolean): String {
        val h = (minutes / 60) % 24
        val m = minutes % 60
        return if (use24Hour) "%d:%02d".format(java.util.Locale.ROOT, h, m) else "%d:%02d %s".format(java.util.Locale.ROOT, if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "AM" else "PM")
    }

    fun durationText(minutes: Int): String = when {
        minutes <= 0 -> ""
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }

    /** "Mon–Fri", "Sat, Sun", "Every day". */
    fun daysText(days: Set<DayOfWeek>): String = when {
        days.size == 7 -> "Every day"
        days == WEEKDAYS -> "Mon–Fri"
        days == WEEKEND -> "Sat, Sun"
        else -> days.sorted().joinToString(", ") { shortDay(it) }
    }

    fun shortDay(day: DayOfWeek): String = dayName(day).take(3)

    fun dayName(day: DayOfWeek): String = day.name.lowercase().replaceFirstChar { it.uppercase() }

    /** Two examples to start from; everything in them can be changed or deleted. */
    fun templates(): List<DaySchedule> = listOf(
        DaySchedule(
            name = "Weekdays",
            days = WEEKDAYS,
            steps = listOf(
                RoutineStep(title = "Wake up", kind = StepKind.WAKE, startMinutes = 6 * 60 + 30),
                RoutineStep(title = "Gym", kind = StepKind.EXERCISE, startMinutes = 7 * 60, durationMinutes = 60),
                RoutineStep(title = "Work", kind = StepKind.WORK, startMinutes = 9 * 60, durationMinutes = 3 * 60 + 30),
                RoutineStep(title = "Lunch break", kind = StepKind.BREAK, startMinutes = 12 * 60 + 30, durationMinutes = 45),
                RoutineStep(title = "Work", kind = StepKind.WORK, startMinutes = 13 * 60 + 15, durationMinutes = 4 * 60 + 15),
                RoutineStep(title = "Study", kind = StepKind.STUDY, startMinutes = 20 * 60, durationMinutes = 60),
                RoutineStep(title = "Bed", kind = StepKind.BED, startMinutes = 22 * 60 + 30),
            ),
        ),
        DaySchedule(
            name = "Weekends",
            days = WEEKEND,
            steps = listOf(
                RoutineStep(title = "Wake up", kind = StepKind.WAKE, startMinutes = 8 * 60),
                RoutineStep(title = "Run", kind = StepKind.EXERCISE, startMinutes = 8 * 60 + 30, durationMinutes = 45),
                RoutineStep(title = "Study", kind = StepKind.STUDY, startMinutes = 11 * 60, durationMinutes = 90),
                RoutineStep(title = "Free time", kind = StepKind.FREE, startMinutes = 15 * 60, durationMinutes = 3 * 60),
                RoutineStep(title = "Bed", kind = StepKind.BED, startMinutes = 23 * 60),
            ),
        ),
    )
}
