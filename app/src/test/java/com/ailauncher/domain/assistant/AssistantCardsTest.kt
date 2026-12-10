package com.ailauncher.domain.assistant

import com.ailauncher.domain.model.TodoItem
import com.ailauncher.domain.model.TodoPriority
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Test

/** DAILY_ASSISTANT: what the cards get, and what the model reads for a follow-up question. */
class AssistantCardsTest {

    private val step = NextStep(
        headline = "Do “Report” now",
        detail = "It's overdue.",
        current = null,
        next = TimelineItem(630, 660, "Stand-up", TimelineSource.EVENT, TimelineState.NEXT),
        freeMinutes = 90,
        task = TaskPick(TodoItem(7, "Report", null, "Work", TodoPriority.HIGH, null, false, 0, null), TaskReason.OVERDUE),
        timeline = listOf(
            TimelineItem(630, 660, "Stand-up", TimelineSource.EVENT, TimelineState.NEXT),
            TimelineItem(1080, null, "Pay rent", TimelineSource.REMINDER, TimelineState.LATER),
        ),
        routineDone = 3,
        routineTotal = 8,
        routineMissed = 1,
    )

    @Test
    fun theTimelineCardCarriesTheItemsAndTheSuggestedTask() {
        val display = AssistantCards.nextStepDisplay(step, use24Hour = true)
        assertThat(display.text("kind")).isEqualTo(AssistantCards.TIMELINE)
        assertThat(display.text("free")).isEqualTo("1 h 30 min")
        assertThat(display.text("routine")).isEqualTo("3 of 8 routine steps done")
        assertThat(display.text("missed")).isEqualTo("1 routine step not ticked off")
        val task = display["task"]!!.jsonObject
        assertThat(task.text("id")).isEqualTo("7")
        assertThat(task.text("reason")).isEqualTo("It's overdue")
        val items = (display["items"] as JsonArray).map { it.jsonObject }
        assertThat(items.map { listOf(it.text("time"), it.text("end"), it.text("title"), it.text("source"), it.text("state")) }).containsExactly(
            listOf("10:30", "11:00", "Stand-up", "event", "next"),
            listOf("18:00", null, "Pay rent", "reminder", "later"),
        ).inOrder()
    }

    @Test
    fun theModelGetsACompactSummary() {
        val data = AssistantCards.nextStepData(step, use24Hour = false)
        assertThat(data.text("suggestion")).isEqualTo("Do “Report” now")
        assertThat(data.text("task")).isEqualTo("Report")
        assertThat((data["rest_of_today"] as JsonArray).map { it.jsonPrimitive.content })
            .containsExactly("10:30 AM Stand-up (event, next)", "6:00 PM Pay rent (reminder, later)").inOrder()
        // No ids or package names for the model.
        assertThat(data.toString()).doesNotContain("\"id\"")
    }

    @Test
    fun theDeviceCardShowsEveryReadingAndTheProblems() {
        val data = buildJsonObject {
            put("topic", "overview")
            put("battery", "64%, discharging")
            put("memory", "2.1 GB of 8 GB free (moderate pressure)")
            put("running_for", "3 days 4 h")
            put("note", "for the model only")
            putJsonArray("problems") { add("The phone is hot (41 °C).") }
            put("all_good", false)
        }
        val card = AssistantCards.deviceDisplay("phone health", data)!!
        assertThat(card.text("kind")).isEqualTo(AssistantCards.DEVICE)
        assertThat(card.text("title")).isEqualTo("Phone health")
        val rows = (card["rows"] as JsonArray).map { it.jsonObject.text("label") to it.jsonObject.text("value") }
        assertThat(rows).containsExactly(
            "Battery" to "64%, discharging",
            "Memory" to "2.1 GB of 8 GB free (moderate pressure)",
            "Running for" to "3 days 4 h",
        ).inOrder()
        assertThat((card["problems"] as JsonArray).map { it.jsonPrimitive.content }).containsExactly("The phone is hot (41 °C).")
        assertThat(card.text("all_good")).isEqualTo("false")
        assertThat(AssistantCards.deviceDisplay("cpu", null)).isNull()
        assertThat(AssistantCards.deviceDisplay("cpu", buildJsonObject { put("topic", "cpu") })).isNull()
    }

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.content
}
