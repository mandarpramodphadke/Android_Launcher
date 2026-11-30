package com.ailauncher.data.llm

import com.ailauncher.data.local.dao.BenchmarkDao
import com.ailauncher.data.local.entity.BenchmarkEntity
import com.ailauncher.domain.ai.BenchmarkRepository
import com.ailauncher.domain.ai.BenchmarkResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** AI_CORE: Model Lab benchmark runs in the app's database (on the phone, out of cloud backup). */
@Singleton
class BenchmarkRepositoryImpl @Inject constructor(private val dao: BenchmarkDao) : BenchmarkRepository {

    override val results: Flow<List<BenchmarkResult>> = dao.observe().map { rows -> rows.map { it.toDomain() } }

    override suspend fun save(result: BenchmarkResult): Long {
        val id = dao.insert(
            BenchmarkEntity(
                at = result.atMillis, modelId = result.modelId, modelName = result.modelName, backend = result.backend,
                contextSize = result.contextSize, threads = result.threads, loadMillis = result.loadMillis,
                promptTokens = result.promptTokens, promptMillis = result.promptMillis, firstTokenMillis = result.firstTokenMillis,
                generatedTokens = result.generatedTokens, generationMillis = result.generationMillis, peakRamBytes = result.peakRamBytes,
                thermalStart = result.thermalStart, thermalEnd = result.thermalEnd, error = result.error,
            ),
        )
        dao.trim(KEEP)
        return id
    }

    override suspend fun clear() = dao.clear()

    private fun BenchmarkEntity.toDomain() = BenchmarkResult(
        id = id, atMillis = at, modelId = modelId, modelName = modelName, backend = backend, contextSize = contextSize,
        threads = threads, loadMillis = loadMillis, promptTokens = promptTokens, promptMillis = promptMillis,
        firstTokenMillis = firstTokenMillis, generatedTokens = generatedTokens, generationMillis = generationMillis,
        peakRamBytes = peakRamBytes, thermalStart = thermalStart, thermalEnd = thermalEnd, error = error,
    )

    private companion object {
        const val KEEP = 30
    }
}
