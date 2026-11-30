package com.ailauncher.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.ailauncher.data.local.entity.BatterySampleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BatteryHistoryDao {
    @Insert
    suspend fun insert(sample: BatterySampleEntity)

    @Query("SELECT * FROM battery_samples WHERE takenAt >= :since ORDER BY takenAt")
    fun observeSince(since: Long): Flow<List<BatterySampleEntity>>

    @Query("SELECT * FROM battery_samples ORDER BY takenAt DESC LIMIT 1")
    suspend fun latest(): BatterySampleEntity?

    @Query("DELETE FROM battery_samples WHERE takenAt < :cutoff")
    suspend fun purgeOlderThan(cutoff: Long)

    @Query("DELETE FROM battery_samples")
    suspend fun clear()
}
