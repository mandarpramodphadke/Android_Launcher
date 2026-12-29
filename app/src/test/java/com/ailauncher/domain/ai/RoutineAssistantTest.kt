package com.ailauncher.domain.ai

import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * ROUTINE_ASSISTANT (1.34): requests about the Daily routine reach manage_routine (worked out on
 * the phone, or from the model), never the calendar, the planner or a folder; nothing changes
 * with the feature off.
 */
class RoutineAssistantTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 11, 23, 10, 15, 0, 0, zone) // Monday
    private val parser = RoutineCommandParser { LocalDate.of(2026, 11, 23) }
    private val quick = QuickCommandParser(betterAnswers = true, memory = true, troubleshooting = true, dailyAssistant = true, routine = true, now = { now })
    private val off = QuickCommandParser(betterAnswers = true, memory = true, troubleshooting = true, dailyAssistant = true, routine = false, now = { now })
    private val router = ToolRouter { now }

    private fun one(text: String): ToolCommand.ManageRoutine {
        val steps = parser.parse(text)
        assertWithMessage(text).that(steps).isNotNull()
        assertWithMessage(text).that(steps).hasSize(1)
        return steps!!.single()
    }

    private fun routine(
        action: RoutineAction,
        days: Set<DayOfWeek>? = null,
        title: String? = null,
        start: Int? = null,
        duration: Int? = null,
        newTitle: String? = null,
    ) = ToolCommand.ManageRoutine(action, days, title, start, duration, newTitle)

    @Test
    fun addsAStepAtTheTimeSaid() {
        assertThat(one("Add gym at 7 am to my weekday routine")).isEqualTo(routine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKDAYS, "gym", 7 * 60))
        assertThat(one("add gym at 7 to my routine for 1 hour")).isEqualTo(routine(RoutineAction.ADD_STEP, null, "gym", 7 * 60, 60))
        assertThat(one("Please add a 30 minute walk at 6 pm to my routine")).isEqualTo(routine(RoutineAction.ADD_STEP, null, "walk", 18 * 60, 30))
        assertThat(one("add reading from 9 to 10 pm to my routine")).isEqualTo(routine(RoutineAction.ADD_STEP, null, "reading", 21 * 60, 60))
        // Meditation is a morning thing, like waking up and exercise.
        assertThat(one("put Meditation at 6:15 in my daily routine")).isEqualTo(routine(RoutineAction.ADD_STEP, null, "Meditation", 6 * 60 + 15))
        assertThat(one("add Gym at 07:00 to my routine")).isEqualTo(routine(RoutineAction.ADD_STEP, null, "Gym", 7 * 60))
        assertThat(one("add yoga at noon to my routine on weekends")).isEqualTo(routine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKEND, "yoga", 12 * 60))
    }

    @Test
    fun aBareHourIsReadTheWayADayGoes() {
        assertThat(one("add lunch at 1 to my routine").startMinutes).isEqualTo(13 * 60)
        assertThat(one("add dinner at 8 to my routine").startMinutes).isEqualTo(20 * 60)
        assertThat(one("add wake up at 6 to my routine").startMinutes).isEqualTo(6 * 60)
        assertThat(one("add tea break at 4 to my routine").startMinutes).isEqualTo(16 * 60)
        assertThat(one("add study at 9 to my routine").startMinutes).isEqualTo(9 * 60)
        assertThat(one("add read at 5:30 to my routine").startMinutes).isEqualTo(17 * 60 + 30)
    }

    @Test
    fun severalStepsInOneMessage() {
        assertThat(parser.parse("Add wake up at 6, gym at 7 and breakfast at 8 to my weekday routine")).containsExactly(
            routine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKDAYS, "wake up", 6 * 60),
            routine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKDAYS, "gym", 7 * 60),
            routine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKDAYS, "breakfast", 8 * 60),
        ).inOrder()
        // "and" inside a step's name stays in it.
        assertThat(one("add rock and roll at 7 pm to my routine")).isEqualTo(routine(RoutineAction.ADD_STEP, null, "rock and roll", 19 * 60))
    }

    @Test
    fun changesRemovesAndTicksOff() {
        assertThat(one("Move lunch to 1:30 in my routine")).isEqualTo(routine(RoutineAction.CHANGE_STEP, null, "lunch", 13 * 60 + 30))
        assertThat(one("move gym from 7 to 8 in my routine")).isEqualTo(routine(RoutineAction.CHANGE_STEP, null, "gym", 8 * 60))
        assertThat(one("Move gym to 6:30 am on weekdays in my routine")).isEqualTo(routine(RoutineAction.CHANGE_STEP, DayRoutineRules.WEEKDAYS, "gym", 6 * 60 + 30))
        assertThat(one("change lunch to 1 pm for 45 minutes in my routine")).isEqualTo(routine(RoutineAction.CHANGE_STEP, null, "lunch", 13 * 60, 45))
        assertThat(one("make gym 90 minutes in my routine")).isEqualTo(routine(RoutineAction.CHANGE_STEP, null, "gym", duration = 90))
        assertThat(one("rename gym to workout in my routine")).isEqualTo(routine(RoutineAction.CHANGE_STEP, null, "gym", newTitle = "workout"))
        assertThat(one("change gym to Workout in my routine")).isEqualTo(routine(RoutineAction.CHANGE_STEP, null, "gym", newTitle = "Workout"))
        assertThat(one("Remove study from my weekend routine")).isEqualTo(routine(RoutineAction.REMOVE_STEP, DayRoutineRules.WEEKEND, "study"))
        assertThat(one("delete the gym step from my routine")).isEqualTo(routine(RoutineAction.REMOVE_STEP, null, "gym"))
        assertThat(one("mark gym as done in my routine")).isEqualTo(routine(RoutineAction.MARK_DONE, null, "gym"))
        assertThat(one("tick off breakfast in my routine")).isEqualTo(routine(RoutineAction.MARK_DONE, null, "breakfast"))
        assertThat(one("I finished my workout in my routine")).isEqualTo(routine(RoutineAction.MARK_DONE, null, "workout"))
    }

    @Test
    fun showsTheRoutine() {
        assertThat(one("show my routine")).isEqualTo(routine(RoutineAction.SHOW))
        assertThat(one("What's my daily routine?")).isEqualTo(routine(RoutineAction.SHOW))
        assertThat(one("my routine")).isEqualTo(routine(RoutineAction.SHOW))
        assertThat(one("What's my routine tomorrow?")).isEqualTo(routine(RoutineAction.SHOW, setOf(DayOfWeek.TUESDAY)))
        assertThat(one("show me my weekend routine")).isEqualTo(routine(RoutineAction.SHOW, DayRoutineRules.WEEKEND))
        assertThat(one("what's next in my routine")).isEqualTo(routine(RoutineAction.SHOW))
        assertThat(one("How does my routine for Saturday look")).isEqualTo(routine(RoutineAction.SHOW, setOf(DayOfWeek.SATURDAY)))
    }

    @Test
    fun whatItCannotReadGoesToTheModel() {
        listOf(
            // No time: the model asks for one rather than the phone guessing.
            "Add gym to my routine",
            "can you modify my daily routine using AI?",
            "What is a good morning routine?",
            "how do I build a better routine",
            "plan my routine for weekends",
        ).forEach { assertWithMessage(it).that(parser.parse(it)).isNull() }
    }

    @Test
    fun smartRoutinesAreNotTheDailyRoutine() {
        listOf(
            "create a routine when I get home",
            "show my routines",
            "make a smart routine for bedtime",
            "turn on wifi if I reach the office routine",
        ).forEach { text ->
            assertWithMessage(text).that(parser.mentionsRoutine(text)).isFalse()
            assertWithMessage(text).that(parser.parse(text)).isNull()
        }
    }

    @Test
    fun quickCommandsSendRoutineMessagesOnlyToTheRoutine() {
        assertThat(quick.parse("what's my routine")).isEqualTo(routine(RoutineAction.SHOW))
        assertThat(quick.parse("add gym at 7 am to my routine")).isEqualTo(routine(RoutineAction.ADD_STEP, null, "gym", 7 * 60))
        // Read as a routine message, so not as an alarm or a reminder, even when it can't be read.
        assertThat(quick.parse("set gym to 7 am in my routine")).isEqualTo(routine(RoutineAction.CHANGE_STEP, null, "gym", 7 * 60))
        assertThat(quick.parse("add gym to my routine")).isNull()
        assertThat(quick.routineSteps("add gym at 7 and study at 8 pm to my routine")).hasSize(2)
        // Everything else is as before.
        assertThat(quick.parse("timer 5 min")).isEqualTo(off.parse("timer 5 min"))
        assertThat(quick.parse("What should I do next?")).isEqualTo(ToolCommand.PlanNextStep)
    }

    @Test
    fun withTheFeatureOffNothingChanges() {
        listOf("show my routine", "add gym at 7 am to my routine", "mark gym done in my routine", "what's my routine tomorrow").forEach { text ->
            assertWithMessage(text).that(off.parse(text)).isNotInstanceOf(ToolCommand.ManageRoutine::class.java)
            assertWithMessage(text).that(off.routineSteps(text)).isNull()
            assertWithMessage(text).that(off.isRoutine(text)).isFalse()
        }
        val declared = ToolDefinitions.forContext(8192, deviceInfo = true, memory = true, troubleshooting = true)
            .map { (it["function"] as JsonObject)["name"]!!.jsonPrimitive.content }
        assertThat(declared).doesNotContain(ToolNames.MANAGE_ROUTINE)
    }

    @Test
    fun thePlannerNeverSplitsARoutineMessageOrTakesItForAFolder() {
        val planner = CommandPlanner(quick)
        assertThat(planner.plan("add gym to my routine")).isNull()
        assertThat(planner.plan("add gym at 7 am and study at 8 pm to my weekday routine")).containsExactly(
            routine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKDAYS, "gym", 7 * 60),
            routine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKDAYS, "study", 20 * 60),
        ).inOrder()
        assertThat(planner.plan("remove instagram from my routine")).containsExactly(routine(RoutineAction.REMOVE_STEP, null, "instagram"))
        assertThat(planner.understands("show my routine")).isTrue()
    }

    @Test
    fun theModelIsToldAboutTheRoutineAfterThePlanner() {
        val declared = ToolDefinitions.forContext(8192, deviceInfo = true, memory = true, troubleshooting = true, routine = true)
            .map { (it["function"] as JsonObject)["name"]!!.jsonPrimitive.content }
        assertThat(declared.indexOf(ToolNames.MANAGE_ROUTINE)).isEqualTo(declared.indexOf(ToolNames.MANAGE_PLANNER) + 1)
        // Short contexts keep their small tool set; the quick commands still work there.
        val compact = ToolDefinitions.forContext(2048, routine = true).map { (it["function"] as JsonObject)["name"]!!.jsonPrimitive.content }
        assertThat(compact).doesNotContain(ToolNames.MANAGE_ROUTINE)
    }

    @Test
    fun routesTheModelsCall() {
        val args = buildJsonObject {
            put("action", "add_step")
            put("title", "Gym")
            put("startTime", "07:00")
            put("durationMinutes", 60)
            put("days", "weekdays")
        }
        assertThat((router.route(RawToolCall("manage_routine", args)) as ToolRouting.Valid).command)
            .isEqualTo(routine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKDAYS, "Gym", 7 * 60, 60))
        val alias = router.route(RawToolCall("daily_routine", buildJsonObject { put("action", "show"); put("days", "Sat, Sun") }))
        assertThat((alias as ToolRouting.Valid).command).isEqualTo(routine(RoutineAction.SHOW, DayRoutineRules.WEEKEND))
        // No action and no step: show it.
        assertThat((router.route(RawToolCall("manage_routine", buildJsonObject {})) as ToolRouting.Valid).command).isEqualTo(routine(RoutineAction.SHOW))
    }

    @Test
    fun whatTheUserSaidWinsOverTheModel() {
        val args = buildJsonObject {
            put("action", "add")
            put("title", "Gym")
            put("startTime", "06:00")
            put("days", "weekdays")
        }
        val routed = router.route(RawToolCall("manage_routine", args), "add gym at 6 pm to my weekend routine") as ToolRouting.Valid
        assertThat(routed.command).isEqualTo(routine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKEND, "Gym", 18 * 60))
    }

    @Test
    fun incompleteCallsAreSentBackToTheModel() {
        val noTime = router.route(RawToolCall("manage_routine", buildJsonObject { put("action", "add_step"); put("title", "Gym") }))
        assertThat(noTime).isInstanceOf(ToolRouting.Invalid::class.java)
        val noStep = router.route(RawToolCall("manage_routine", buildJsonObject { put("action", "remove_step") }))
        assertThat(noStep).isInstanceOf(ToolRouting.Invalid::class.java)
        val nothingToChange = router.route(RawToolCall("manage_routine", buildJsonObject { put("action", "change_step"); put("title", "Gym") }))
        assertThat(nothingToChange).isInstanceOf(ToolRouting.Invalid::class.java)
    }

    @Test
    fun canonicalArgumentsRoundTrip() {
        listOf(
            routine(RoutineAction.SHOW),
            routine(RoutineAction.SHOW, setOf(DayOfWeek.TUESDAY)),
            routine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKDAYS, "Gym", 7 * 60, 60),
            routine(RoutineAction.ADD_STEP, DayOfWeek.entries.toSet(), "Meditate", 6 * 60 + 15),
            routine(RoutineAction.CHANGE_STEP, setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), "Lunch", 13 * 60 + 30, 45, "Long lunch"),
            routine(RoutineAction.REMOVE_STEP, DayRoutineRules.WEEKEND, "Run"),
            routine(RoutineAction.MARK_DONE, null, "Gym"),
        ).forEach { command ->
            val routed = router.route(RawToolCall(command.toolName, router.canonicalArguments(command)))
            assertThat((routed as ToolRouting.Valid).command).isEqualTo(command)
        }
    }

    @Test
    fun cardsSayWhatWillHappen() {
        assertThat(router.summarize(routine(RoutineAction.SHOW))).isEqualTo("Show your routine for today")
        val add = router.summarize(routine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKDAYS, "Gym", 7 * 60, 60))
        assertThat(add).startsWith("Routine · Add “Gym” · ")
        assertThat(add).containsMatch("7[:.]00")
        assertThat(add).endsWith(" · 1 h · for weekdays")
        assertThat(router.summarize(routine(RoutineAction.REMOVE_STEP, DayRoutineRules.WEEKEND, "Run"))).isEqualTo("Routine · Remove “Run” · for the weekend")
        assertThat(router.summarize(routine(RoutineAction.MARK_DONE, null, "Gym"))).isEqualTo("Routine · Tick off “Gym”")
    }

    @Test
    fun tickingOffRunsAtOnceAndChangesAskFirst() {
        assertThat(ActionRegistry.autoRuns(routine(RoutineAction.SHOW), openAppsWithoutAsking = false)).isTrue()
        assertThat(ActionRegistry.autoRuns(routine(RoutineAction.MARK_DONE, title = "Gym"), openAppsWithoutAsking = false)).isTrue()
        listOf(
            routine(RoutineAction.ADD_STEP, title = "Gym", start = 420),
            routine(RoutineAction.CHANGE_STEP, title = "Gym", start = 450),
            routine(RoutineAction.REMOVE_STEP, title = "Gym"),
        ).forEach { assertThat(ActionRegistry.autoRuns(it, openAppsWithoutAsking = true)).isFalse() }
        assertThat(routine(RoutineAction.SHOW).answersItself).isTrue()
    }
}
