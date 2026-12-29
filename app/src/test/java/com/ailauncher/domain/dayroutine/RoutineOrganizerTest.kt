package com.ailauncher.domain.dayroutine

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * ROUTINE_ASSISTANT (1.35): "organize my routine" maps the regular steps between waking up and
 * bedtime, moves overlapping steps apart and marks idle time, without deleting anything.
 */
class RoutineOrganizerTest {

    private fun step(id: Long, title: String, kind: StepKind, h: Int, m: Int = 0, length: Int = 0) =
        RoutineStep(id = id, title = title, kind = kind, startMinutes = h * 60 + m, durationMinutes = length)

    private fun weekdays(vararg steps: RoutineStep) = DaySchedule(id = 1, name = "Weekdays", days = DayRoutineRules.WEEKDAYS, steps = steps.toList())
    private fun weekend(vararg steps: RoutineStep) = DaySchedule(id = 2, name = "Weekends", days = DayRoutineRules.WEEKEND, steps = steps.toList())

    private fun organized(schedule: DaySchedule, wake: Int? = null, bed: Int? = null): OrganizeOutcome.Organized {
        val outcome = RoutineOrganizer.organize(schedule, wake, bed)
        assertWithMessage(outcome.toString()).that(outcome).isInstanceOf(OrganizeOutcome.Organized::class.java)
        return outcome as OrganizeOutcome.Organized
    }

    /** Steps with a length never overlap, and every step is between waking up and bedtime. */
    private fun assertProper(schedule: DaySchedule, wake: Int, bed: Int) {
        val end = wake + Math.floorMod(bed - wake, DayRoutineRules.MINUTES_PER_DAY)
        fun pos(start: Int) = wake + Math.floorMod(start - wake, DayRoutineRules.MINUTES_PER_DAY)
        val blocks = schedule.steps.filter { it.durationMinutes > 0 }.map { pos(it.startMinutes) to pos(it.startMinutes) + it.durationMinutes }.sortedBy { it.first }
        blocks.zipWithNext().forEach { (a, b) -> assertWithMessage("${schedule.steps}").that(b.first).isAtLeast(a.second) }
        schedule.steps.forEach { step ->
            assertWithMessage(step.toString()).that(pos(step.startMinutes)).isAtMost(end)
            assertWithMessage(step.toString()).that(DayRoutineRules.stepProblem(step)).isNull()
        }
        assertThat(schedule.steps.size).isAtMost(DayRoutineRules.MAX_STEPS)
    }

    private fun DaySchedule.titled(title: String) = steps.filter { it.title == title }

    @Test
    fun anEmptyWeekdayGetsEveryRegularStepInOrder() {
        val result = organized(weekdays(), wake = 6 * 60 + 30, bed = 22 * 60 + 30)
        val day = result.schedule
        assertProper(day, 6 * 60 + 30, 22 * 60 + 30)
        assertThat(day.titled("Wake up").single().startMinutes).isEqualTo(6 * 60 + 30)
        assertThat(day.titled("Sleep").single().startMinutes).isEqualTo(22 * 60 + 30)
        assertThat(day.titled("Breakfast").single().startMinutes).isEqualTo(7 * 60)
        assertThat(day.titled("Work").map { it.startMinutes }).containsExactly(9 * 60, 13 * 60 + 45).inOrder()
        assertThat(day.titled("Lunch").single().startMinutes).isEqualTo(13 * 60)
        val study = day.titled("Study").single()
        val dinner = day.titled("Dinner").single()
        assertThat(study.startMinutes).isAtLeast(17 * 60 + 45)
        assertThat(dinner.startMinutes).isIn(18 * 60..21 * 60)
        assertThat(day.steps.map { it.kind }).containsAtLeast(StepKind.WAKE, StepKind.MEAL, StepKind.WORK, StepKind.STUDY, StepKind.BED)
        // Every step is new, and each one is said.
        assertThat(result.changed).hasSize(day.steps.size)
        assertThat(result.notes.first()).isEqualTo("Added “Wake up” at 6:30 AM")
        assertThat(result.notes.last()).isEqualTo("Added “Sleep” at 10:30 PM")
    }

    @Test
    fun aWeekendHasNoWorkAdded() {
        val day = organized(weekend(), wake = 8 * 60, bed = 23 * 60).schedule
        assertProper(day, 8 * 60, 23 * 60)
        assertThat(day.titled("Work")).isEmpty()
        assertThat(day.titled("Breakfast").single().startMinutes).isEqualTo(8 * 60 + 30)
        assertThat(day.titled("Lunch")).hasSize(1)
        assertThat(day.titled("Dinner")).hasSize(1)
        assertThat(day.titled("Study").single().startMinutes).isEqualTo(10 * 60 + 30)
    }

