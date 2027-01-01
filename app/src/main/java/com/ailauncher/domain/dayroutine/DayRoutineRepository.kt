package com.ailauncher.domain.dayroutine

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** DAILY_ROUTINE (1.16): the user's day schedules, what was ticked off, and the history. */
interface DayRoutineRepository {
    /** Schedules with their steps (each list sorted by time). */
    val schedules: Flow<List<DaySchedule>>
    suspend fun schedules(): List<DaySchedule>

    /** Inserts ([DaySchedule.id] 0) or updates the schedule and replaces its steps; returns its id. */
    suspend fun save(schedule: DaySchedule): Long
    suspend fun delete(id: Long)

    /** Step id → when it was ticked off on [date]. */
    fun checks(date: LocalDate): Flow<Map<Long, Long>>
    /** The names of the steps ticked off on [date] (as they were named then). */
    fun checkTitles(date: LocalDate): Flow<List<String>>

    suspend fun setDone(date: LocalDate, step: RoutineStep, done: Boolean, at: Long = System.currentTimeMillis())

    /** How each day went, for the contribution grid and streaks. */
    val records: Flow<Map<LocalDate, DayRecord>>

    /**
     * Brings the history up to [today]: days since the last record get one (nothing ticked if the
     * routine wasn't opened), and today's record follows the schedule as it is now.
     */
    suspend fun refresh(today: LocalDate)

    /** Deletes what was ticked off and the history; the schedules stay. */
    suspend fun clearHistory()

    /**
     * ROUTINE_HOLIDAYS (1.38): days off, sorted by their first day (past ones too). Always empty
     * in a build without holidays.
     */
    val holidays: Flow<List<RoutineHoliday>>
    suspend fun holidays(): List<RoutineHoliday>

    /**
     * Adds ([RoutineHoliday.id] 0) or changes a holiday and returns its id. Days of it (and, when
     * changed, of what it was) up to today get their history record again, so a day marked as a
     * holiday afterwards no longer breaks a streak.
     */
    suspend fun saveHoliday(holiday: RoutineHoliday): Long
    suspend fun deleteHoliday(id: Long)
}
