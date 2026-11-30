package com.ailauncher.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.ailauncher.data.local.entity.BenchmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BenchmarkDao {
    @Insert
    suspend fun insert(result: BenchmarkEntity): Long

    @Query("SELECT * FROM benchmarks ORDER BY at DESC LIMIT 50")
    fun observe(): Flow<List<BenchmarkEntity>>

    @Query("DELETE FROM benchmarks WHERE id NOT IN (SELECT id FROM benchmarks ORDER BY at DESC LIMIT :keep)")
    suspend fun trim(keep: Int)

    @Query("DELETE FROM benchmarks")
    suspend fun clear()
}
