package com.ailauncher.domain.ai

import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.RoutineCards
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** ROUTINE_ASSISTANT (1.35): asking to organize the Daily routine, and the answers that follow. */
class RoutineOrganizeCommandsTest {

    private val now = ZonedDateTime.of(2026, 11, 23, 10, 15, 0, 0, ZoneId.of("Asia/Kolkata")) // Monday
    private val parser = RoutineCommandParser { LocalDate.of(2026, 11, 23) }
    private val quick = QuickCommandParser(betterAnswers = true, memory = true, troubleshooting = true, dailyAssistant = true, routine = true, now = { now })
    private val router = ToolRouter { now }

    private fun organize(days: Set<java.time.DayOfWeek>? = null, wake: Int? = null, bed: Int? = null) =
        ToolCommand.ManageRoutine(RoutineAction.ORGANIZE, days, wakeMinutes = wake, bedMinutes = bed)

    private fun one(text: String): ToolCommand.ManageRoutine? = parser.parse(text)?.singleOrNull()

    @Test
    fun askingToOrganizeTheRoutine() {
        listOf(
            "update my routine if anything is missing",
            "Update my routine",
            "organize my routine",
            "Please organise my daily routine",
            "tidy up my routine",
            "fix the overlaps in my routine",
            "fill the gaps in my routine",
            "complete my routine",
            "make my routine proper",
            "sort out my routine",
            "rearrange my routine so nothing overlaps",
            "update my routine with lunch, dinner, work, sleep, wake up and study",
            "organize my routine with lunch and dinner",
            "check my routine for gaps and overlaps",
            "plan my routine",
        ).forEach { text -> assertWithMessage(text).that(one(text)).isEqualTo(organize()) }
        assertThat(one("organize my weekday routine")).isEqualTo(organize(DayRoutineRules.WEEKDAYS))
        assertThat(one("organize my routine for the weekend")).isEqualTo(organize(DayRoutineRules.WEEKEND))
        // 1.34 left this to the model; organizing is what it asks for.
        assertThat(one("plan my routine for weekends")).isEqualTo(organize(DayRoutineRules.WEEKEND))
    }

    @Test
    fun theDaysTimesInTheRequest() {
        assertThat(one("organize my routine from 6:30 am to 10:30 pm")).isEqualTo(organize(wake = 6 * 60 + 30, bed = 22 * 60 + 30))
        assertThat(one("Organize my routine for weekdays from 6:30 AM to 10:30 PM")).isEqualTo(organize(DayRoutineRules.WEEKDAYS, 6 * 60 + 30, 22 * 60 + 30))
        // Without am or pm: the day starts in the morning and ends in the evening.
        assertThat(one("organize my routine 6 to 11")).isEqualTo(organize(wake = 6 * 60, bed = 23 * 60))
        assertThat(one("I wake up at 6 and sleep at 11:30, organize my routine")).isEqualTo(organize(wake = 6 * 60, bed = 23 * 60 + 30))
        assertThat(one("my day is 7 am to 12 am in my routine")).isEqualTo(organize(wake = 7 * 60, bed = 0))
        // The chips the card offers are read back exactly.
        RoutineCards.dayWindowReplies(DayRoutineRules.WEEKDAYS, null, null).forEach { reply ->
            val command = one(reply)
            assertWithMessage(reply).that(command?.action).isEqualTo(RoutineAction.ORGANIZE)
            assertWithMessage(reply).that(command?.days).isEqualTo(DayRoutineRules.WEEKDAYS)
            assertWithMessage(reply).that(command?.wakeMinutes).isNotNull()
            assertWithMessage(reply).that(command?.bedMinutes).isNotNull()
        }
    }

    @Test
    fun stepRequestsAreNotOrganizing() {
        assertThat(one("update lunch to 1:30 pm in my routine")?.action).isEqualTo(RoutineAction.CHANGE_STEP)
        assertThat(one("complete gym in my routine")?.action).isEqualTo(RoutineAction.MARK_DONE)
        assertThat(one("complete lunch in my routine")?.action).isEqualTo(RoutineAction.MARK_DONE)
        assertThat(one("make gym 45 minutes in my routine")?.action).isEqualTo(RoutineAction.CHANGE_STEP)
        assertThat(one("plan gym at 7 am in my routine")?.action).isEqualTo(RoutineAction.ADD_STEP)
        assertThat(one("add organize desk at 5 pm to my routine")?.action).isEqualTo(RoutineAction.ADD_STEP)
        assertThat(one("what's my routine")?.action).isEqualTo(RoutineAction.SHOW)
        assertThat(one("check my routine")?.action).isEqualTo(RoutineAction.SHOW)
    }

