package com.ailauncher.domain.dayroutine

import com.ailauncher.domain.ai.RoutineAction
import com.ailauncher.domain.ai.RoutineCommandParser
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** ROUTINE_ASSISTANT (1.34): edits the assistant makes to the Daily routine, worked out before anything is saved. */
class RoutineEditsTest {

    private val monday = LocalDate.of(2026, 11, 23)
    private val weekdays = DaySchedule(
        id = 1,
        name = "Weekdays",
        days = DayRoutineRules.WEEKDAYS,
        steps = listOf(
            RoutineStep(11, "Wake up", StepKind.WAKE, 6 * 60 + 30),
            RoutineStep(12, "Gym", StepKind.EXERCISE, 7 * 60, 60),
            RoutineStep(13, "Lunch break", StepKind.BREAK, 12 * 60 + 30, 45),
        ),
    )
    private val weekends = DaySchedule(
        id = 2,
        name = "Weekends",
        days = DayRoutineRules.WEEKEND,
        steps = listOf(
            RoutineStep(21, "Wake up", StepKind.WAKE, 8 * 60),
            RoutineStep(22, "Run", StepKind.EXERCISE, 8 * 60 + 30, 45),
        ),
    )
    private val both = listOf(weekdays, weekends)

    private fun apply(edit: RoutineEdit, schedules: List<DaySchedule> = both, today: LocalDate = monday) =
        RoutineEdits.apply(edit, schedules, today, use24Hour = true)

    private fun saved(edit: RoutineEdit, schedules: List<DaySchedule> = both, today: LocalDate = monday): RoutineEditOutcome.Save {
        val outcome = apply(edit, schedules, today)
        assertThat(outcome).isInstanceOf(RoutineEditOutcome.Save::class.java)
        return outcome as RoutineEditOutcome.Save
    }

    @Test
    fun addsToTodaysScheduleInTimeOrder() {
        val save = saved(RoutineEdit(RoutineChange.ADD, title = "study", startMinutes = 20 * 60, durationMinutes = 60))
        assertThat(save.schedules.map { it.id }).containsExactly(1L)
        assertThat(save.schedules.single().steps.map { it.title }).containsExactly("Wake up", "Gym", "Lunch break", "Study").inOrder()
        assertThat(save.after).isEqualTo(RoutineStep(0, "Study", StepKind.STUDY, 20 * 60, 60))
        assertThat(save.message).isEqualTo("Added “Study” at 20:00 for 1 h to Weekdays")
        // An early step goes first.
        val early = saved(RoutineEdit(RoutineChange.ADD, title = "Meditate", startMinutes = 6 * 60))
        assertThat(early.schedules.single().steps.first().title).isEqualTo("Meditate")
    }

    @Test
    fun theDaysPickTheSchedules() {
        assertThat(saved(RoutineEdit(RoutineChange.ADD, setOf(DayOfWeek.SATURDAY), "Swim", 10 * 60)).schedules.map { it.id }).containsExactly(2L)
        assertThat(saved(RoutineEdit(RoutineChange.ADD, DayRoutineRules.WEEKEND, "Swim", 10 * 60)).schedules.map { it.id }).containsExactly(2L)
        // "Every day" with a weekday and a weekend schedule: both.
        val everyDay = saved(RoutineEdit(RoutineChange.ADD, DayOfWeek.entries.toSet(), "Read", 21 * 60))
        assertThat(everyDay.schedules.map { it.id }).containsExactly(1L, 2L)
        assertThat(everyDay.message).contains("Weekdays and Weekends")
    }

    @Test
    fun makesAScheduleWhenTheDayHasNone() {
        val first = saved(RoutineEdit(RoutineChange.ADD, title = "Gym", startMinutes = 7 * 60), schedules = emptyList())
        assertThat(first.schedules.single().id).isEqualTo(0L)
        assertThat(first.schedules.single().name).isEqualTo("Weekdays")
        assertThat(first.schedules.single().days).isEqualTo(DayRoutineRules.WEEKDAYS)
        assertThat(first.message).endsWith("(a new schedule for Mon–Fri)")
        // Only days no other schedule has.
        val weekend = saved(RoutineEdit(RoutineChange.ADD, DayRoutineRules.WEEKEND, "Run", 8 * 60), schedules = listOf(weekdays))
        assertThat(weekend.schedules.single().name).isEqualTo("Weekends")
        val sunday = saved(RoutineEdit(RoutineChange.ADD, title = "Run", startMinutes = 8 * 60), schedules = listOf(weekdays), today = monday.plusDays(6))
        assertThat(sunday.schedules.single().days).isEqualTo(DayRoutineRules.WEEKEND)
    }

