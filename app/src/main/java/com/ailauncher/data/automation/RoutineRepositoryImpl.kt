package com.ailauncher.data.automation

import com.ailauncher.data.local.dao.RoutineDao
import com.ailauncher.data.local.entity.RoutineEntity
import com.ailauncher.data.local.entity.RoutineRunEntity
import com.ailauncher.domain.automation.Routine
import com.ailauncher.domain.automation.RoutineEngine
import com.ailauncher.domain.automation.RoutineRepository
import com.ailauncher.domain.automation.RoutineRules
import com.ailauncher.domain.automation.RoutineRun
import com.ailauncher.domain.automation.RunOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** SMART_ROUTINES: routines and their history in Room (database v9), on the phone only. */
@Singleton
class RoutineRepositoryImpl @Inject constructor(private val dao: RoutineDao) : RoutineRepository {

    override val routines: Flow<List<Routine>> = dao.observe().map { rows -> rows.mapNotNull { it.toDomain() } }

    override suspend fun all(): List<Routine> = dao.all().mapNotNull { it.toDomain() }

    override suspend fun get(id: Long): Routine? = dao.get(id)?.toDomain()

    override suspend fun save(routine: Routine): Long {
        val now = System.currentTimeMillis()
        return if (routine.id == 0L) {
            require(dao.count() < Routine.MAX_ROUTINES) { "You can have ${Routine.MAX_ROUTINES} routines at most." }
            dao.insert(routine.copy(createdAt = now, updatedAt = now).toEntity())
        } else {
            val existing = dao.get(routine.id)
            dao.update(routine.copy(createdAt = existing?.createdAt ?: now, updatedAt = now, lastRunAt = existing?.lastRunAt).toEntity())
            routine.id
        }
    }

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun setEnabled(id: Long, enabled: Boolean) = dao.setEnabled(id, enabled, System.currentTimeMillis())

    override suspend fun markRun(id: Long, atMillis: Long) = dao.markRun(id, atMillis)

    override val history: Flow<List<RoutineRun>> = dao.observeRuns(RoutineEngine.MAX_HISTORY).map { rows ->
        rows.map { r ->
            RoutineRun(
                id = r.id,
                routineId = r.routineId,
                routineName = r.routineName,
                atMillis = r.at,
                trigger = r.trigger,
                outcome = RunOutcome.entries.firstOrNull { it.name == r.outcome } ?: RunOutcome.FAILED,
                detail = r.detail,
            )
        }
    }

    override suspend fun record(run: RoutineRun) {
        dao.insertRun(RoutineRunEntity(0, run.routineId, run.routineName, run.atMillis, run.trigger, run.outcome.name, run.detail))
        dao.trimRuns(RoutineEngine.MAX_HISTORY)
    }

    override suspend fun clearHistory() = dao.clearRuns()

    /** A row whose JSON this version can't read (written by a newer one) is left alone, not lost. */
    private fun RoutineEntity.toDomain(): Routine? {
        val trigger = RoutineRules.decodeTrigger(triggerJson) ?: return null
        val actions = RoutineRules.decodeActions(actionsJson) ?: return null
        return Routine(id, name, enabled, trigger, actions, askFirst, createdAt, updatedAt, lastRunAt)
    }

    private fun Routine.toEntity() = RoutineEntity(
        id = id,
        name = name.trim(),
        enabled = enabled,
        triggerJson = RoutineRules.encodeTrigger(trigger),
        actionsJson = RoutineRules.encodeActions(actions),
        askFirst = askFirst,
        createdAt = createdAt,
        updatedAt = updatedAt,
        lastRunAt = lastRunAt,
    )
}
