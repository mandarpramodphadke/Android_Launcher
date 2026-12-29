package com.ailauncher.domain.dayroutine

import com.ailauncher.domain.search.FuzzyMatcher
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/*
 * ROUTINE_ASSISTANT (1.34): the assistant reads and changes the Daily routine (the user's own
 * schedules in AI Launcher), not the calendar. Everything here is pure: the executor reads the
 * schedules, asks for an edit and saves what comes back, so the routine screen, its widget and its
 * reminders follow the change like any edit made by hand.
 */

/** What an edit does to a step. */
enum class RoutineChange { ADD, CHANGE, REMOVE }

data class RoutineEdit(
    val change: RoutineChange,
    /** The days asked for ("weekdays", "Saturday", "every day"); null = the schedule for today. */
    val days: Set<DayOfWeek>? = null,
    /** The step to add, or the step to change or remove (found by name). */
    val title: String,
    /** Minutes after midnight. */
    val startMinutes: Int? = null,
    val durationMinutes: Int? = null,
    /** CHANGE: the step's new name. */
    val newTitle: String? = null,
)

sealed interface RoutineEditOutcome {
    /**
     * Save [schedules] (id 0: a schedule made for this step). [before] is the step as it was
     * (CHANGE, REMOVE) and [after] as it is now (ADD, CHANGE).
     */
    data class Save(
        val schedules: List<DaySchedule>,
        val before: RoutineStep?,
        val after: RoutineStep?,
        val message: String,
    ) : RoutineEditOutcome

    /** Nothing was changed; [message] says why or what is needed ([notFound]: no such step). */
    data class Problem(val message: String, val notFound: Boolean = false) : RoutineEditOutcome
}

object RoutineEdits {

    /**
     * The schedules [days] means: today's when null; else the one with exactly those days, else
     * every schedule that has any of them ("every day" with Weekdays and Weekends: both).
     */
    fun targets(schedules: List<DaySchedule>, days: Set<DayOfWeek>?, today: LocalDate): List<DaySchedule> {
        if (days == null) return listOfNotNull(DayRoutineRules.scheduleFor(today, schedules))
        schedules.firstOrNull { it.days == days }?.let { return listOf(it) }
        return schedules.filter { schedule -> schedule.days.any(days::contains) }
    }

    fun apply(edit: RoutineEdit, schedules: List<DaySchedule>, today: LocalDate, use24Hour: Boolean): RoutineEditOutcome = when (edit.change) {
        RoutineChange.ADD -> add(edit, schedules, today, use24Hour)
        RoutineChange.CHANGE, RoutineChange.REMOVE -> changeOrRemove(edit, schedules, today, use24Hour)
    }

    private fun add(edit: RoutineEdit, schedules: List<DaySchedule>, today: LocalDate, use24Hour: Boolean): RoutineEditOutcome {
        val title = cleanTitle(edit.title) ?: return RoutineEditOutcome.Problem("What should the step be called?")
        val start = edit.startMinutes ?: return RoutineEditOutcome.Problem("What time should “$title” start?")
        val duration = edit.durationMinutes ?: 0
        val step = RoutineStep(title = title, kind = kindFor(title), startMinutes = start, durationMinutes = duration)
        DayRoutineRules.stepProblem(step)?.let { return RoutineEditOutcome.Problem(it) }
        val existing = targets(schedules, edit.days, today)
        val made = existing.isEmpty()
        val into = existing.ifEmpty {
            if (schedules.size >= DayRoutineRules.MAX_SCHEDULES) {
                return RoutineEditOutcome.Problem("You have ${DayRoutineRules.MAX_SCHEDULES} schedules already. Say which one to add “$title” to.")
            }
            listOf(
                newSchedule(edit.days, schedules, today)
                    ?: return RoutineEditOutcome.Problem("Every day already has a schedule. Say which one to add “$title” to, e.g. “to my weekday routine”."),
            )
        }
        val fresh = into.filterNot { schedule -> schedule.steps.any { it.title.equals(title, ignoreCase = true) && it.startMinutes == start } }
        if (fresh.isEmpty()) return RoutineEditOutcome.Problem("“$title” at ${DayRoutineRules.timeText(start, use24Hour)} is already in ${names(into)}.")
        val updated = fresh.map { it.copy(steps = DayRoutineRules.sorted(it.steps + step)) }
        updated.firstNotNullOfOrNull { DayRoutineRules.problem(it, schedules) }?.let { return RoutineEditOutcome.Problem(it) }
        val note = if (made) " (a new schedule for ${DayRoutineRules.daysText(updated.single().days)})" else ""
        return RoutineEditOutcome.Save(updated, null, step, "Added “$title” at ${whenText(step, use24Hour)} to ${names(updated)}$note")
    }