    @Test
    fun saysWhatIsMissingOrWrong() {
        assertThat((apply(RoutineEdit(RoutineChange.ADD, title = "Gym")) as RoutineEditOutcome.Problem).message).isEqualTo("What time should “Gym” start?")
        assertThat(apply(RoutineEdit(RoutineChange.ADD, title = "gym", startMinutes = 7 * 60))).isInstanceOf(RoutineEditOutcome.Problem::class.java)
        assertThat(apply(RoutineEdit(RoutineChange.ADD, title = "Nap", startMinutes = 14 * 60, durationMinutes = 800))).isInstanceOf(RoutineEditOutcome.Problem::class.java)
        val missing = apply(RoutineEdit(RoutineChange.REMOVE, title = "Swimming")) as RoutineEditOutcome.Problem
        assertThat(missing.notFound).isTrue()
        assertThat(missing.message).isEqualTo("There's no step called “Swimming” in your routine.")
        assertThat((apply(RoutineEdit(RoutineChange.CHANGE, title = "Gym")) as RoutineEditOutcome.Problem).message).contains("What should change")
    }

    @Test
    fun changesAStepFoundByName() {
        val moved = saved(RoutineEdit(RoutineChange.CHANGE, title = "gym", startMinutes = 6 * 60))
        assertThat(moved.before?.id).isEqualTo(12L)
        // The step keeps its id, so today's tick stays with it.
        assertThat(moved.after).isEqualTo(RoutineStep(12, "Gym", StepKind.EXERCISE, 6 * 60, 60))
        assertThat(moved.schedules.single().steps.map { it.title }).containsExactly("Gym", "Wake up", "Lunch break").inOrder()
        assertThat(moved.message).isEqualTo("Changed “Gym” in Weekdays: now at 6:00")
        // Close names: the start of a name, or a name inside the words.
        assertThat(saved(RoutineEdit(RoutineChange.CHANGE, title = "lunch", durationMinutes = 60)).before?.title).isEqualTo("Lunch break")
        assertThat(saved(RoutineEdit(RoutineChange.CHANGE, title = "my gym session", durationMinutes = 90)).before?.title).isEqualTo("Gym")
        val renamed = saved(RoutineEdit(RoutineChange.CHANGE, title = "Gym", newTitle = "weights"))
        assertThat(renamed.after?.title).isEqualTo("Weights")
        assertThat(renamed.message).isEqualTo("Changed “Gym” in Weekdays: now called “Weights”")
    }

    @Test
    fun removesFromTheRightSchedules() {
        // Today's (Monday's) schedule first.
        val today = saved(RoutineEdit(RoutineChange.REMOVE, title = "wake up"))
        assertThat(today.schedules.map { it.id }).containsExactly(1L)
        assertThat(today.schedules.single().steps.map { it.title }).containsExactly("Gym", "Lunch break").inOrder()
        // Not in today's: the only schedule that has it.
        assertThat(saved(RoutineEdit(RoutineChange.REMOVE, title = "run")).schedules.map { it.id }).containsExactly(2L)
        // Every day: each schedule that has it.
        assertThat(saved(RoutineEdit(RoutineChange.REMOVE, DayOfWeek.entries.toSet(), "Wake up")).schedules.map { it.id }).containsExactly(1L, 2L)
    }

    @Test
    fun asksWhichScheduleWhenSeveralHaveTheStep() {
        val saturday = DaySchedule(3, "Saturday", setOf(DayOfWeek.SATURDAY), listOf(RoutineStep(31, "Nap", StepKind.BED, 14 * 60)))
        val sunday = DaySchedule(4, "Sunday", setOf(DayOfWeek.SUNDAY), listOf(RoutineStep(41, "Nap", StepKind.BED, 15 * 60)))
        val problem = apply(RoutineEdit(RoutineChange.REMOVE, title = "nap"), schedules = listOf(weekdays, saturday, sunday)) as RoutineEditOutcome.Problem
        assertThat(problem.message).startsWith("“Nap” is in Saturday and Sunday. Say which one")
    }

    @Test
    fun guessesWhatKindOfStepItIs() {
        assertThat(RoutineEdits.kindFor("Gym")).isEqualTo(StepKind.EXERCISE)
        assertThat(RoutineEdits.kindFor("Morning walk")).isEqualTo(StepKind.EXERCISE)
        assertThat(RoutineEdits.kindFor("Lunch")).isEqualTo(StepKind.MEAL)
        assertThat(RoutineEdits.kindFor("Wake up")).isEqualTo(StepKind.WAKE)
        assertThat(RoutineEdits.kindFor("Read a book")).isEqualTo(StepKind.STUDY)
        assertThat(RoutineEdits.kindFor("Office")).isEqualTo(StepKind.WORK)
        assertThat(RoutineEdits.kindFor("Bed")).isEqualTo(StepKind.BED)
        assertThat(RoutineEdits.kindFor("Call grandma")).isEqualTo(StepKind.OTHER)
    }

