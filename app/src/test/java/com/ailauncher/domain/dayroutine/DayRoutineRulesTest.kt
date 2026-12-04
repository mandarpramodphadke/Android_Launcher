package com.ailauncher.domain.dayroutine

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DayRoutineRulesTest {

    private val thursday = LocalDate.of(2026, 12, 3)

    private val weekdays = DaySchedule(
        id = 1,
        name = "Weekdays",
        days = DayRoutineRules.WEEKDAYS,
        steps = listOf(
            RoutineStep(1, "Wake up", StepKind.WAKE, 6 * 60 + 30),
            RoutineStep(2, "Gym", StepKind.EXERCISE, 7 * 60, 60),
            RoutineStep(3, "Work", StepKind.WORK, 9 * 60, 8 * 60),
            RoutineStep(4, "Bed", StepKind.BED, 22 * 60 + 30),
        ),
    )
    private val weekend = DaySchedule(id = 2, name = "Weekends", days = DayRoutineRules.WEEKEND, steps = listOf(RoutineStep(5, "Run", StepKind.EXERCISE, 8 * 60, 45)))

    @Test
    fun eachDayFindsItsSchedule() {
        val schedules = listOf(weekdays, weekend)
        assertThat(DayRoutineRules.scheduleFor(thursday, schedules)?.name).isEqualTo("Weekdays")
        assertThat(DayRoutineRules.scheduleFor(thursday.plusDays(2), schedules)?.name).isEqualTo("Weekends")
        assertThat(DayRoutineRules.scheduleFor(thursday, listOf(weekend))).isNull()
    }

    @Test
    fun schedulesNeedANameDaysAndNoSharedDays() {
        assertThat(DayRoutineRules.problem(weekdays.copy(name = " "), emptyList())).contains("name")
        assertThat(DayRoutineRules.problem(weekdays.copy(days = emptySet()), emptyList())).contains("at least one day")
        val clash = DayRoutineRules.problem(weekend.copy(id = 3, days = setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)), listOf(weekdays))
        assertThat(clash).isEqualTo("Friday is already in \"Weekdays\". Take it out there first.")
        // Editing a schedule doesn't clash with itself.
        assertThat(DayRoutineRules.problem(weekdays, listOf(weekdays, weekend))).isNull()
        assertThat(DayRoutineRules.problem(weekdays.copy(steps = listOf(RoutineStep(title = "", startMinutes = 60))), emptyList())).contains("name")
        assertThat(DayRoutineRules.stepProblem(RoutineStep(title = "Nap", startMinutes = 24 * 60))).contains("time")
        assertThat(DayRoutineRules.stepProblem(RoutineStep(title = "Nap", startMinutes = 60, durationMinutes = 13 * 60))).contains("12 hours")
    }

    @Test
    fun stepsKnowWhereTheyStand() {
        // 7:20: wake-up wasn't ticked, gym is on now, work is next, bed later.
        val view = DayRoutineRules.dayView(thursday, weekdays, done = emptyMap(), nowMinutes = 7 * 60 + 20)
        assertThat(view.steps.map { it.state }).containsExactly(StepState.MISSED, StepState.NOW, StepState.NEXT, StepState.LATER).inOrder()
        assertThat(view.current?.step?.title).isEqualTo("Gym")
        assertThat(view.next?.step?.title).isEqualTo("Work")
        // A step without a duration lasts until the next one: 6:45 is still "wake up".
        val early = DayRoutineRules.dayView(thursday, weekdays, done = emptyMap(), nowMinutes = 6 * 60 + 45)
        assertThat(early.current?.step?.title).isEqualTo("Wake up")
        // Ticked steps are done whatever the time.
        val ticked = DayRoutineRules.dayView(thursday, weekdays, done = mapOf(1L to 1L, 2L to 2L), nowMinutes = 7 * 60 + 20)
        assertThat(ticked.done).isEqualTo(2)
        assertThat(ticked.fraction).isWithin(0.001f).of(0.5f)
        // The last step without a duration runs to midnight.
        val late = DayRoutineRules.dayView(thursday, weekdays, done = emptyMap(), nowMinutes = 23 * 60 + 59)
        assertThat(late.steps.last().state).isEqualTo(StepState.NOW)
        // A day already over: everything not ticked was missed.
        val past = DayRoutineRules.dayView(thursday, weekdays, done = mapOf(3L to 1L), nowMinutes = DayRoutineRules.MINUTES_PER_DAY)
        assertThat(past.steps.map { it.state }).containsExactly(StepState.MISSED, StepState.MISSED, StepState.DONE, StepState.MISSED).inOrder()
    }

    @Test
    fun stepsAreShownInTimeOrder() {
        val shuffled = weekdays.copy(steps = weekdays.steps.reversed())
        assertThat(DayRoutineRules.dayView(thursday, shuffled, emptyMap(), 0).steps.map { it.step.title }).containsExactly("Wake up", "Gym", "Work", "Bed").inOrder()
    }

    @Test
    fun levelsFollowHowMuchWasDone() {
        fun level(total: Int, done: Int) = DayRoutineRules.level(DayRecord(thursday, "W", total, done))
        assertThat(DayRoutineRules.level(null)).isEqualTo(-1)
        assertThat(level(0, 0)).isEqualTo(-1)
        assertThat(level(8, 0)).isEqualTo(0)
        assertThat(level(8, 3)).isEqualTo(1)
        assertThat(level(8, 4)).isEqualTo(2)
        assertThat(level(8, 6)).isEqualTo(3)
        assertThat(level(8, 8)).isEqualTo(4)
    }

    @Test
    fun gridEndsWithThisWeekAndStartsOnMonday() {
        val records = mapOf(thursday to DayRecord(thursday, "W", 4, 4), thursday.minusDays(1) to DayRecord(thursday.minusDays(1), "W", 4, 1))
        val grid = DayRoutineRules.grid(records, thursday, weeks = 26)
        assertThat(grid).hasSize(26)
        grid.forEach { assertThat(it).hasSize(7) }
        val last = grid.last()
        assertThat(last[0]?.date?.dayOfWeek).isEqualTo(DayOfWeek.MONDAY)
        assertThat(last[3]?.date).isEqualTo(thursday)
        assertThat(last[3]?.level).isEqualTo(4)
        assertThat(last[2]?.level).isEqualTo(1)
        // Friday to Sunday are still to come.
        assertThat(last.subList(4, 7)).containsExactly(null, null, null)
        assertThat(grid.first()[0]?.date).isEqualTo(LocalDate.of(2026, 6, 8))
    }

    @Test
    fun streaksCountCompleteDaysAndSkipDaysWithoutARoutine() {
        val r = mutableMapOf<LocalDate, DayRecord>()
        fun day(offset: Long, total: Int, done: Int) {
            val d = thursday.minusDays(offset)
            r[d] = DayRecord(d, "W", total, done)
        }
        day(6, 4, 2) // broke the streak
        day(5, 4, 4)
        day(4, 4, 4)
        day(3, 0, 0) // no routine that day: doesn't break it
        day(2, 4, 4)
        day(1, 4, 4)
        day(0, 4, 1) // today, still going
        val stats = DayRoutineRules.stats(r, thursday)
        assertThat(stats.currentStreak).isEqualTo(4)
        assertThat(stats.longestStreak).isEqualTo(4)
        assertThat(stats.perfectDays).isEqualTo(4)
        assertThat(stats.trackedDays).isEqualTo(6)
        assertThat(stats.completion!!).isWithin(0.001f).of(19f / 24f)
        // Finishing today extends it.
        day(0, 4, 4)
        assertThat(DayRoutineRules.stats(r, thursday).currentStreak).isEqualTo(5)
        // Nothing recorded yet.
        val empty = DayRoutineRules.stats(emptyMap(), thursday)
        assertThat(empty.currentStreak).isEqualTo(0)
        assertThat(empty.completion).isNull()
    }

    @Test
    fun missedDaysAreFilledInFromTheLastRecordOrTheFirstSchedule() {
        assertThat(DayRoutineRules.daysToBackfill(thursday.minusDays(3), thursday.minusDays(30), thursday))
            .containsExactly(thursday.minusDays(2), thursday.minusDays(1)).inOrder()
        assertThat(DayRoutineRules.daysToBackfill(null, thursday.minusDays(2), thursday)).containsExactly(thursday.minusDays(2), thursday.minusDays(1))
        assertThat(DayRoutineRules.daysToBackfill(thursday.minusDays(1), thursday.minusDays(9), thursday)).isEmpty()
        assertThat(DayRoutineRules.daysToBackfill(null, thursday, thursday)).isEmpty()
        assertThat(DayRoutineRules.daysToBackfill(null, thursday.minusYears(3), thursday)).hasSize(DayRoutineRules.BACKFILL_DAYS)
    }

    @Test
    fun textAndTemplates() {
        assertThat(DayRoutineRules.timeText(6 * 60 + 5, use24Hour = true)).isEqualTo("6:05")
        assertThat(DayRoutineRules.timeText(22 * 60 + 30, use24Hour = false)).isEqualTo("10:30 PM")
        assertThat(DayRoutineRules.timeText(0, use24Hour = false)).isEqualTo("12:00 AM")
        assertThat(DayRoutineRules.durationText(90)).isEqualTo("1 h 30 min")
        assertThat(DayRoutineRules.daysText(DayRoutineRules.WEEKDAYS)).isEqualTo("Mon–Fri")
        assertThat(DayRoutineRules.daysText(setOf(DayOfWeek.SUNDAY, DayOfWeek.WEDNESDAY))).isEqualTo("Wed, Sun")
        val templates = DayRoutineRules.templates()
        assertThat(templates.map { it.name }).containsExactly("Weekdays", "Weekends")
        templates.forEach { t -> assertThat(DayRoutineRules.problem(t, templates.filter { it !== t })).isNull() }
        assertThat(templates.flatMap { it.days }.toSet()).hasSize(7)
    }
}