    private fun changeOrRemove(edit: RoutineEdit, schedules: List<DaySchedule>, today: LocalDate, use24Hour: Boolean): RoutineEditOutcome {
        val name = cleanTitle(edit.title) ?: return RoutineEditOutcome.Problem("Which step?")
        val found = find(name, schedules, edit.days, today)
        if (found is Found.Several) {
            return RoutineEditOutcome.Problem(
                "“${found.title}” is in ${names(found.schedules)}. Say which one, e.g. “in my ${found.schedules.first().name.lowercase(Locale.getDefault())} routine”.",
            )
        }
        val matches = (found as? Found.In)?.matches.orEmpty()
        if (matches.isEmpty()) {
            return RoutineEditOutcome.Problem(
                when {
                    schedules.isEmpty() -> "Your Daily routine has no schedules yet."
                    edit.days == null && DayRoutineRules.scheduleFor(today, schedules) == null -> "There's no routine for today, and no other schedule has “$name”."
                    else -> "There's no step called “$name” in your routine."
                },
                notFound = true,
            )
        }
        val before = matches.first().second
        if (edit.change == RoutineChange.REMOVE) {
            val updated = matches.map { (schedule, step) -> schedule.copy(steps = schedule.steps.minusElement(step)) }
            return RoutineEditOutcome.Save(updated, before, null, "Removed “${before.title}” from ${names(updated)}")
        }
        val renamed = cleanTitle(edit.newTitle)?.takeIf { it != before.title }
        if (edit.startMinutes == null && edit.durationMinutes == null && renamed == null) {
            return RoutineEditOutcome.Problem("What should change about “${before.title}”: its time, how long it lasts or its name?")
        }
        fun changed(step: RoutineStep) = step.copy(
            title = renamed ?: step.title,
            kind = if (renamed != null && step.kind == StepKind.OTHER) kindFor(renamed) else step.kind,
            startMinutes = edit.startMinutes ?: step.startMinutes,
            durationMinutes = edit.durationMinutes ?: step.durationMinutes,
        )
        val after = changed(before)
        DayRoutineRules.stepProblem(after)?.let { return RoutineEditOutcome.Problem(it) }
        val updated = matches.map { (schedule, step) ->
            val index = schedule.steps.indexOf(step)
            schedule.copy(steps = DayRoutineRules.sorted(schedule.steps.toMutableList().also { it[index] = changed(step) }))
        }
        updated.firstNotNullOfOrNull { DayRoutineRules.problem(it, schedules) }?.let { return RoutineEditOutcome.Problem(it) }
        val what = listOfNotNull(
            renamed?.let { "now called “$it”" },
            edit.startMinutes?.takeIf { it != before.startMinutes }?.let { "now at ${DayRoutineRules.timeText(it, use24Hour)}" },
            edit.durationMinutes?.takeIf { it != before.durationMinutes }?.let {
                if (it > 0) "now ${DayRoutineRules.durationText(it)} long" else "no set length now"
            },
        ).ifEmpty { listOf("no change needed") }.joinToString(", ")
        return RoutineEditOutcome.Save(updated, before, after, "Changed “${before.title}” in ${names(updated)}: $what")
    }

    private sealed interface Found {
        data class In(val matches: List<Pair<DaySchedule, RoutineStep>>) : Found
        data class Several(val title: String, val schedules: List<DaySchedule>) : Found
    }

