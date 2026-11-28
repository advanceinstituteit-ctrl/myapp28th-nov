package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(
    tableName = "daily_app_usage",
    primaryKeys = ["dateKey", "packageName"]
)
data class DailyAppUsageEntity(
    val dateKey: String,
    val packageName: String,
    val appLabel: String,
    val foregroundMs: Long,
    val launchCount: Int,
    val lastUsedEpochMs: Long,
    val estimatedImpactScore: Float
)

@Entity(
    tableName = "hourly_activity_bucket",
    primaryKeys = ["dateKey", "hourOfDay"]
)
data class HourlyActivityBucketEntity(
    val dateKey: String,
    val hourOfDay: Int,
    val totalForegroundMs: Long,
    val launchCount: Int,
    val dominantAppLabel: String
)

@Entity(tableName = "routine_block")
data class RoutineBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val startHour: Int,
    val endHour: Int,
    val modeType: String,
    val description: String,
    val isAutoLearned: Boolean,
    val isEnabled: Boolean,
    val nudgeEnabled: Boolean
)

@Entity(tableName = "whitelisted_app")
data class WhitelistedAppEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val category: String,
    val protectNotifications: Boolean = true,
    val addedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "optimization_log")
data class OptimizationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMs: Long,
    val triggerType: String,
    val healthScoreBefore: Int,
    val healthScoreAfter: Int,
    val actionsReviewedCount: Int,
    val summary: String
)
