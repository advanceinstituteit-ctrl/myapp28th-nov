package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyAppUsageDao {
    @Query("SELECT * FROM daily_app_usage WHERE dateKey = :dateKey ORDER BY foregroundMs DESC")
    fun observeUsageForDate(dateKey: String): Flow<List<DailyAppUsageEntity>>

    @Query("SELECT * FROM daily_app_usage WHERE dateKey = :dateKey ORDER BY foregroundMs DESC")
    suspend fun getUsageForDate(dateKey: String): List<DailyAppUsageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<DailyAppUsageEntity>)

    @Query("DELETE FROM daily_app_usage WHERE dateKey < :cutoffDateKey")
    suspend fun pruneOlderThan(cutoffDateKey: String)

    @Query("SELECT COUNT(*) FROM daily_app_usage")
    fun observeRowCount(): Flow<Int>

    @Query("DELETE FROM daily_app_usage")
    suspend fun clearAll()
}

@Dao
interface HourlyActivityDao {
    @Query("SELECT * FROM hourly_activity_bucket WHERE dateKey = :dateKey ORDER BY hourOfDay ASC")
    fun observeBucketsForDate(dateKey: String): Flow<List<HourlyActivityBucketEntity>>

    @Query("SELECT * FROM hourly_activity_bucket WHERE dateKey >= :sinceDateKey ORDER BY dateKey DESC, hourOfDay ASC")
    suspend fun getBucketsSince(sinceDateKey: String): List<HourlyActivityBucketEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<HourlyActivityBucketEntity>)

    @Query("DELETE FROM hourly_activity_bucket WHERE dateKey < :cutoffDateKey")
    suspend fun pruneOlderThan(cutoffDateKey: String)

    @Query("DELETE FROM hourly_activity_bucket")
    suspend fun clearAll()
}

@Dao
interface RoutineBlockDao {
    @Query("SELECT * FROM routine_block ORDER BY startHour ASC")
    fun observeAllBlocks(): Flow<List<RoutineBlockEntity>>

    @Query("SELECT * FROM routine_block ORDER BY startHour ASC")
    suspend fun getAllBlocks(): List<RoutineBlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlock(block: RoutineBlockEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(blocks: List<RoutineBlockEntity>)

    @Update
    suspend fun updateBlock(block: RoutineBlockEntity)

    @Query("DELETE FROM routine_block WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM routine_block WHERE isAutoLearned = 1")
    suspend fun deleteAutoLearnedBlocks()
}

@Dao
interface WhitelistedAppDao {
    @Query("SELECT * FROM whitelisted_app ORDER BY appLabel ASC")
    fun observeAll(): Flow<List<WhitelistedAppEntity>>

    @Query("SELECT * FROM whitelisted_app")
    suspend fun getAll(): List<WhitelistedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WhitelistedAppEntity)

    @Query("DELETE FROM whitelisted_app WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("UPDATE whitelisted_app SET protectNotifications = :protect WHERE packageName = :packageName")
    suspend fun updateNotificationProtection(packageName: String, protect: Boolean)
}

@Dao
interface OptimizationLogDao {
    @Query("SELECT * FROM optimization_log ORDER BY timestampMs DESC LIMIT 20")
    fun observeRecentLogs(): Flow<List<OptimizationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: OptimizationLogEntity)

    @Query("DELETE FROM optimization_log")
    suspend fun clearAll()
}
