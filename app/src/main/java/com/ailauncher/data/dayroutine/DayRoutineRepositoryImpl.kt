package com.ailauncher.data.dayroutine

import androidx.room.withTransaction
import com.ailauncher.BuildConfig
import com.ailauncher.data.local.AppDatabase
import com.ailauncher.data.local.entity.DayCheckEntity
import com.ailauncher.data.local.entity.DayHolidayEntity
import com.ailauncher.data.local.entity.DayRecordEntity
import com.ailauncher.data.local.entity.DayScheduleEntity
import com.ailauncher.data.local.entity.DayStepEntity
import com.ailauncher.domain.dayroutine.DayRecord
import com.ailauncher.domain.dayroutine.DayRoutineRepository
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.dayroutine.StepKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** DAILY_ROUTINE (database v10); ROUTINE_HOLIDAYS (v11). */
@Singleton
class DayRoutineRepositoryImpl @Inject constructor(
    private val db: AppDatabase,
) : DayRoutineRepository {
    private val dao get() = db.dayRoutineDao()
    private val mutex = Mutex()

    override val schedules: Flow<List<DaySchedule>> = combine(dao.observeSchedules(), dao.observeSteps()) { schedules, steps ->
        assemble(schedules, steps)
    }.distinctUntilChanged()

    override suspend fun schedules(): List<DaySchedule> = assemble(dao.schedules(), dao.steps())

    override suspend fun save(schedule: DaySchedule): Long = mutex.withLock {
        val now = System.currentTimeMillis()
        val id = db.withTransaction {
            val id = if (schedule.id == 0L) {
                dao.insertSchedule(DayScheduleEntity(name = schedule.name.trim(), days = encodeDays(schedule.days), remind = schedule.remind, createdAt = now, updatedAt = now))
            } else {
                dao.updateSchedule(schedule.id, schedule.name.trim(), encodeDays(schedule.days), schedule.remind, now)
                schedule.id
            }
            // Steps keep their ids when edited, so what was ticked off today stays ticked.
            val existing = dao.stepsOf(id).associateBy { it.id }
            val kept = schedule.steps.filter { it.id != 0L && it.id in existing }.map { it.id }.toSet()
            dao.deleteSteps(existing.keys.filter { it !in kept })
            schedule.steps.forEach { step ->
                if (step.id in kept) {
                    dao.updateStep(step.id, step.title.trim(), step.kind.name, step.startMinutes, step.durationMinutes)
                } else {
                    dao.insertStep(DayStepEntity(scheduleId = id, title = step.title.trim(), kind = step.kind.name, startMinutes = step.startMinutes, durationMinutes = step.durationMinutes))
                }
            }
            id
        }
        updateRecord(LocalDate.now())
        id
    }

    override suspend fun delete(id: Long) {
        mutex.withLock {
            db.withTransaction {
                dao.deleteStepsOf(id)
                dao.deleteSchedule(id)
            }
            updateRecord(LocalDate.now())
        }
    }

    override fun checks(date: LocalDate): Flow<Map<Long, Long>> =
        dao.observeChecks(date.toEpochDay()).map { list -> list.associate { it.stepId to it.doneAt } }.distinctUntilChanged()

    override fun checkTitles(date: LocalDate): Flow<List<String>> =
        dao.observeChecks(date.toEpochDay()).map { list -> list.sortedBy { it.doneAt }.map { it.title } }.distinctUntilChanged()

    override suspend fun setDone(date: LocalDate, step: RoutineStep, done: Boolean, at: Long) {
        mutex.withLock {
            if (done) dao.upsertCheck(DayCheckEntity(date.toEpochDay(), step.id, step.title, at)) else dao.deleteCheck(date.toEpochDay(), step.id)
            updateRecord(date)
        }
    }

    override val records: Flow<Map<LocalDate, DayRecord>> = dao.observeRecords().map { list ->
        list.associate { LocalDate.ofEpochDay(it.epochDay) to DayRecord(LocalDate.ofEpochDay(it.epochDay), it.scheduleName, it.total, it.done) }
    }.distinctUntilChanged()

    override suspend fun refresh(today: LocalDate) {
        mutex.withLock {
            val schedules = schedules()
            if (schedules.isEmpty()) return@withLock
            val holidays = holidays()
            val since = schedules.minOf { it.createdAt }.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
            val last = dao.lastRecordBefore(today.toEpochDay())?.let(LocalDate::ofEpochDay)
            val missing = DayRoutineRules.daysToBackfill(last, since, today)
            dao.upsertRecords(missing.map { record(it, schedules, holidays) })
            dao.upsertRecords(listOf(record(today, schedules, holidays)))
        }
    }

    override suspend fun clearHistory() = mutex.withLock { dao.clearHistory() }

    override val holidays: Flow<List<RoutineHoliday>> =
        if (!BuildConfig.ROUTINE_HOLIDAYS) flowOf(emptyList()) else dao.observeHolidays().map { list -> list.map(::holiday) }.distinctUntilChanged()

    override suspend fun holidays(): List<RoutineHoliday> = if (!BuildConfig.ROUTINE_HOLIDAYS) emptyList() else dao.holidays().map(::holiday)

    override suspend fun saveHoliday(holiday: RoutineHoliday): Long = mutex.withLock {
        if (!BuildConfig.ROUTINE_HOLIDAYS) return@withLock 0L
        val name = holiday.name.trim().take(DayRoutineRules.MAX_NAME)
        val before = holidays().firstOrNull { it.id == holiday.id && holiday.id != 0L }
        val id = if (before == null) {
            dao.insertHoliday(DayHolidayEntity(name = name, startDay = holiday.start.toEpochDay(), endDay = holiday.end.toEpochDay(), createdAt = System.currentTimeMillis()))
        } else {
            dao.updateHoliday(before.id, name, holiday.start.toEpochDay(), holiday.end.toEpochDay())
            before.id
        }
        rerecord(listOfNotNull(before, holiday), LocalDate.now())
        id
    }

    override suspend fun deleteHoliday(id: Long) {
        mutex.withLock {
            if (!BuildConfig.ROUTINE_HOLIDAYS) return@withLock
            val gone = holidays().firstOrNull { it.id == id } ?: return@withLock
            dao.deleteHoliday(id)
            rerecord(listOf(gone), LocalDate.now())
        }
    }

    /**
     * The days of [ranges] up to [today] that have a record (and today) get it again, with the
     * holidays as they are now. Days before the routine was started get none.
     */
    private suspend fun rerecord(ranges: List<RoutineHoliday>, today: LocalDate) {
        val schedules = schedules()
        val holidays = holidays()
        val days = ranges.flatMap { range ->
            if (range.start.isAfter(today)) return@flatMap emptyList()
            val to = minOf(range.end, today)
            dao.recordDays(range.start.toEpochDay(), to.toEpochDay()).map(LocalDate::ofEpochDay) +
                listOfNotNull(today.takeIf { it in range && schedules.isNotEmpty() })
        }.distinct()
        if (days.isNotEmpty()) dao.upsertRecords(days.map { record(it, schedules, holidays) })
    }

    /** Today's (or [date]'s) record from the schedule as it is now and what was ticked. */
    private suspend fun updateRecord(date: LocalDate) {
        dao.upsertRecords(listOf(record(date, schedules(), holidays())))
    }

    /** On a holiday, no schedule: a day with nothing to do (it doesn't count for the streak). */
    private suspend fun record(date: LocalDate, schedules: List<DaySchedule>, holidays: List<RoutineHoliday>): DayRecordEntity {
        val schedule = DayRoutineRules.scheduleOn(date, schedules, holidays)
        val ids = schedule?.steps.orEmpty().map { it.id }.toSet()
        val done = if (ids.isEmpty()) 0 else dao.checks(date.toEpochDay()).count { it.stepId in ids }
        return DayRecordEntity(date.toEpochDay(), schedule?.name.orEmpty(), ids.size, done)
    }

    private fun holiday(e: DayHolidayEntity) =
        RoutineHoliday(id = e.id, name = e.name, start = LocalDate.ofEpochDay(e.startDay), end = LocalDate.ofEpochDay(maxOf(e.startDay, e.endDay)), createdAt = e.createdAt)

    private fun assemble(schedules: List<DayScheduleEntity>, steps: List<DayStepEntity>): List<DaySchedule> {
        val bySchedule = steps.groupBy { it.scheduleId }
        return schedules.map { s ->
            DaySchedule(
                id = s.id,
                name = s.name,
                days = decodeDays(s.days),
                steps = DayRoutineRules.sorted(bySchedule[s.id].orEmpty().map { RoutineStep(it.id, it.title, StepKind.fromName(it.kind), it.startMinutes, it.durationMinutes) }),
                remind = s.remind,
                createdAt = s.createdAt,
            )
        }
    }

    companion object {
        fun encodeDays(days: Set<DayOfWeek>): String = days.sorted().joinToString(",") { it.value.toString() }

        fun decodeDays(text: String): Set<DayOfWeek> =
            text.split(',').mapNotNull { it.trim().toIntOrNull()?.takeIf { v -> v in 1..7 }?.let(DayOfWeek::of) }.toSet()
    }
}
