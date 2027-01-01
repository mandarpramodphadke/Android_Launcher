package com.ailauncher.data.dayroutine

import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.dayroutine.RoutineStep
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DayRoutineAlarmsTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val weekdays = DaySchedule(1, "Weekdays", DayRoutineRules.WEEKDAYS, listOf(RoutineStep(1, "Wake up", startMinutes = 390), RoutineStep(2, "Bed", startMinutes = 1350)), remind = true)
    private val weekend = DaySchedule(2, "Weekends", DayRoutineRules.WEEKEND, listOf(RoutineStep(3, "Run", startMinutes = 480)), remind = false)

    @Test
    fun nothingIsArmedWithoutReminders() {
        val now = ZonedDateTime.of(2026, 12, 3, 5, 0, 0, 0, zone)
        assertThat(DayRoutineAlarms.next(listOf(weekdays.copy(remind = false), weekend), now)).isNull()
    }

    @Test
    fun theNextStepRingsAndWeekendsWithoutRemindersAreSkipped() {
        // Thursday 5:00 → Thursday 6:30.
        val thursday = ZonedDateTime.of(2026, 12, 3, 5, 0, 0, 0, zone)
        val first = DayRoutineAlarms.next(listOf(weekdays, weekend), thursday)!!
        assertThat(first.step.title).isEqualTo("Wake up")
        assertThat(first.atMillis).isEqualTo(ZonedDateTime.of(2026, 12, 3, 6, 30, 0, 0, zone).toInstant().toEpochMilli())
        // A step starting this very minute has already rung: the next one is due.
        val atWake = DayRoutineAlarms.next(listOf(weekdays, weekend), thursday.withHour(6).withMinute(30))!!
        assertThat(atWake.step.title).isEqualTo("Bed")
        // Friday 23:00 → Monday 6:30 (the weekend has no reminders).
        val friday = ZonedDateTime.of(2026, 12, 4, 23, 0, 0, 0, zone)
        val monday = DayRoutineAlarms.next(listOf(weekdays, weekend), friday)!!
        assertThat(monday.date).isEqualTo(LocalDate.of(2026, 12, 7))
        assertThat(monday.step.title).isEqualTo("Wake up")
    }

    @Test
    fun nothingRingsOnAHoliday() {
        // ROUTINE_HOLIDAYS: Thursday 5:00 with Thursday and Friday off → Monday 6:30.
        val thursday = ZonedDateTime.of(2026, 12, 3, 5, 0, 0, 0, zone)
        val off = RoutineHoliday(1, "Trip", LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 4))
        val next = DayRoutineAlarms.next(listOf(weekdays, weekend), thursday, listOf(off))!!
        assertThat(next.date).isEqualTo(LocalDate.of(2026, 12, 7))
        assertThat(next.step.title).isEqualTo("Wake up")
        // A holiday longer than a week is looked past too.
        val long = RoutineHoliday(2, "Leave", LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 20))
        assertThat(DayRoutineAlarms.next(listOf(weekdays), thursday, listOf(long))!!.date).isEqualTo(LocalDate.of(2026, 12, 21))
    }
}
