package com.ailauncher.domain.dayroutine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.DayOfWeek
import java.util.Locale

/**
 * ROUTINE_ASSISTANT (1.34): what manage_routine shows in chat (one section per schedule, its
 * steps and today's progress) and tells the model (short lines), and the request "Undo" sends.
 */
object RoutineCards {
    const val KIND = "routine"

    /** One schedule as the card shows it; [view] adds today's ticks, [changed] marks the step just edited. */
    fun section(schedule: DaySchedule, use24Hour: Boolean, view: DayView? = null, changed: RoutineStep? = null): JsonObject = buildJsonObject {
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
                    if (changed != null && step.title == changed.title && step.startMinutes == changed.startMinutes) put("changed", true)
                }
            }
        }
    }

    fun display(sections: List<JsonObject>, undo: String? = null): JsonObject = buildJsonObject {
        put("kind", KIND)
        putJsonArray("schedules") { sections.forEach { add(it) } }
        undo?.let { put("undo", it) }
    }

    /** For the model: each schedule's steps as "07:00 Gym (1 h, done)". */
    fun data(schedules: List<Pair<DaySchedule, DayView?>>, use24Hour: Boolean, status: String? = null): JsonObject = buildJsonObject {
        status?.let { put("status", it) }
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
