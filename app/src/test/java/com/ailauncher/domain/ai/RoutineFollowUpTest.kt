package com.ailauncher.domain.ai

import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * ROUTINE_ASSISTANT (1.36): "see my routine and check if anything is missing", then "what about
 * weekends?" — the owner's two messages, both worked out on the phone.
 */
class RoutineFollowUpTest {

    private val now = ZonedDateTime.of(2026, 11, 23, 10, 15, 0, 0, ZoneId.of("Asia/Kolkata")) // Monday
    private val parser = RoutineCommandParser { LocalDate.of(2026, 11, 23) }
    private val quick = QuickCommandParser(betterAnswers = true, memory = true, troubleshooting = true, dailyAssistant = true, routine = true, now = { now })

    private fun one(text: String): ToolCommand.ManageRoutine? = parser.parse(text)?.singleOrNull()

    private val organizeWeekdays = ToolCommand.ManageRoutine(RoutineAction.ORGANIZE, DayRoutineRules.WEEKDAYS)

    @Test
    fun seeingTheRoutineAndCheckingWhatIsMissingOrganizesIt() {
        listOf(
            "See my routine and check if anything is missing",
            "see my routine and check if anything is missing?",
            "Show my routine and update it if anything is missing",
            "check my routine and fix the gaps",
            "look at my routine, then fill the gaps",
            "Is anything missing in my routine?",
            "is there anything missing from my routine",
            "What's missing in my routine?",
            "what is missing from my daily routine",
            "am I missing anything in my routine",
            "anything missing in my routine?",
        ).forEach { text ->
            assertWithMessage(text).that(one(text)?.action).isEqualTo(RoutineAction.ORGANIZE)
        }
        assertThat(one("What's missing in my weekend routine?")?.days).isEqualTo(DayRoutineRules.WEEKEND)
        assertThat(one("see my weekday routine and check if anything is missing")?.days).isEqualTo(DayRoutineRules.WEEKDAYS)
    }

    @Test
    fun showingTheRoutineAloneIsStillShow() {
        listOf("See my routine", "show me my routine", "check my routine", "what's my routine today").forEach { text ->
            assertWithMessage(text).that(one(text)?.action).isEqualTo(RoutineAction.SHOW)
        }
        // A step change after "show … and" isn't an organize; it goes on as before.
        assertThat(one("show my routine and add gym at 7")?.action).isNotEqualTo(RoutineAction.ORGANIZE)
    }

    @Test
    fun followUpsThatNameOtherDaysRepeatTheLastRequest() {
        val weekend = DayRoutineRules.WEEKEND
        mapOf(
            "what about weekends" to weekend,
            "What about weekends?" to weekend,
            "what about the weekend?" to weekend,
            "how about weekends" to weekend,
            "and what about the weekend?" to weekend,
            "And for weekends?" to weekend,
            "ok now the weekend" to weekend,
            "same for weekends" to weekend,
            "do the same for the weekend" to weekend,
            "weekends too" to weekend,
            "weekends?" to weekend,
            "and Saturday?" to setOf(DayOfWeek.SATURDAY),
            "what about saturday and sunday" to setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
            "and tomorrow?" to setOf(DayOfWeek.TUESDAY),
            "what about every day" to DayOfWeek.entries.toSet(),
        ).forEach { (text, days) ->
            val next = parser.followUp(text, organizeWeekdays)
            assertWithMessage(text).that(next).isEqualTo(ToolCommand.ManageRoutine(RoutineAction.ORGANIZE, days))
        }
    }

    @Test
    fun aFollowUpKeepsTheRequestButNotTheDayTimes() {
        // Weekdays organized from 6:30 to 10:30; the weekend uses its own wake-up and bedtime (or asks).
        val timed = organizeWeekdays.copy(wakeMinutes = 6 * 60 + 30, bedMinutes = 22 * 60 + 30)
        assertThat(parser.followUp("what about weekends", timed)).isEqualTo(ToolCommand.ManageRoutine(RoutineAction.ORGANIZE, DayRoutineRules.WEEKEND))

        val show = ToolCommand.ManageRoutine(RoutineAction.SHOW, DayRoutineRules.WEEKEND)
        assertThat(parser.followUp("same for weekdays", show)).isEqualTo(ToolCommand.ManageRoutine(RoutineAction.SHOW, DayRoutineRules.WEEKDAYS))

        // Adding a step: the same step for the weekend (it still asks first, like any add).
        val add = ToolCommand.ManageRoutine(RoutineAction.ADD_STEP, DayRoutineRules.WEEKDAYS, title = "Gym", startMinutes = 7 * 60, durationMinutes = 60)
        assertThat(parser.followUp("weekends too", add)).isEqualTo(add.copy(days = DayRoutineRules.WEEKEND))
    }

    @Test
    fun otherMessagesAreNotFollowUps() {
        listOf(
            "what about lunch",
            "what about the weather this weekend",
            "remind me on saturday to call mom",
            "thanks",
            "open spotify",
            "what about weekdays", // the same days again
            "how are you",
            "and today?",
        ).forEach { text ->
            assertWithMessage(text).that(parser.followUp(text, organizeWeekdays)).isNull()
        }
        // Ticking off, Apply and Undo aren't repeated for other days.
        listOf(RoutineAction.MARK_DONE, RoutineAction.APPLY_ORGANIZE, RoutineAction.UNDO_ORGANIZE).forEach { action ->
            val last = ToolCommand.ManageRoutine(action, DayRoutineRules.WEEKDAYS, title = "Gym")
            assertWithMessage(action.name).that(parser.followUp("what about weekends", last)).isNull()
        }
    }

    @Test
    fun quickCommandsReadFollowUpsOnlyWithTheRoutineSwitch() {
        assertThat(quick.routineFollowUp("what about weekends?", organizeWeekdays))
            .isEqualTo(ToolCommand.ManageRoutine(RoutineAction.ORGANIZE, DayRoutineRules.WEEKEND))
        val off = QuickCommandParser(betterAnswers = true, routine = false, now = { now })
        assertThat(off.routineFollowUp("what about weekends?", organizeWeekdays)).isNull()
    }
}
