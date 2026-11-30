package com.ailauncher.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** DEVELOPER_MODE (database v7): the Log Center's technical log, capped (LogRules). */
@Entity(tableName = "app_logs", indices = [Index("at")])
data class AppLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long,
    val level: String,
    val category: String,
    val message: String,
)
