package com.ailauncher.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * SMART_ROUTINES (database v9): the user's routines. Trigger and actions are kept as the
 * versioned JSON of domain/automation (RoutineRules.encode…), so new trigger kinds need no migration.
 */
@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val enabled: Boolean,
    val triggerJson: String,
    val actionsJson: String,
    val askFirst: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val lastRunAt: Long?,
)

/** SMART_ROUTINES (v9): what each routine did, newest kept (bounded). */
@Entity(tableName = "routine_runs", indices = [Index("routineId"), Index("at")])
data class RoutineRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val routineName: String,
    val at: Long,
    val trigger: String,
    val outcome: String,
    val detail: String?,
)

/** UNIVERSAL_SEARCH (v9): what the user searched for, only while search history is on. */
@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val at: Long,
    val uses: Int,
)
