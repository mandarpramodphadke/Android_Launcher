package com.ailauncher.data.dayroutine

import androidx.room.withTransaction
import com.ailauncher.data.local.AppDatabase
import com.ailauncher.data.local.entity.DayCheckEntity
import com.ailauncher.data.local.entity.DayRecordEntity
import com.ailauncher.data.local.entity.DayScheduleEntity
import com.ailauncher.data.local.entity.DayStepEntity
import com.ailauncher.domain.dayroutine.DayRecord
import com.ailauncher.domain.dayroutine.DayRoutineRepository
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.dayroutine.StepKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** DAILY_ROUTINE (database v10). */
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
            val since = schedules.minOf { it.createdAt }.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
            val last = dao.lastRecordBefore(today.toEpochDay())?.let(LocalDate::ofEpochDay)
            val missing = DayRoutineRules.daysToBackfill(last, since, today)
            dao.upsertRecords(missing.map { record(it, schedules) })
            dao.upsertRecords(listOf(record(today, schedules)))
        }
    }

    override suspend fun clearHistory() = mutex.withLock { dao.clearHistory() }

    /** Today's (or [date]'s) record from the schedule as it is now and what was ticked. */
    private suspend fun updateRecord(date: LocalDate) {
        dao.upsertRecords(listOf(record(date, schedules())))
    }

    private suspend fun record(date: LocalDate, schedules: List<DaySchedule>): DayRecordEntity {
        val schedule = DayRoutineRules.scheduleFor(date, schedules)
        val ids = schedule?.steps.orEmpty().map { it.id }.toSet()
        val done = if (ids.isEmpty()) 0 else dao.checks(date.toEpochDay()).count { it.stepId in ids }
        return DayRecordEntity(date.toEpochDay(), schedule?.name.orEmpty(), ids.size, done)
    }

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
