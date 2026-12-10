package com.ailauncher.domain.assistant

import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.model.TodoItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.util.Locale

/**
 * DAILY_ASSISTANT (1.21): what the daily tools return. `data` is the compact JSON the model reads
 * when the user asks a follow-up question; `display` is the chat card's payload (never sent to the
 * model): timeline items, app keys and to-do ids for the card's buttons.
 */
object AssistantCards {
    const val TIMELINE = "timeline"
    const val WORK_MODE = "work_mode"
    const val DEVICE = "device"

    /** Rows a device card shows at most. */
    const val MAX_DEVICE_ROWS = 8

    // ================================================================================ next step

    fun nextStepData(step: NextStep, use24Hour: Boolean): JsonObject = buildJsonObject {
        put("suggestion", step.headline)
        put("why", step.detail)
        step.task?.let { put("task", it.todo.title) }
        step.freeMinutes?.let { put("free_time", DayRoutineRules.durationText(it).ifEmpty { "none" }) }
        if (step.routineTotal > 0) put("routine", "${step.routineDone} of ${step.routineTotal} steps done")
        putJsonArray("rest_of_today") {
            step.timeline.forEach { add("${clock(it, use24Hour)} ${it.title} (${it.source.wire}, ${it.state.wire})") }
        }
    }

    fun nextStepDisplay(step: NextStep, use24Hour: Boolean): JsonObject = buildJsonObject {
        put("kind", TIMELINE)
        put("headline", step.headline)
        put("detail", step.detail)
        step.task?.let { pick ->
            putJsonObject("task") {
                put("id", pick.todo.id)
                put("title", pick.todo.title)
                put("reason", pick.reason.text)
            }
        }
        step.freeMinutes?.takeIf { it > 0 }?.let { put("free", DayRoutineRules.durationText(it)) }
        if (step.routineTotal > 0) put("routine", "${step.routineDone} of ${step.routineTotal} routine steps done")
        if (step.routineMissed > 0) put("missed", "${step.routineMissed} routine step${if (step.routineMissed == 1) "" else "s"} not ticked off")
        putJsonArray("items") { step.timeline.forEach { add(item(it, use24Hour)) } }
    }

    // ================================================================================ work mode

    fun workData(plan: WorkPlan, use24Hour: Boolean, dndOn: Boolean?): JsonObject = buildJsonObject {
        put("summary", plan.headline)
        putJsonArray("apps") { plan.apps.forEach { add(it.label) } }
        putJsonArray("tasks") { plan.tasks.forEach { add(it.title) } }
        plan.focus?.let { put("focus", "${clock(it, use24Hour)} ${it.title} (${it.state.wire})") }
        plan.routineStep?.let { put("routine_step", "${clock(it, use24Hour)} ${it.title}") }
        put("do_not_disturb", when (dndOn) { true -> "on"; false -> "off"; null -> "unknown" })
    }

    fun workDisplay(plan: WorkPlan, use24Hour: Boolean, dndOn: Boolean?): JsonObject = buildJsonObject {
        put("kind", WORK_MODE)
        put("headline", plan.headline)
        put("detail", plan.detail)
        putJsonArray("apps") {
            plan.apps.forEach { app ->
                add(
                    buildJsonObject {
                        put("componentKey", app.componentKey)
                        put("packageName", app.packageName)
                        put("label", app.label)
                    },
                )
            }
        }
        putJsonArray("tasks") { plan.tasks.forEach { add(task(it)) } }
        plan.focus?.let { put("focus", item(it, use24Hour)) }
        plan.routineStep?.let { put("routine_step", item(it, use24Hour)) }
        put("dnd", when (dndOn) { true -> "on"; false -> "off"; null -> "unknown" })
    }

    // ================================================================================ device

    /**
     * A card of get_system_health's readings: each reading as a row ("Memory: 3.1 GB free …"),
     * the problems found and the tips. Null when there is nothing to show.
     */
    fun deviceDisplay(topicLabel: String, data: JsonObject?): JsonObject? {
        data ?: return null
        val rows = data.entries
            .filter { (key, value) -> key !in SKIPPED && value is JsonPrimitive && value.isString }
            .mapNotNull { (key, value) -> (value as JsonPrimitive).contentOrNull?.let { key to it } }
            .take(MAX_DEVICE_ROWS)
        if (rows.isEmpty()) return null
        return buildJsonObject {
            put("kind", DEVICE)
            put("title", topicLabel.replaceFirstChar { it.titlecase(Locale.getDefault()) })
            putJsonArray("rows") {
                rows.forEach { (key, value) ->
                    add(
                        buildJsonObject {
                            put("label", label(key))
                            put("value", value)
                        },
                    )
                }
            }
            putJsonArray("problems") { strings(data["problems"]).forEach { add(it) } }
            putJsonArray("tips") { strings(data["tips"]).take(3).forEach { add(it) } }
            (data["all_good"] as? JsonPrimitive)?.contentOrNull?.let { put("all_good", it == "true") }
        }
    }

    /** "running_for" → "Running for". */
    fun label(key: String): String = key.replace('_', ' ').trim().replaceFirstChar { it.titlecase(Locale.getDefault()) }

    // ================================================================================ helpers

    private val SKIPPED = setOf("topic", "note", "usage_percent", "per_app_battery", "all_good")

    private fun strings(element: kotlinx.serialization.json.JsonElement?): List<String> =
        (element as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()

    private fun clock(item: TimelineItem, use24Hour: Boolean) = DayRoutineRules.timeText(item.startMinutes, use24Hour)

    private fun item(item: TimelineItem, use24Hour: Boolean) = buildJsonObject {
        put("time", clock(item, use24Hour))
        item.endMinutes?.takeIf { it > item.startMinutes && it < DayRoutineRules.MINUTES_PER_DAY }?.let { put("end", DayRoutineRules.timeText(it, use24Hour)) }
        put("title", item.title)
        put("source", item.source.wire)
        put("state", item.state.wire)
    }

    private fun task(todo: TodoItem) = buildJsonObject {
        put("id", todo.id)
        put("title", todo.title)
        put("list", todo.listName)
        put("priority", todo.priority.name.lowercase(Locale.ROOT))
    }
}
