package com.ailauncher.domain.dayroutine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/**
 * ROUTINE_ASSISTANT (1.34): what manage_routine shows in chat (one section per schedule, its
 * steps and today's progress) and tells the model (short lines), and the request "Undo" sends.
 */
object RoutineCards {
    const val KIND = "routine"

    /** 1.35: "organize my routine" needs the day's start and end; the card asks. */
    const val STATUS_ASK = "needs_day_window"

    /** 1.35: the organized routine, shown and not saved yet (Apply saves it). */
    const val STATUS_PREVIEW = "preview"

    /** What the Apply and Undo buttons under an organized routine send. */
    const val APPLY_REQUEST = "Apply the organized routine"
    const val UNDO_ORGANIZE_REQUEST = "Undo organizing my routine"

    /**
     * One schedule as the card shows it; [view] adds today's ticks, [changed] marks the step just
     * edited, and [marked] the steps an organized routine added or moved.
     */
    fun section(
        schedule: DaySchedule,
        use24Hour: Boolean,
        view: DayView? = null,
        changed: RoutineStep? = null,
        marked: List<RoutineStep> = emptyList(),
    ): JsonObject = buildJsonObject {
        put("name", schedule.name)
        put("days", DayRoutineRules.daysText(schedule.days))
        view?.let { put("progress", "${it.done} of ${it.total} done today") }
        val states = view?.steps?.associate { it.step.id to it.state }.orEmpty()
        putJsonArray("steps") {
            DayRoutineRules.sorted(schedule.steps).forEach { step ->
                addJsonObject {
                    put("time", DayRoutineRules.timeText(step.startMinutes, use24Hour))
                    if (step.durationMinutes > 0) put("length", DayRoutineRules.durationText(step.durationMinutes))
                    put("title", step.title)
                    put("kind", step.kind.name)
                    states[step.id]?.let { put("state", it.name.lowercase(Locale.ROOT)) }
                    val isMarked = marked.any { it.title == step.title && it.startMinutes == step.startMinutes }
                    if (isMarked || (changed != null && step.title == changed.title && step.startMinutes == changed.startMinutes)) put("changed", true)
                }
            }
        }
    }

    /**
     * The card: [sections], then [notes] (what organizing changed), [ask] with [replies] to tap,
     * and the [apply] and [undo] requests.
     */
    fun display(
        sections: List<JsonObject>,
        undo: String? = null,
        notes: List<String> = emptyList(),
        apply: String? = null,
        ask: String? = null,
        replies: List<String> = emptyList(),
        holidays: List<JsonObject> = emptyList(),
        holidaysTitle: String? = null,
    ): JsonObject = buildJsonObject {
        put("kind", KIND)
        ask?.let { put("ask", it) }
        if (replies.isNotEmpty()) putJsonArray("replies") { replies.forEach { add(it) } }
        // ROUTINE_HOLIDAYS: holidays above the schedules (a holiday today means no schedule).
        holidaysTitle?.let { put("holidaysTitle", it) }
        if (holidays.isNotEmpty()) putJsonArray("holidays") { holidays.forEach { add(it) } }
        putJsonArray("schedules") { sections.forEach { add(it) } }
        if (notes.isNotEmpty()) putJsonArray("notes") { notes.forEach { add(it) } }
        apply?.let { put("apply", it) }
        undo?.let { put("undo", it) }
    }

    /** ROUTINE_HOLIDAYS (1.38): one holiday as the card shows it; [changed] marks the one just added or changed. */
    fun holiday(holiday: RoutineHoliday, today: LocalDate, changed: Boolean = false): JsonObject = buildJsonObject {
        put("name", holiday.label)
        put("dates", DayRoutineRules.datesText(holiday, today))
        DayRoutineRules.whenText(holiday, today)?.let { put("when", it) }
        put("days", holiday.days)
        if (changed) put("changed", true)
    }

    /** For the model: "Sat 2 Jan: Diwali (tomorrow)". */
    fun holidayData(holidays: List<RoutineHoliday>, today: LocalDate, status: String, message: String? = null): JsonObject = buildJsonObject {
        put("status", status)
        message?.let { put("note", it) }
        putJsonArray("holidays") {
            holidays.forEach { h ->
                add(DayRoutineRules.datesText(h, today) + ": " + h.label + (DayRoutineRules.whenText(h, today)?.let { " ($it)" } ?: ""))
            }
        }
    }