    /**
     * The step called [name]: with no days, in today's schedule, else in the only schedule that
     * has it; with days, in every schedule those days cover that has it.
     */
    private fun find(name: String, schedules: List<DaySchedule>, days: Set<DayOfWeek>?, today: LocalDate): Found {
        if (days != null) {
            return Found.In(targets(schedules, days, today).mapNotNull { schedule -> step(schedule, name)?.let { schedule to it } })
        }
        DayRoutineRules.scheduleFor(today, schedules)?.let { schedule ->
            step(schedule, name)?.let { return Found.In(listOf(schedule to it)) }
        }
        val matches = schedules.mapNotNull { schedule -> step(schedule, name)?.let { schedule to it } }
        return if (matches.size > 1) Found.Several(matches.first().second.title, matches.map { it.first }) else Found.In(matches)
    }

    /**
     * The step of [schedule] called [name]: the same name, else one whose name starts the same way
     * ("lunch" → "Lunch break"), else one whose name is in it ("my gym session" → "Gym").
     */
    fun step(schedule: DaySchedule, name: String): RoutineStep? {
        val wanted = name.trim()
        schedule.steps.firstOrNull { it.title.equals(wanted, ignoreCase = true) }?.let { return it }
        FuzzyMatcher.rank(wanted, schedule.steps) { listOf(it.title) }.firstOrNull()
            ?.takeIf { it.second >= FuzzyMatcher.CONFIDENT_MATCH }?.let { return it.first }
        val words = " ${FuzzyMatcher.normalize(wanted)} "
        return schedule.steps
            .filter { step -> FuzzyMatcher.normalize(step.title).let { it.isNotEmpty() && words.contains(" $it ") } }
            .maxByOrNull { it.title.length }
    }

    /** A schedule for [days] (or today's kind of day), leaving out days another schedule already has. */
    private fun newSchedule(days: Set<DayOfWeek>?, schedules: List<DaySchedule>, today: LocalDate): DaySchedule? {
        val wanted = days ?: if (today.dayOfWeek in DayRoutineRules.WEEKEND) DayRoutineRules.WEEKEND else DayRoutineRules.WEEKDAYS
        val free = wanted - schedules.flatMap { it.days }.toSet()
        if (free.isEmpty()) return null
        return DaySchedule(name = nameFor(free), days = free)
    }

    /** "Weekdays", "Weekends", "Every day", "Mondays", "Mon, Wed". */
    fun nameFor(days: Set<DayOfWeek>): String = when {
        days.size == 7 -> "Every day"
        days == DayRoutineRules.WEEKDAYS -> "Weekdays"
        days == DayRoutineRules.WEEKEND -> "Weekends"
        days.size == 1 -> DayRoutineRules.dayName(days.single()) + "s"
        else -> DayRoutineRules.daysText(days)
    }.take(DayRoutineRules.MAX_NAME)

    /** What a step is, from its name ("Gym" is exercise, "Lunch" a meal). */
    fun kindFor(title: String): StepKind {
        val t = title.lowercase(Locale.ROOT)
        return KINDS.firstOrNull { (_, words) -> words.containsMatchIn(t) }?.first ?: StepKind.OTHER
    }

    /** "7:00 AM for 1 h", or "7:00 AM" for a step without a length. */
    fun whenText(step: RoutineStep, use24Hour: Boolean): String {
        val start = DayRoutineRules.timeText(step.startMinutes, use24Hour)
        return if (step.durationMinutes > 0) "$start for ${DayRoutineRules.durationText(step.durationMinutes)}" else start
    }

    /** "Weekdays", "Weekdays and Weekends". */
    fun names(schedules: List<DaySchedule>): String = when (schedules.size) {
        0 -> "your routine"
        1 -> schedules.single().name
        else -> schedules.dropLast(1).joinToString(", ") { it.name } + " and " + schedules.last().name
    }

    private val KINDS = listOf(
        StepKind.WAKE to Regex("""\b(wake|waking|get up|rise)\b"""),
        StepKind.BED to Regex("""\b(bed|bedtime|sleep|nap)\b"""),
        StepKind.EXERCISE to Regex("""\b(gym|workout|work out|exercise|run|running|jog|jogging|walk|yoga|swim|swimming|cycle|cycling|training|sport|sports|cricket|football|stretch|stretching)\b"""),
        StepKind.MEAL to Regex("""\b(breakfast|lunch|dinner|supper|meal|eat|brunch|snack)\b"""),
        StepKind.BREAK to Regex("""\b(break|tea|coffee|rest|pause)\b"""),
        StepKind.STUDY to Regex("""\b(study|studying|read|reading|learn|learning|homework|revise|revision|class|course|practice|lecture)\b"""),
        StepKind.WORK to Regex("""\b(work|office|meeting|meetings|job|commute|shift|emails?)\b"""),
        StepKind.HOME to Regex("""\b(home|chores|cook|cooking|clean|cleaning|laundry|shopping|groceries|family)\b"""),
        StepKind.FREE to Regex("""\b(free|relax|tv|games?|gaming|hobby|music|friends)\b"""),
    )

