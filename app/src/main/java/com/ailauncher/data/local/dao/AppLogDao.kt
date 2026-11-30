package com.ailauncher.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.ailauncher.data.local.entity.AppLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppLogDao {
    @Insert
    suspend fun insertAll(entries: List<AppLogEntity>)

    @Query("SELECT * FROM app_logs ORDER BY id DESC LIMIT :limit")
    fun observeNewest(limit: Int): Flow<List<AppLogEntity>>

    /** Keeps the newest [keep] rows. */
    @Query("DELETE FROM app_logs WHERE id NOT IN (SELECT id FROM app_logs ORDER BY id DESC LIMIT :keep)")
    suspend fun keepNewest(keep: Int)

    @Query("DELETE FROM app_logs WHERE at < :cutoff")
    suspend fun purgeOlderThan(cutoff: Long)

    @Query("SELECT COUNT(*) FROM app_logs")
    suspend fun count(): Int

    @Query("DELETE FROM app_logs")
    suspend fun clear()
}