    @Test
    fun daysInWords() {
        assertThat(RoutineDays.parse("weekdays", monday)).isEqualTo(DayRoutineRules.WEEKDAYS)
        assertThat(RoutineDays.parse("the weekend", monday)).isEqualTo(DayRoutineRules.WEEKEND)
        assertThat(RoutineDays.parse("every day", monday)).isEqualTo(DayOfWeek.entries.toSet())
        assertThat(RoutineDays.parse("Mondays and Fridays", monday)).containsExactly(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)
        assertThat(RoutineDays.parse("tomorrow", monday)).containsExactly(DayOfWeek.TUESDAY)
        assertThat(RoutineDays.parse("today", monday)).isNull()
        assertThat(RoutineDays.parse("Mon-Fri", monday, abbreviations = true)).isEqualTo(DayRoutineRules.WEEKDAYS)
        assertThat(RoutineDays.parse("Sat, Sun", monday, abbreviations = true)).isEqualTo(DayRoutineRules.WEEKEND)
        // In free text "sat" and "sun" are ordinary words.
        assertThat(RoutineDays.parse("I sat in the sun", monday)).isNull()
        listOf(DayRoutineRules.WEEKDAYS, DayRoutineRules.WEEKEND, DayOfWeek.entries.toSet(), setOf(DayOfWeek.WEDNESDAY), setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY, DayOfWeek.SATURDAY))
            .forEach { days -> assertThat(RoutineDays.parse(RoutineDays.phrase(days), monday)).isEqualTo(days) }
    }

    @Test
    fun undoIsARequestThatPutsItBack() {
        val parser = RoutineCommandParser { monday }
        fun parsed(text: String?) = parser.parse(text!!)!!.single()

        val added = saved(RoutineEdit(RoutineChange.ADD, title = "Study", startMinutes = 20 * 60))
        val undoAdd = parsed(RoutineCards.undo(RoutineChange.ADD, added.before, added.after, added.schedules.single().days))
        assertThat(undoAdd.action).isEqualTo(RoutineAction.REMOVE_STEP)
        assertThat(undoAdd.title).isEqualTo("Study")
        assertThat(undoAdd.days).isEqualTo(DayRoutineRules.WEEKDAYS)

        val removed = saved(RoutineEdit(RoutineChange.REMOVE, title = "gym"))
        val undoRemove = parsed(RoutineCards.undo(RoutineChange.REMOVE, removed.before, removed.after, DayRoutineRules.WEEKDAYS))
        assertThat(undoRemove.action).isEqualTo(RoutineAction.ADD_STEP)
        assertThat(listOf(undoRemove.title, undoRemove.startMinutes, undoRemove.durationMinutes)).containsExactly("Gym", 7 * 60, 60).inOrder()

        val moved = saved(RoutineEdit(RoutineChange.CHANGE, title = "Lunch break", startMinutes = 13 * 60))
        val undoMove = parsed(RoutineCards.undo(RoutineChange.CHANGE, moved.before, moved.after, DayRoutineRules.WEEKDAYS))
        assertThat(listOf(undoMove.action, undoMove.title, undoMove.startMinutes)).containsExactly(RoutineAction.CHANGE_STEP, "Lunch break", 12 * 60 + 30).inOrder()

        val renamed = saved(RoutineEdit(RoutineChange.CHANGE, title = "Gym", newTitle = "Weights"))
        val undoRename = parsed(RoutineCards.undo(RoutineChange.CHANGE, renamed.before, renamed.after, DayRoutineRules.WEEKEND))
        assertThat(listOf(undoRename.title, undoRename.newTitle, undoRename.days)).containsExactly("Weights", "Gym", DayRoutineRules.WEEKEND).inOrder()

        // Several things changed at once: no one-line undo.
        val both = saved(RoutineEdit(RoutineChange.CHANGE, title = "Gym", startMinutes = 6 * 60, newTitle = "Weights"))
        assertThat(RoutineCards.undo(RoutineChange.CHANGE, both.before, both.after, DayRoutineRules.WEEKDAYS)).isNull()
    }

    @Test
    fun theCardShowsTicksAndTheChangedStep() {
        val view = DayRoutineRules.dayView(monday, weekdays, mapOf(11L to 1L), nowMinutes = 7 * 60 + 10)
        val section = RoutineCards.section(weekdays, use24Hour = true, view = view, changed = weekdays.steps[2])
        assertThat((section["progress"] as JsonPrimitive).content).isEqualTo("1 of 3 done today")
        val steps = (section["steps"] as JsonArray).map { it.jsonObject }
        assertThat(steps.map { (it["state"] as? JsonPrimitive)?.content }).containsExactly("done", "now", "next").inOrder()
        assertThat(steps.map { it.containsKey("changed") }).containsExactly(false, false, true).inOrder()
        assertThat((steps[1]["length"] as JsonPrimitive).content).isEqualTo("1 h")
        val data = RoutineCards.data(listOf(weekdays to view), use24Hour = true)
        val lines = ((data["schedules"] as JsonArray).single() as JsonObject)["steps"] as JsonArray
        assertThat(lines.map { (it as JsonPrimitive).content }).containsExactly("6:30 Wake up (done)", "7:00 Gym (1 h, now)", "12:30 Lunch break (45 min, next)").inOrder()
    }
}
