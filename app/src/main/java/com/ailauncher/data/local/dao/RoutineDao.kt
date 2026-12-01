package com.ailauncher.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.ailauncher.data.local.entity.RoutineEntity
import com.ailauncher.data.local.entity.RoutineRunEntity
import com.ailauncher.data.local.entity.SearchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY createdAt DESC, id DESC")
    fun observe(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines ORDER BY createdAt DESC, id DESC")
    suspend fun all(): List<RoutineEntity>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun get(id: Long): RoutineEntity?

    @Insert
    suspend fun insert(routine: RoutineEntity): Long

    @Update
    suspend fun update(routine: RoutineEntity)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE routines SET enabled = :enabled, updatedAt = :at WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean, at: Long)

    @Query("UPDATE routines SET lastRunAt = :at WHERE id = :id")
    suspend fun markRun(id: Long, at: Long)

    @Query("SELECT COUNT(*) FROM routines")
    suspend fun count(): Int

    @Query("SELECT * FROM routine_runs ORDER BY at DESC, id DESC LIMIT :limit")
    fun observeRuns(limit: Int): Flow<List<RoutineRunEntity>>

    @Insert
    suspend fun insertRun(run: RoutineRunEntity): Long

    @Query("DELETE FROM routine_runs WHERE id NOT IN (SELECT id FROM routine_runs ORDER BY at DESC, id DESC LIMIT :keep)")
    suspend fun trimRuns(keep: Int)

    @Query("DELETE FROM routine_runs")
    suspend fun clearRuns()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY at DESC LIMIT :limit")
    fun observe(limit: Int): Flow<List<SearchHistoryEntity>>

    @Query("SELECT * FROM search_history WHERE `query` = :query")
    suspend fun get(query: String): SearchHistoryEntity?

    /** Newest first (profile export). */
    @Query("SELECT * FROM search_history ORDER BY at DESC")
    suspend fun all(): List<SearchHistoryEntity>

    @androidx.room.Upsert
    suspend fun upsert(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE `query` = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM search_history WHERE `query` NOT IN (SELECT `query` FROM search_history ORDER BY at DESC LIMIT :keep)")
    suspend fun trim(keep: Int)

    @Query("DELETE FROM search_history")
    suspend fun clear()
}
