package com.ailauncher.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** SYSTEM_DASHBOARD (database v6): the opt-in battery and temperature history, kept 7 days. */
@Entity(tableName = "battery_samples", indices = [Index("takenAt")])
data class BatterySampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val takenAt: Long,
    val level: Int?,
    val charging: Boolean,
    val plugged: String?,
    val temperatureC: Float?,
    val voltageMv: Int?,
    val currentMa: Int?,
    val thermalLevel: Int?,
)