    private fun cleanTitle(text: String?): String? =
        text?.trim()?.trim('"', '“', '”', '\'', '‘', '’', '.', ',')?.trim()?.take(DayRoutineRules.MAX_TITLE)?.trim()
            ?.takeIf { it.isNotEmpty() }?.replaceFirstChar { it.titlecase(Locale.getDefault()) }
}

/** Days named in words. */
object RoutineDays {
    /**
     * "weekdays", "the weekend", "every day", "Monday", "mondays and fridays", "tomorrow"; null when
     * no day is named (or "today"). [abbreviations] also reads "Mon", "Sat, Sun" (for a tool's
     * argument, not for free text where "sat" and "sun" are ordinary words).
     */
    fun parse(text: String?, today: LocalDate, abbreviations: Boolean = false): Set<DayOfWeek>? {
        val t = text?.lowercase(Locale.ROOT)?.trim().orEmpty()
        if (t.isEmpty()) return null
        if (TOMORROW.containsMatchIn(t)) return setOf(today.plusDays(1).dayOfWeek)
        if (EVERY_DAY.containsMatchIn(t)) return DayOfWeek.entries.toSet()
        val days = mutableSetOf<DayOfWeek>()
        if (WEEKDAYS.containsMatchIn(t)) days += DayRoutineRules.WEEKDAYS
        if (WEEKEND.containsMatchIn(t)) days += DayRoutineRules.WEEKEND
        DAY.findAll(t).forEach { m -> NAMES[m.groupValues[1]]?.let(days::add) }
        if (abbreviations) SHORT.findAll(t).forEach { m -> NAMES[m.groupValues[1].take(3)]?.let(days::add) }
        return days.takeIf { it.isNotEmpty() }
    }

    /** Words [parse] reads back as exactly [days]: "every day", "weekdays", "the weekend", "mondays and fridays". */
    fun phrase(days: Set<DayOfWeek>): String = when {
        days.size == 7 -> "every day"
        days == DayRoutineRules.WEEKDAYS -> "weekdays"
        days == DayRoutineRules.WEEKEND -> "the weekend"
        else -> days.sorted().map { DayRoutineRules.dayName(it).lowercase(Locale.ROOT) + "s" }.let { names ->
            if (names.size == 1) names.single() else names.dropLast(1).joinToString(", ") + " and " + names.last()
        }
    }

    private val TOMORROW = Regex("""\btomorrow\b""")
    private val EVERY_DAY = Regex("""\b(every\s*day|all\s+days|each\s+day|all\s+week|daily\s+schedule)\b""")
    private val WEEKDAYS = Regex("""\b(week\s*days?|working\s+days?|work\s*days?|mon(day)?\s*(to|-|–|through)\s*fri(day)?)\b""")
    private val WEEKEND = Regex("""\bweek\s*ends?\b""")
    private val DAY = Regex("""\b(mon|tues|wednes|thurs|fri|satur|sun)days?\b""")
    private val SHORT = Regex("""\b(mon|tue|tues|wed|thu|thur|thurs|fri|sat|sun)\b""")
    private val NAMES = mapOf(
        "mon" to DayOfWeek.MONDAY, "tues" to DayOfWeek.TUESDAY, "tue" to DayOfWeek.TUESDAY, "wednes" to DayOfWeek.WEDNESDAY,
        "wed" to DayOfWeek.WEDNESDAY, "thurs" to DayOfWeek.THURSDAY, "thu" to DayOfWeek.THURSDAY, "fri" to DayOfWeek.FRIDAY,
        "satur" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY, "sun" to DayOfWeek.SUNDAY,
    )
}
