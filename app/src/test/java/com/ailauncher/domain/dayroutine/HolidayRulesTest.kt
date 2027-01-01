package com.ailauncher.domain.dayroutine

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

/** ROUTINE_HOLIDAYS (1.38): on a holiday the routine is blank. */
class HolidayRulesTest {

    private val thursday = LocalDate.of(2026, 12, 3)
    private val weekdays = DaySchedule(
        id = 1,
        name = "Weekdays",
        days = DayRoutineRules.WEEKDAYS,
        steps = listOf(RoutineStep(1, "Wake up", StepKind.WAKE, 390), RoutineStep(2, "Gym", StepKind.EXERCISE, 420, 60)),
    )
    private val diwali = RoutineHoliday(1, "Diwali", LocalDate.of(2026, 12, 4))
    private val christmas = RoutineHoliday(2, "Christmas break", LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 31))

    @Test
    fun aHolidayHasNoSchedule() {
        val holidays = listOf(diwali, christmas)
        assertThat(DayRoutineRules.scheduleOn(thursday, listOf(weekdays), holidays)?.name).isEqualTo("Weekdays")
        assertThat(DayRoutineRules.scheduleOn(thursday.plusDays(1), listOf(weekdays), holidays)).isNull()
        assertThat(DayRoutineRules.scheduleOn(LocalDate.of(2026, 12, 24), listOf(weekdays), holidays)).isNull()
        assertThat(DayRoutineRules.scheduleOn(LocalDate.of(2027, 1, 1), listOf(weekdays), holidays)?.name).isEqualTo("Weekdays")

        val view = DayRoutineRules.dayView(thursday.plusDays(1), listOf(weekdays), holidays, emptyMap(), 8 * 60)
        assertThat(view.holiday).isEqualTo(diwali)
        assertThat(view.schedule).isNull()
        assertThat(view.steps).isEmpty()
        assertThat(view.total).isEqualTo(0)
        assertThat(DayRoutineRules.dayView(thursday, listOf(weekdays), holidays, emptyMap(), 8 * 60).holiday).isNull()
    }

    @Test
    fun overlappingHolidaysNameTheShortest() {
        val eve = RoutineHoliday(3, "Christmas Eve", LocalDate.of(2026, 12, 24))
        val all = listOf(christmas, eve)
        assertThat(DayRoutineRules.holidayOn(LocalDate.of(2026, 12, 24), all)).isEqualTo(eve)
        assertThat(DayRoutineRules.holidayOn(LocalDate.of(2026, 12, 23), all)).isEqualTo(christmas)
        assertThat(DayRoutineRules.holidayOn(LocalDate.of(2026, 12, 19), all)).isNull()
    }

    @Test
    fun holidaysAreCheckedBeforeSaving() {
        val others = listOf(diwali, christmas)
        assertThat(DayRoutineRules.holidayProblem(RoutineHoliday(start = LocalDate.of(2027, 1, 26), name = "Republic Day"), others, thursday)).isNull()
        assertThat(DayRoutineRules.holidayProblem(RoutineHoliday(name = "x".repeat(41), start = thursday), others, thursday)).contains("shorter name")
        assertThat(DayRoutineRules.holidayProblem(RoutineHoliday(start = thursday, end = thursday.minusDays(1)), others, thursday)).contains("before the first")
        assertThat(DayRoutineRules.holidayProblem(RoutineHoliday(start = thursday.plusYears(1), end = thursday.plusYears(1).plusDays(90)), others, thursday)).contains("90 days")
        // Days that are already a holiday.
        assertThat(DayRoutineRules.holidayProblem(RoutineHoliday(start = LocalDate.of(2026, 12, 4)), others, thursday))
            .isEqualTo("Fri 4 Dec is already a holiday (Diwali).")
        assertThat(DayRoutineRules.holidayProblem(RoutineHoliday(start = LocalDate.of(2026, 12, 24), end = LocalDate.of(2026, 12, 26)), others, thursday))
            .isEqualTo("24–26 Dec are already in Christmas break (20–31 Dec).")
        // A holiday that only overlaps one is fine; editing one doesn't clash with itself.
        assertThat(DayRoutineRules.holidayProblem(RoutineHoliday(start = LocalDate.of(2026, 12, 28), end = LocalDate.of(2027, 1, 3)), others, thursday)).isNull()
        assertThat(DayRoutineRules.holidayProblem(christmas.copy(name = "Winter break"), others, thursday)).isNull()
        val full = (1..DayRoutineRules.MAX_HOLIDAYS).map { RoutineHoliday(it.toLong(), start = thursday.plusYears(2).plusDays(it.toLong())) }
        assertThat(DayRoutineRules.holidayProblem(RoutineHoliday(start = thursday.plusDays(10)), full, thursday)).contains("100 holidays")
    }

    @Test
    fun takingDaysOutShortensOrSplitsAHoliday() {
        // The middle of Christmas break: split in two (the second part is new).
        val middle = DayRoutineRules.cut(listOf(diwali, christmas), LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 25))
        assertThat(middle.delete).isEmpty()
        assertThat(middle.save).containsExactly(
            christmas.copy(end = LocalDate.of(2026, 12, 23)),
            christmas.copy(id = 0, start = LocalDate.of(2026, 12, 26)),
        ).inOrder()
        // An edge: shortened.
        assertThat(DayRoutineRules.cut(listOf(christmas), LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 21)).save)
            .containsExactly(christmas.copy(start = LocalDate.of(2026, 12, 22)))
        assertThat(DayRoutineRules.cut(listOf(christmas), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 31)).save)
            .containsExactly(christmas.copy(end = LocalDate.of(2026, 12, 30)))
        // Covered: deleted. Not a holiday: nothing.
        assertThat(DayRoutineRules.cut(listOf(diwali, christmas), LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 4)).delete).containsExactly(diwali)
        assertThat(DayRoutineRules.cut(listOf(diwali, christmas), thursday, thursday).isEmpty).isTrue()
    }

    @Test
    fun datesAndWhenReadNaturally() {
        assertThat(DayRoutineRules.datesText(diwali, thursday)).isEqualTo("Fri 4 Dec")
        assertThat(DayRoutineRules.datesText(christmas, thursday)).isEqualTo("20–31 Dec")
        assertThat(DayRoutineRules.datesText(RoutineHoliday(start = LocalDate.of(2026, 12, 30), end = LocalDate.of(2027, 1, 2)), thursday))
            .isEqualTo("30 Dec 2026 – 2 Jan 2027")
        assertThat(DayRoutineRules.datesText(RoutineHoliday(start = LocalDate.of(2026, 11, 28), end = LocalDate.of(2026, 12, 2)), thursday)).isEqualTo("28 Nov – 2 Dec")
        assertThat(DayRoutineRules.datesText(RoutineHoliday(start = LocalDate.of(2027, 1, 26)), thursday)).isEqualTo("Tue 26 Jan 2027")

        assertThat(DayRoutineRules.whenText(diwali, thursday)).isEqualTo("tomorrow")
        assertThat(DayRoutineRules.whenText(diwali, diwali.start)).isEqualTo("today")
        assertThat(DayRoutineRules.whenText(christmas, thursday)).isEqualTo("in 17 days")
        assertThat(DayRoutineRules.whenText(christmas, LocalDate.of(2026, 12, 22))).isEqualTo("now, until Thu 31 Dec")
        assertThat(DayRoutineRules.whenText(diwali, LocalDate.of(2026, 12, 5))).isNull()
        assertThat(RoutineHoliday(start = thursday).label).isEqualTo("Holiday")
        assertThat(christmas.days).isEqualTo(12)
    }

    @Test
    fun upcomingAndPast() {
        val old = RoutineHoliday(3, "Old", LocalDate.of(2026, 11, 1))
        val today = RoutineHoliday(4, "Today", thursday)
        val all = listOf(christmas, old, diwali, today)
        assertThat(DayRoutineRules.upcoming(all, thursday)).containsExactly(today, diwali, christmas).inOrder()
        assertThat(DayRoutineRules.past(all, thursday)).containsExactly(old)
    }

    @Test
    fun theGridMarksHolidays() {
        val records = mapOf(thursday.minusDays(1) to DayRecord(thursday.minusDays(1), "Weekdays", 2, 2))
        val off = RoutineHoliday(5, "Off", thursday.minusDays(2))
        val cells = DayRoutineRules.grid(records, thursday, weeks = 1, holidays = listOf(off)).flatten().filterNotNull()
        assertThat(cells.single { it.date == off.start }.holiday).isEqualTo(off)
        assertThat(cells.single { it.date == thursday.minusDays(1) }.holiday).isNull()
        // A holiday record (nothing to do) doesn't break the streak.
        val streak = mapOf(
            thursday.minusDays(2) to DayRecord(thursday.minusDays(2), "Weekdays", 2, 2),
            thursday.minusDays(1) to DayRecord(thursday.minusDays(1), "", 0, 0),
            thursday to DayRecord(thursday, "Weekdays", 2, 2),
        )
        assertThat(DayRoutineRules.stats(streak, thursday).currentStreak).isEqualTo(2)
    }
}