    @Test
    fun theButtonsUnderAnOrganizedRoutine() {
        assertThat(one(RoutineCards.APPLY_REQUEST)).isEqualTo(ToolCommand.ManageRoutine(RoutineAction.APPLY_ORGANIZE))
        assertThat(one(RoutineCards.UNDO_ORGANIZE_REQUEST)).isEqualTo(ToolCommand.ManageRoutine(RoutineAction.UNDO_ORGANIZE))
        // They run on the tap; organizing itself only shows, so it runs without a Confirm too.
        assertThat(ActionRegistry.autoRuns(ToolCommand.ManageRoutine(RoutineAction.APPLY_ORGANIZE), false)).isTrue()
        assertThat(ActionRegistry.autoRuns(ToolCommand.ManageRoutine(RoutineAction.UNDO_ORGANIZE), false)).isTrue()
        assertThat(organize().isReadOnly).isTrue()
        assertThat(ActionRegistry.autoRuns(organize(), false)).isTrue()
        assertThat(ToolCommand.ManageRoutine(RoutineAction.APPLY_ORGANIZE).isReadOnly).isFalse()
    }

    @Test
    fun answersToTheRoutinesQuestion() {
        val pending = organize(DayRoutineRules.WEEKDAYS)
        assertThat(parser.reply("6 am to 11 pm", pending, askedForTimes = true)).isEqualTo(organize(DayRoutineRules.WEEKDAYS, 6 * 60, 23 * 60))
        assertThat(parser.reply("I wake up at 6:30 and go to bed at 10:30", pending, askedForTimes = true))
            .isEqualTo(organize(DayRoutineRules.WEEKDAYS, 6 * 60 + 30, 22 * 60 + 30))
        assertThat(parser.reply("7-11", pending, askedForTimes = true)).isEqualTo(organize(DayRoutineRules.WEEKDAYS, 7 * 60, 23 * 60))
        assertThat(parser.reply("what's the weather", pending, askedForTimes = true)).isNull()
        // After the preview: "apply it".
        listOf("apply", "Apply it", "yes, save it", "ok", "looks good, apply").forEach { text ->
            assertWithMessage(text).that(parser.reply(text, pending, askedForTimes = false))
                .isEqualTo(ToolCommand.ManageRoutine(RoutineAction.APPLY_ORGANIZE, DayRoutineRules.WEEKDAYS))
        }
        assertThat(parser.reply("6 am to 11 pm", pending, askedForTimes = false)).isNull()
        assertThat(quick.routineReply("6 am to 11 pm", pending, askedForTimes = true)).isEqualTo(organize(DayRoutineRules.WEEKDAYS, 6 * 60, 23 * 60))
    }

    @Test
    fun theModelCanOrganizeToo() {
        val declared = ToolDefinitions.forContext(8192, deviceInfo = true, memory = true, troubleshooting = true, routine = true)
            .first { (it["function"] as JsonObject)["name"]!!.jsonPrimitive.content == ToolNames.MANAGE_ROUTINE }.toString()
        assertThat(declared).contains("\"organize\"")
        // The buttons' actions are not offered to the model.
        assertThat(declared).doesNotContain("apply_organize")
        assertThat(declared).doesNotContain("undo_organize")
        val routed = router.route(RawToolCall("manage_routine", buildJsonObject { put("action", "organize") }), "organize my routine from 6 to 11") as ToolRouting.Valid
        assertThat(routed.command).isEqualTo(organize(wake = 6 * 60, bed = 23 * 60))
        val fromArgs = router.route(RawToolCall("manage_routine", buildJsonObject { put("action", "organize"); put("wakeTime", "06:30"); put("bedTime", "22:30") })) as ToolRouting.Valid
        assertThat(fromArgs.command).isEqualTo(organize(wake = 6 * 60 + 30, bed = 22 * 60 + 30))
        assertThat(router.summarize(organize(DayRoutineRules.WEEKDAYS, 6 * 60 + 30, 22 * 60 + 30)).replace('\u202f', ' '))
            .isEqualTo("Routine · Organize your day · 6:30 AM to 10:30 PM · for weekdays")
        // Every organize command survives the round trip through its arguments.
        listOf(
            organize(),
            organize(DayRoutineRules.WEEKEND, 8 * 60, 23 * 60),
            ToolCommand.ManageRoutine(RoutineAction.APPLY_ORGANIZE),
            ToolCommand.ManageRoutine(RoutineAction.UNDO_ORGANIZE),
        ).forEach { command ->
            val again = router.route(RawToolCall(command.toolName, router.canonicalArguments(command)))
            assertThat((again as ToolRouting.Valid).command).isEqualTo(command)
        }
    }
}