    @Test
    fun theWakeUpAndBedtimeStepsSetTheDay() {
        val template = DayRoutineRules.templates().first().copy(id = 1)
        val withIds = template.copy(steps = template.steps.mapIndexed { i, s -> s.copy(id = i + 1L) })
        val result = organized(withIds)
        val day = result.schedule
        assertProper(day, 6 * 60 + 30, 22 * 60 + 30)
        // Nothing the user had is lost, and their own steps keep their ids (today's ticks stay).
        withIds.steps.forEach { original -> assertThat(day.steps.map { it.id }).contains(original.id) }
        assertThat(day.titled("Wake up").single().id).isEqualTo(1L)
        // The template has lunch ("Lunch break"), work and study: only breakfast and dinner are new.
        assertThat(day.titled("Lunch")).isEmpty()
        assertThat(day.titled("Breakfast").single().startMinutes).isEqualTo(8 * 60) // after the gym
        assertThat(day.titled("Dinner")).hasSize(1)
        assertThat(result.notes.none { it.startsWith("Moved") }).isTrue()
    }

    @Test
    fun withoutAWakeUpOrBedtimeItAsks() {
        val noBed = weekdays(step(1, "Wake up", StepKind.WAKE, 6, 30), step(2, "Gym", StepKind.EXERCISE, 7, length = 60))
        val ask = RoutineOrganizer.organize(noBed) as OrganizeOutcome.NeedsWindow
        assertThat(ask.wake).isEqualTo(6 * 60 + 30)
        assertThat(ask.bed).isNull()
        assertThat(RoutineOrganizer.organize(weekdays())).isInstanceOf(OrganizeOutcome.NeedsWindow::class.java)
        // The times said in the request are enough.
        assertThat(RoutineOrganizer.organize(noBed, bedAt = 23 * 60)).isInstanceOf(OrganizeOutcome.Organized::class.java)
    }

    @Test
    fun aDayThatIsTooShortOrTooLongIsAProblem() {
        val short = RoutineOrganizer.organize(weekdays(), 9 * 60, 12 * 60)
        assertThat(short).isInstanceOf(OrganizeOutcome.Problem::class.java)
        assertThat((short as OrganizeOutcome.Problem).message).contains("What time does your day start and end?")
        assertThat(RoutineOrganizer.organize(weekdays(), 6 * 60, 5 * 60)).isInstanceOf(OrganizeOutcome.Problem::class.java)
    }

    @Test
    fun overlappingStepsMoveApart() {
        val day = weekdays(
            step(1, "Wake up", StepKind.WAKE, 6),
            step(2, "Gym", StepKind.EXERCISE, 7, length = 60),
            step(3, "Breakfast", StepKind.MEAL, 7, 30, length = 30),
            step(4, "Work", StepKind.WORK, 9, length = 8 * 60),
            step(5, "Study", StepKind.STUDY, 16, length = 90),
            step(6, "Bed", StepKind.BED, 22, 30),
        )
        val result = organized(day)
        assertProper(result.schedule, 6 * 60, 22 * 60 + 30)
        val steps = result.schedule.steps.associateBy { it.id }
        assertThat(steps.getValue(3).startMinutes).isEqualTo(8 * 60) // after the gym
        assertThat(steps.getValue(5).startMinutes).isEqualTo(17 * 60) // after work
        assertThat(steps.getValue(5).durationMinutes).isEqualTo(90)
        assertThat(result.notes).contains("Moved “Breakfast” to 8:00 AM (it overlapped “Gym”)")
        assertThat(result.notes).contains("Moved “Study” to 5:00 PM (it overlapped “Work”)")
        // A long work day without a break gets lunch in the middle.
        assertThat(result.schedule.titled("Lunch")).hasSize(1)
        assertThat(result.notes.any { it.startsWith("Split “Work” for “Lunch”") }).isTrue()
    }

    @Test
    fun aStepRunningIntoWorkEndsBeforeItInstead() {
        val day = weekdays(
            step(1, "Wake up", StepKind.WAKE, 6),
            step(2, "Gym", StepKind.EXERCISE, 8, 30, length = 60),
            step(3, "Work", StepKind.WORK, 9, length = 4 * 60),
            step(4, "Bed", StepKind.BED, 22),
        )
        val result = organized(day)
        val gym = result.schedule.steps.first { it.id == 2L }
        assertThat(gym.startMinutes).isEqualTo(8 * 60)
        assertThat(result.schedule.steps.first { it.id == 3L }.startMinutes).isEqualTo(9 * 60)
        assertThat(result.notes).contains("Moved “Gym” to 8:00 AM, so it ends when “Work” starts")
    }