    /** What "Undo" sends after a holiday was added: "Remove the holiday on Sat 2 Jan". */
    fun undoHoliday(holiday: RoutineHoliday, today: LocalDate): String =
        if (holiday.days == 1L) "Remove the holiday on ${DayRoutineRules.datesText(holiday, today)}" else "Remove the holidays ${DayRoutineRules.datesText(holiday, today)}"

    /** What "Undo" sends after a holiday was removed: "Mark Sat 2 Jan as a holiday for Diwali". */
    fun undoRemovedHoliday(holiday: RoutineHoliday, today: LocalDate): String {
        val what = if (holiday.days == 1L) "as a holiday" else "as holidays"
        val name = if (holiday.name.isBlank()) "" else " for ${holiday.name.trim()}"
        return "Mark ${DayRoutineRules.datesText(holiday, today)} $what$name"
    }

    /**
     * Requests to tap when the day's times are missing: "Organize my routine for weekdays from
     * 6:30 AM to 10:30 PM", around the wake-up or bedtime the routine already has.
     */
    fun dayWindowReplies(days: Set<DayOfWeek>?, wake: Int?, bed: Int?): List<String> {
        fun time(minutes: Int) = DayRoutineRules.timeText(Math.floorMod(minutes, DayRoutineRules.MINUTES_PER_DAY), use24Hour = false)
        val where = days?.let { " for ${RoutineDays.phrase(it)}" }.orEmpty()
        val pairs = when {
            wake != null -> listOf(16 * 60, 16 * 60 + 30, 17 * 60).map { wake to wake + it }
            bed != null -> listOf(17 * 60, 16 * 60 + 30, 16 * 60).map { bed - it to bed }
            else -> listOf(6 * 60 to 22 * 60, 6 * 60 + 30 to 22 * 60 + 30, 7 * 60 to 23 * 60)
        }
        return pairs.map { (from, to) -> "Organize my routine$where from ${time(from)} to ${time(to)}" }
    }

    /** For the model: each schedule's steps as "07:00 Gym (1 h, done)". */
    fun data(
        schedules: List<Pair<DaySchedule, DayView?>>,
        use24Hour: Boolean,
        status: String? = null,
        notes: List<String> = emptyList(),
    ): JsonObject = buildJsonObject {
        status?.let { put("status", it) }
        if (notes.isNotEmpty()) putJsonArray("changes") { notes.forEach { add(it) } }
        putJsonArray("schedules") {
            schedules.forEach { (schedule, view) ->
                val states = view?.steps?.associate { it.step.id to it.state }.orEmpty()
                addJsonObject {
                    put("name", schedule.name)
                    put("days", DayRoutineRules.daysText(schedule.days))
                    view?.let { put("today", "${it.done} of ${it.total} done") }
                    putJsonArray("steps") {
                        DayRoutineRules.sorted(schedule.steps).forEach { step ->
                            val notes = listOfNotNull(
                                DayRoutineRules.durationText(step.durationMinutes).takeIf { it.isNotEmpty() },
                                states[step.id]?.name?.lowercase(Locale.ROOT),
                            )
                            add(DayRoutineRules.timeText(step.startMinutes, use24Hour) + " " + step.title + if (notes.isEmpty()) "" else " (${notes.joinToString(", ")})")
                        }
                    }
                }
            }
        }
    }

    /**
     * The request that puts the routine back ("Remove “Gym” from my routine for weekdays"), read
     * by the quick commands like anything typed; null when one request can't (several changes).
     */
    fun undo(change: RoutineChange, before: RoutineStep?, after: RoutineStep?, days: Set<DayOfWeek>): String? {
        val where = "my routine for ${RoutineDays.phrase(days)}"
        fun time(minutes: Int) = DayRoutineRules.timeText(minutes, use24Hour = false)
        return when (change) {
            RoutineChange.ADD -> after?.let { "Remove “${it.title}” from $where" }
            RoutineChange.REMOVE -> before?.let {
                val length = if (it.durationMinutes > 0) " for ${it.durationMinutes} minutes" else ""
                "Add “${it.title}” at ${time(it.startMinutes)}$length to $where"
            }
            RoutineChange.CHANGE -> {
                if (before == null || after == null) return null
                val renamed = before.title != after.title
                val moved = before.startMinutes != after.startMinutes
                val resized = before.durationMinutes != after.durationMinutes
                when {
                    renamed && !moved && !resized -> "Rename “${after.title}” to “${before.title}” in $where"
                    moved && !renamed && !resized -> "Move “${after.title}” to ${time(before.startMinutes)} in $where"
                    resized && !renamed && !moved && before.durationMinutes > 0 -> "Make “${after.title}” ${before.durationMinutes} minutes in $where"
                    else -> null
                }
            }
        }
    }
}
