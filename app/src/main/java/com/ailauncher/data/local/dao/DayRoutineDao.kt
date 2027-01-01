package com.ailauncher.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.ailauncher.data.local.entity.DayCheckEntity
import com.ailauncher.data.local.entity.DayHolidayEntity
import com.ailauncher.data.local.entity.DayRecordEntity
import com.ailauncher.data.local.entity.DayScheduleEntity
import com.ailauncher.data.local.entity.DayStepEntity
import kotlinx.coroutines.flow.Flow

/** DAILY_ROUTINE (v10); holidays (v11). */
@Dao
interface DayRoutineDao {
    @Query("SELECT * FROM day_schedules ORDER BY createdAt, id")
    fun observeSchedules(): Flow<List<DayScheduleEntity>>

    @Query("SELECT * FROM day_steps ORDER BY startMinutes, id")
    fun observeSteps(): Flow<List<DayStepEntity>>

    @Query("SELECT * FROM day_schedules ORDER BY createdAt, id")
    suspend fun schedules(): List<DayScheduleEntity>

    @Query("SELECT * FROM day_steps ORDER BY startMinutes, id")
    suspend fun steps(): List<DayStepEntity>

    @Insert
    suspend fun insertSchedule(schedule: DayScheduleEntity): Long

    @Query("UPDATE day_schedules SET name = :name, days = :days, remind = :remind, updatedAt = :at WHERE id = :id")
    suspend fun updateSchedule(id: Long, name: String, days: String, remind: Boolean, at: Long)

    @Query("DELETE FROM day_schedules WHERE id = :id")
    suspend fun deleteSchedule(id: Long)

    @Query("SELECT * FROM day_steps WHERE scheduleId = :scheduleId")
    suspend fun stepsOf(scheduleId: Long): List<DayStepEntity>

    @Insert
    suspend fun insertStep(step: DayStepEntity): Long

    @Query("UPDATE day_steps SET title = :title, kind = :kind, startMinutes = :start, durationMinutes = :duration WHERE id = :id")
    suspend fun updateStep(id: Long, title: String, kind: String, start: Int, duration: Int)

    @Query("DELETE FROM day_steps WHERE id IN (:ids)")
    suspend fun deleteSteps(ids: List<Long>)

    @Query("DELETE FROM day_steps WHERE scheduleId = :scheduleId")
    suspend fun deleteStepsOf(scheduleId: Long)

    @Query("SELECT * FROM day_checks WHERE epochDay = :epochDay")
    fun observeChecks(epochDay: Long): Flow<List<DayCheckEntity>>

    @Query("SELECT * FROM day_checks WHERE epochDay = :epochDay")
    suspend fun checks(epochDay: Long): List<DayCheckEntity>

    @Upsert
    suspend fun upsertCheck(check: DayCheckEntity)

    @Query("DELETE FROM day_checks WHERE epochDay = :epochDay AND stepId = :stepId")
    suspend fun deleteCheck(epochDay: Long, stepId: Long)

    @Query("SELECT * FROM day_records ORDER BY epochDay")
    fun observeRecords(): Flow<List<DayRecordEntity>>

    @Query("SELECT * FROM day_records ORDER BY epochDay")
    suspend fun records(): List<DayRecordEntity>

    @Query("SELECT MAX(epochDay) FROM day_records WHERE epochDay < :before")
    suspend fun lastRecordBefore(before: Long): Long?

    @Upsert
    suspend fun upsertRecords(records: List<DayRecordEntity>)

    @Query("DELETE FROM day_checks")
    suspend fun clearChecks()

    @Query("DELETE FROM day_records")
    suspend fun clearRecords()

    @Query("SELECT * FROM day_holidays ORDER BY startDay, endDay, id")
    fun observeHolidays(): Flow<List<DayHolidayEntity>>

    @Query("SELECT * FROM day_holidays ORDER BY startDay, endDay, id")
    suspend fun holidays(): List<DayHolidayEntity>

    @Insert
    suspend fun insertHoliday(holiday: DayHolidayEntity): Long

    @Query("UPDATE day_holidays SET name = :name, startDay = :startDay, endDay = :endDay WHERE id = :id")
    suspend fun updateHoliday(id: Long, name: String, startDay: Long, endDay: Long)

    @Query("DELETE FROM day_holidays WHERE id = :id")
    suspend fun deleteHoliday(id: Long)

    @Query("DELETE FROM day_holidays")
    suspend fun clearHolidays()

    @Query("SELECT epochDay FROM day_records WHERE epochDay BETWEEN :from AND :to")
    suspend fun recordDays(from: Long, to: Long): List<Long>

    @Transaction
    suspend fun clearHistory() {
        clearChecks()
        clearRecords()
    }
}
