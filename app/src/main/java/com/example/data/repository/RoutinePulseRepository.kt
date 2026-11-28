package com.example.data.repository

import android.content.Context
import com.example.data.local.DailyAppUsageEntity
import com.example.data.local.HourlyActivityBucketEntity
import com.example.data.local.OptimizationLogEntity
import com.example.data.local.OptimizationMode
import com.example.data.local.OptimizationPreferencesStore
import com.example.data.local.RoutineBlockEntity
import com.example.data.local.RoutinePulseDatabase
import com.example.data.local.UserOptimizationPreferences
import com.example.data.local.WhitelistedAppEntity
import com.example.data.system.DeviceTelemetryCollector
import com.example.domain.DeviceTelemetry
import com.example.domain.InstalledAppInfo
import com.example.domain.RoutinePatternAnalyzer
import com.example.worker.OptimizationScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class RoutinePulseRepository(
    private val context: Context,
    private val database: RoutinePulseDatabase,
    private val preferencesStore: OptimizationPreferencesStore,
    private val telemetryCollector: DeviceTelemetryCollector,
    private val routineAnalyzer: RoutinePatternAnalyzer
) {
    val todayDateKey: String
        get() = telemetryCollector.todayDateKey()

    val preferencesFlow: Flow<UserOptimizationPreferences> = preferencesStore.preferencesFlow
    val routineBlocksFlow: Flow<List<RoutineBlockEntity>> = database.routineBlockDao().observeAllBlocks()
    val whitelistedAppsFlow: Flow<List<WhitelistedAppEntity>> = database.whitelistedAppDao().observeAll()
    val recentLogsFlow: Flow<List<OptimizationLogEntity>> = database.optimizationLogDao().observeRecentLogs()
    val usageRowCountFlow: Flow<Int> = database.dailyAppUsageDao().observeRowCount()

    fun observeTodayUsage(): Flow<List<DailyAppUsageEntity>> =
        database.dailyAppUsageDao().observeUsageForDate(todayDateKey)

    fun observeTodayHourlyBuckets(): Flow<List<HourlyActivityBucketEntity>> =
        database.hourlyActivityDao().observeBucketsForDate(todayDateKey)

    suspend fun ensureStarterRoutinesSeeded() = withContext(Dispatchers.IO) {
        if (database.routineBlockDao().getAllBlocks().isEmpty()) {
            database.routineBlockDao().insertAll(routineAnalyzer.defaultStarterBlocks())
        }
    }

    suspend fun refreshDeviceTelemetryAndUsage(retentionDays: Int): DeviceTelemetry =
        withContext(Dispatchers.IO) {
            val usageBundle = telemetryCollector.collectTodayUsageBundle()
            if (usageBundle.dailyEntries.isNotEmpty()) {
                database.dailyAppUsageDao().upsertAll(usageBundle.dailyEntries)
            }
            if (usageBundle.hourlyBuckets.isNotEmpty()) {
                database.hourlyActivityDao().upsertAll(usageBundle.hourlyBuckets)
            }
            val cutoff = telemetryCollector.dateKeyDaysAgo(retentionDays)
            database.dailyAppUsageDao().pruneOlderThan(cutoff)
            database.hourlyActivityDao().pruneOlderThan(cutoff)

            telemetryCollector.collectTelemetrySnapshot(usageBundle.totalScreenTimeMs)
        }

    suspend fun loadInstalledLauncherApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        telemetryCollector.collectInstalledLauncherApps()
    }

    suspend fun toggleWhitelist(
        packageName: String,
        appLabel: String,
        category: String,
        currentlyWhitelisted: Boolean
    ) = withContext(Dispatchers.IO) {
        if (currentlyWhitelisted) {
            database.whitelistedAppDao().deleteByPackage(packageName)
        } else {
            database.whitelistedAppDao().upsert(
                WhitelistedAppEntity(
                    packageName = packageName,
                    appLabel = appLabel,
                    category = category,
                    protectNotifications = true
                )
            )
        }
    }

    suspend fun updateNotificationProtection(packageName: String, protect: Boolean) =
        withContext(Dispatchers.IO) {
            database.whitelistedAppDao().updateNotificationProtection(packageName, protect)
        }

    suspend fun saveRoutineBlock(block: RoutineBlockEntity) = withContext(Dispatchers.IO) {
        if (block.id == 0L) {
            database.routineBlockDao().insertBlock(block)
        } else {
            database.routineBlockDao().updateBlock(block)
        }
    }

    suspend fun deleteRoutineBlock(id: Long) = withContext(Dispatchers.IO) {
        database.routineBlockDao().deleteById(id)
    }

    suspend fun runAutoLearnRoutines(): Int = withContext(Dispatchers.IO) {
        val sinceKey = telemetryCollector.dateKeyDaysAgo(7)
        val recentBuckets = database.hourlyActivityDao().getBucketsSince(sinceKey)
        val learnedBlocks = routineAnalyzer.inferRoutineBlocksFromBuckets(recentBuckets)
        database.routineBlockDao().deleteAutoLearnedBlocks()
        database.routineBlockDao().insertAll(learnedBlocks)
        learnedBlocks.size
    }

    suspend fun recordOptimizationCheck(
        triggerType: String,
        scoreBefore: Int,
        scoreAfter: Int,
        actionsReviewed: Int,
        summary: String
    ) = withContext(Dispatchers.IO) {
        database.optimizationLogDao().insert(
            OptimizationLogEntity(
                timestampMs = System.currentTimeMillis(),
                triggerType = triggerType,
                healthScoreBefore = scoreBefore,
                healthScoreAfter = scoreAfter,
                actionsReviewedCount = actionsReviewed,
                summary = summary
            )
        )
    }

    suspend fun setOptimizationMode(mode: OptimizationMode, intervalHours: Int) {
        preferencesStore.setOptimizationMode(mode)
        if (mode == OptimizationMode.SCHEDULED) {
            OptimizationScheduler.schedulePeriodicCheck(context, intervalHours)
        } else {
            OptimizationScheduler.cancelScheduledCheck(context)
        }
    }

    suspend fun setScheduleIntervalHours(hours: Int, currentMode: OptimizationMode) {
        preferencesStore.setScheduleIntervalHours(hours)
        if (currentMode == OptimizationMode.SCHEDULED) {
            OptimizationScheduler.schedulePeriodicCheck(context, hours)
        }
    }

    suspend fun setNudgeNotificationsEnabled(enabled: Boolean) {
        preferencesStore.setNudgeNotificationsEnabled(enabled)
    }

    suspend fun setRetentionDays(days: Int) {
        preferencesStore.setRetentionDays(days)
        withContext(Dispatchers.IO) {
            val cutoff = telemetryCollector.dateKeyDaysAgo(days)
            database.dailyAppUsageDao().pruneOlderThan(cutoff)
            database.hourlyActivityDao().pruneOlderThan(cutoff)
        }
    }

    suspend fun clearLocalHistory() = withContext(Dispatchers.IO) {
        database.dailyAppUsageDao().clearAll()
        database.hourlyActivityDao().clearAll()
        database.optimizationLogDao().clearAll()
    }
}
