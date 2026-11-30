package com.ailauncher.data.system

import com.ailauncher.data.local.dao.BatteryHistoryDao
import com.ailauncher.data.local.entity.BatterySampleEntity
import com.ailauncher.domain.repository.BatteryHistoryRepository
import com.ailauncher.domain.system.BatteryHistory
import com.ailauncher.domain.system.BatterySample
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** SYSTEM_DASHBOARD: the opt-in battery history, in the app's database only (never backed up to the cloud). */
@Singleton
class BatteryHistoryRepositoryImpl @Inject constructor(
    private val dao: BatteryHistoryDao,
) : BatteryHistoryRepository {

    override val samples: Flow<List<BatterySample>> = flow {
        emitAll(dao.observeSince(System.currentTimeMillis() - BatteryHistory.RETENTION_MILLIS))
    }.map { rows -> rows.map { it.toDomain() } }

    override suspend fun clear() = dao.clear()

    suspend fun latest(): BatterySample? = dao.latest()?.toDomain()

    suspend fun record(sample: BatterySample) {
        dao.insert(
            BatterySampleEntity(
                takenAt = sample.takenAtMillis,
                level = sample.levelPercent,
                charging = sample.charging,
                plugged = sample.plugged,
                temperatureC = sample.temperatureC,
                voltageMv = sample.voltageMv,
                currentMa = sample.currentMilliAmps,
                thermalLevel = sample.thermalLevel,
            ),
        )
        dao.purgeOlderThan(sample.takenAtMillis - BatteryHistory.RETENTION_MILLIS)
    }

    private fun BatterySampleEntity.toDomain() = BatterySample(
        takenAtMillis = takenAt,
        levelPercent = level,
        charging = charging,
        plugged = plugged,
        temperatureC = temperatureC,
        voltageMv = voltageMv,
        currentMilliAmps = currentMa,
        thermalLevel = thermalLevel,
    )
}
