package com.ailauncher.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * DAILY_ROUTINE (database v10): the user's day schedules, their steps, what was ticked off on
 * which day, and one summary row per day for the contribution grid. Days are stored as epoch days
 * (LocalDate.toEpochDay) and days of the week as "1,2,3" (ISO: Monday = 1).
 */

@Entity(tableName = "day_schedules")
data class DayScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val days: String,
    val remind: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "day_steps", indices = [Index("scheduleId")])
data class DayStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scheduleId: Long,
    val title: String,
    val kind: String,
    val startMinutes: Int,
    val durationMinutes: Int,
)

/** A step ticked off on a day. [title] is kept so the history still reads if the step is deleted. */
@Entity(tableName = "day_checks", primaryKeys = ["epochDay", "stepId"])
data class DayCheckEntity(
    val epochDay: Long,
    val stepId: Long,
    val title: String,
    val doneAt: Long,
)

/** How a day went, kept as it was (editing a schedule later doesn't rewrite the past). */
@Entity(tableName = "day_records")
data class DayRecordEntity(
    @PrimaryKey val epochDay: Long,
    val scheduleName: String,
    val total: Int,
    val done: Int,
)

/** ROUTINE_HOLIDAYS (database v11): days off, [startDay] to [endDay] (epoch days, inclusive). */
@Entity(tableName = "day_holidays")
data class DayHolidayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startDay: Long,
    val endDay: Long,
    val createdAt: Long,
)
