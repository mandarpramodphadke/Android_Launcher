package com.ailauncher.domain.ai

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * ROUTINE_HOLIDAYS (1.38): "tomorrow is a holiday" and the like are worked out on the phone;
 * questions and other requests are left to the model; nothing changes with the feature off.
 */
class HolidayPhrasesTest {

    private val today = LocalDate.of(2026, 12, 3) // Thursday
    private val phrases = HolidayPhrases { today }
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 3, 10, 0, 0, 0, zone)

    private fun day(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day)

    private fun add(text: String, start: LocalDate, end: LocalDate = start, name: String? = null) = check(text, RoutineAction.ADD_HOLIDAY, start, end, name)
    private fun remove(text: String, start: LocalDate?, end: LocalDate? = start, name: String? = null) = check(text, RoutineAction.REMOVE_HOLIDAY, start, end, name)

    private fun check(text: String, action: RoutineAction, start: LocalDate?, end: LocalDate?, name: String?) {
        val c = phrases.parse(text)
        assertWithMessage(text).that(c).isNotNull()
        assertWithMessage(text).that(c!!.action).isEqualTo(action)
        assertWithMessage("$text: start").that(c.holidayStart).isEqualTo(start)
        assertWithMessage("$text: end").that(c.holidayEnd).isEqualTo(end)
        assertWithMessage("$text: name").that(c.title).isEqualTo(name)
    }

    @Test
    fun oneDay() {
        add("tomorrow is a holiday", day(12, 4))
        add("Tomorrow's a holiday!", day(12, 4))
        add("Mark Friday as a holiday", day(12, 4))
        add("please mark next monday as a holiday", day(12, 7))
        add("take Monday off", day(12, 7))
        add("I have a day off on friday", day(12, 4))
        add("Aura, add a holiday on 26 January for Republic Day", day(1, 26, 2027), name = "Republic Day")
        add("Republic Day is a holiday on 26 Jan", day(1, 26, 2027), name = "Republic Day")
        add("Diwali holiday on 8 Nov", day(11, 8, 2027), name = "Diwali")
        add("mark 2027-01-26 as a holiday", day(1, 26, 2027))
        add("12/1 is a holiday", day(1, 12, 2027))
        add("today is a holiday, no routine please", today)
        add("No routine tomorrow, it's a holiday", day(12, 4))
        add("mark the day after tomorrow as my day off", day(12, 5))
    }

    @Test
    fun severalDays() {
        add("I'm on leave from 24 to 28 December", day(12, 24), day(12, 28))
        add("holiday from 24 to 28 dec for christmas", day(12, 24), day(12, 28), name = "Christmas")
        add("mark 30 Dec to 2 Jan as holidays", day(12, 30), day(1, 2, 2027))
        add("holidays next week", day(12, 7), day(12, 13))
        add("this weekend is a holiday", day(12, 5), day(12, 6))
        add("I'm on holiday for a week from Monday", day(12, 7), day(12, 13))
        add("add a holiday tomorrow for 3 days", day(12, 4), day(12, 6))
        add("mark Friday to Monday as holidays", day(12, 4), day(12, 7))
        add("add holidays between 21 Dec and 23 Dec", day(12, 21), day(12, 23))
    }

    @Test
    fun removingAndShowing() {
        remove("please remove the holiday on Friday", day(12, 4))
        remove("tomorrow isn't a holiday", day(12, 4))
        remove("Friday is no longer my day off", day(12, 4))
        remove("cancel tomorrow's holiday", day(12, 4))
        remove("remove the Diwali holiday", null, name = "Diwali")
        remove("delete my holiday", null)
        remove("remove the holidays from 24 to 28 Dec", day(12, 24), day(12, 28))
        listOf("show my holidays", "What are my holidays?", "list my upcoming holidays", "do I have any holidays coming up?", "my holidays").forEach {
            assertWithMessage(it).that(phrases.parse(it)?.action).isEqualTo(RoutineAction.SHOW_HOLIDAYS)
        }
    }

    @Test
    fun otherRequestsAreLeftToTheModel() {
        listOf(
            "is 26 January a holiday?",
            "when is Diwali holiday?",
            "set an alarm for my holiday tomorrow",
            "add a holiday reminder for Friday",
            "plan a holiday to Goa",
            "holiday songs",
            "what's the weather tomorrow",
            "mark 24 Dec and 31 Dec as holidays",
            "add gym at 7 to my routine",
            "take a photo",
        ).forEach { assertWithMessage(it).that(phrases.parse(it)).isNull() }
    }

    @Test
    fun theQuickParserOnlyTakesThemWithTheFeatureOn() {
        val on = QuickCommandParser(betterAnswers = true, memory = true, dailyAssistant = true, routine = true, holidays = true, now = { now })
        val off = QuickCommandParser(betterAnswers = true, memory = true, dailyAssistant = true, routine = true, holidays = false, now = { now })
        val command = on.parse("tomorrow is a holiday") as? ToolCommand.ManageRoutine
        assertThat(command?.action).isEqualTo(RoutineAction.ADD_HOLIDAY)
        assertThat(command?.holidayStart).isEqualTo(day(12, 4))
        assertThat((off.parse("tomorrow is a holiday") as? ToolCommand.ManageRoutine)?.action).isNotEqualTo(RoutineAction.ADD_HOLIDAY)
        assertThat((on.parse("show my holidays") as? ToolCommand.ManageRoutine)?.action).isEqualTo(RoutineAction.SHOW_HOLIDAYS)
        // A routine step is still a step.
        assertThat((on.parse("add gym at 7 am to my routine") as? ToolCommand.ManageRoutine)?.action).isEqualTo(RoutineAction.ADD_STEP)
    }

    @Test
    fun theModelSeesHolidayActionsOnlyWithTheFeatureOn() {
        fun routineTool(holidays: Boolean) = ToolDefinitions.forContext(8192, routine = true, holidays = holidays)
            .first { (it["function"] as JsonObject)["name"]!!.jsonPrimitive.content == ToolNames.MANAGE_ROUTINE }["function"]!!.jsonObject
        fun actions(holidays: Boolean) =
            routineTool(holidays)["parameters"]!!.jsonObject["properties"]!!.jsonObject["action"]!!.jsonObject["enum"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertThat(actions(true)).containsAtLeast("add_holiday", "remove_holiday", "show_holidays")
        assertThat(actions(false)).containsNoneOf("add_holiday", "remove_holiday", "show_holidays")
        assertThat(routineTool(true)["parameters"]!!.jsonObject["properties"]!!.jsonObject).containsKey("date")
        // Off, the tool is exactly as before (the prompt and its KV cache don't change).
        assertThat(routineTool(false)["parameters"]!!.jsonObject["properties"]!!.jsonObject).doesNotContainKey("date")
        assertThat(ToolDefinitions.forContext(8192, routine = true, holidays = false)).isEqualTo(ToolDefinitions.forContext(8192, routine = true))
    }

    @Test
    fun theRouterReadsTheDaysFromWhatTheUserSaid() {
        val router = ToolRouter { now }
        // The model's date is wrong; the user's words win.
        val routed = router.route(
            RawToolCall("manage_routine", buildJsonObject { put("action", "add_holiday"); put("date", "2026-12-10"); put("title", "Diwali") }),
            userText = "mark tomorrow as a holiday",
        )
        val command = (routed as ToolRouting.Valid).command as ToolCommand.ManageRoutine
        assertThat(command.action).isEqualTo(RoutineAction.ADD_HOLIDAY)
        assertThat(command.holidayStart).isEqualTo(day(12, 4))
        assertThat(command.title).isEqualTo("Diwali")
        assertThat(routed.summary).isEqualTo("Routine · Holiday · Fri 4 Dec · “Diwali”")
        assertThat(router.canonicalArguments(command)["date"]!!.jsonPrimitive.content).isEqualTo("2026-12-04")
        // The model's range, when the user didn't say the days.
        val range = router.route(
            RawToolCall("manage_routine", buildJsonObject { put("action", "add_holiday"); put("date", "2026-12-24 to 2026-12-28") }),
            userText = "add my christmas leave",
        )
        val c = (range as ToolRouting.Valid).command as ToolCommand.ManageRoutine
        assertThat(c.holidayStart to c.holidayEnd).isEqualTo(day(12, 24) to day(12, 28))
        assertThat(router.canonicalArguments(c)["date"]!!.jsonPrimitive.content).isEqualTo("2026-12-24 to 2026-12-28")
        // No day at all: asked.
        val none = router.route(RawToolCall("manage_routine", buildJsonObject { put("action", "add_holiday") }), userText = "add a holiday")
        assertThat(none).isInstanceOf(ToolRouting.Invalid::class.java)
        assertThat((none as ToolRouting.Invalid).reason).contains("Which day")
    }
}