    @Test
    fun stepsOutsideTheDayMoveIn() {
        val day = weekend(
            step(1, "Wake up", StepKind.WAKE, 7),
            step(2, "Gaming", StepKind.FREE, 23, 30, length = 60),
            step(3, "Run", StepKind.EXERCISE, 6, length = 30),
            step(4, "Bed", StepKind.BED, 22, 30),
        )
        val result = organized(day)
        assertProper(result.schedule, 7 * 60, 22 * 60 + 30)
        val gaming = result.schedule.steps.first { it.id == 2L }
        assertThat(gaming.startMinutes + gaming.durationMinutes).isAtMost(22 * 60 + 30)
        assertThat(result.schedule.steps.first { it.id == 3L }.startMinutes).isAtLeast(7 * 60)
        assertThat(result.notes.any { it.contains("“Gaming”") && it.endsWith("(it was after bedtime)") }).isTrue()
        assertThat(result.notes.any { it.contains("“Run”") && it.endsWith("(it was before you wake up)") }).isTrue()
    }

    @Test
    fun idleTimeBecomesFreeTimeAndFreeTimeGrows() {
        val day = weekend(
            step(1, "Wake up", StepKind.WAKE, 8),
            step(2, "Breakfast", StepKind.MEAL, 8, 15, length = 30),
            step(3, "Study", StepKind.STUDY, 9, length = 2 * 60),
            step(4, "Lunch", StepKind.MEAL, 13, length = 45),
            step(5, "Free time", StepKind.FREE, 15, length = 3 * 60),
            step(6, "Dinner", StepKind.MEAL, 20, length = 45),
            step(7, "Bed", StepKind.BED, 22),
        )
        val result = organized(day)
        val steps = result.schedule.steps
        assertProper(result.schedule, 8 * 60, 22 * 60)
        // 18:00–20:00 was idle after free time: that free time now lasts until dinner.
        assertThat(steps.first { it.id == 5L }.let { it.startMinutes + it.durationMinutes }).isAtLeast(20 * 60)
        // No idle hour is left between waking up and bedtime.
        val blocks = steps.filter { it.durationMinutes > 0 }.sortedBy { it.startMinutes }
        blocks.zipWithNext().forEach { (a, b) -> assertThat(b.startMinutes - (a.startMinutes + a.durationMinutes)).isLessThan(RoutineOrganizer.IDLE_MINUTES) }
        assertThat(22 * 60 - blocks.last().let { it.startMinutes + it.durationMinutes }).isLessThan(RoutineOrganizer.IDLE_MINUTES)
    }

    @Test
    fun aDayPastMidnightWorks() {
        val result = organized(weekend(), wake = 10 * 60, bed = 1 * 60)
        assertProper(result.schedule, 10 * 60, 1 * 60)
        assertThat(result.schedule.titled("Sleep").single().startMinutes).isEqualTo(60)
        assertThat(result.schedule.titled("Breakfast").single().startMinutes).isEqualTo(10 * 60 + 30)
    }

    @Test
    fun anOrganizedRoutineHasNothingMoreToDo() {
        val first = organized(weekdays(), wake = 6 * 60 + 30, bed = 22 * 60 + 30).schedule
        val again = organized(first.copy(steps = first.steps.mapIndexed { i, s -> s.copy(id = i + 1L) }))
        assertThat(again.notes).isEmpty()
        assertThat(again.changed).isEmpty()
    }

    @Test
    fun theWindowIsReadFromTheRoutine() {
        val day = weekdays(step(1, "Wake up", StepKind.WAKE, 6, 30), step(2, "Bed", StepKind.BED, 23))
        assertThat(RoutineOrganizer.window(day)).isEqualTo(6 * 60 + 30 to 23 * 60)
        assertThat(RoutineOrganizer.window(weekdays(step(1, "Wake up", StepKind.WAKE, 6)))).isNull()
        assertThat(RoutineOrganizer.isWorkDays(DayRoutineRules.WEEKDAYS)).isTrue()
        assertThat(RoutineOrganizer.isWorkDays(java.time.DayOfWeek.entries.toSet())).isFalse()
    }

    @Test
    fun tapToAnswerRepliesUseWhatTheRoutineKnows() {
        assertThat(RoutineCards.dayWindowReplies(null, null, null)).containsExactly(
            "Organize my routine from 6:00 AM to 10:00 PM",
            "Organize my routine from 6:30 AM to 10:30 PM",
            "Organize my routine from 7:00 AM to 11:00 PM",
        ).inOrder()
        assertThat(RoutineCards.dayWindowReplies(DayRoutineRules.WEEKDAYS, 6 * 60, null).first())
            .isEqualTo("Organize my routine for weekdays from 6:00 AM to 10:00 PM")
    }
}
