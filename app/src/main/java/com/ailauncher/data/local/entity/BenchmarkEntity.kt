package com.ailauncher.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** AI_CORE (database v8): Model Lab benchmark runs, kept on the phone. */
@Entity(tableName = "benchmarks")
data class BenchmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long,
    val modelId: String,
    val modelName: String,
    val backend: String,
    val contextSize: Int,
    val threads: Int,
    val loadMillis: Long,
    val promptTokens: Int,
    val promptMillis: Long,
    val firstTokenMillis: Long?,
    val generatedTokens: Int,
    val generationMillis: Long,
    val peakRamBytes: Long?,
    val thermalStart: Int?,
    val thermalEnd: Int?,
    val error: String?,
)
