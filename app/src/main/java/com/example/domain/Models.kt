package com.example.domain

import androidx.compose.runtime.Immutable

@Immutable
data class BatteryTelemetry(
    val levelPct: Int,
    val isCharging: Boolean,
    val temperatureC: Float,
    val isPowerSaveMode: Boolean,
    val healthLabel: String
)

@Immutable
data class MemoryTelemetry(
    val totalMb: Long,
    val availableMb: Long,
    val usedPct: Int,
    val isLowMemory: Boolean
)

@Immutable
data class StorageTelemetry(
    val totalGb: Float,
    val availableGb: Float,
    val usedPct: Int
)

@Immutable
data class DeviceTelemetry(
    val battery: BatteryTelemetry,
    val memory: MemoryTelemetry,
    val storage: StorageTelemetry,
    val hasUsageAccess: Boolean,
    val hasNotificationPermission: Boolean,
    val totalScreenTimeMs: Long,
    val capturedAtMs: Long
)

@Immutable
data class InstalledAppInfo(
    val packageName: String,
    val appLabel: String,
    val category: String
)

@Immutable
data class AppUsageDisplayItem(
    val packageName: String,
    val appLabel: String,
    val foregroundMs: Long,
    val launchCount: Int,
    val lastUsedEpochMs: Long,
    val estimatedImpactScore: Float,
    val isWhitelisted: Boolean,
    val protectNotifications: Boolean
)

enum class SeverityLevel {
    OPTIMAL,
    ADVISORY,
    HIGH
}

enum class RecommendationActionType {
    OPEN_USAGE_ACCESS,
    OPEN_APP_INFO,
    OPEN_BATTERY_OPTIMIZATION,
    OPEN_BATTERY_SAVER,
    OPEN_STORAGE_SETTINGS,
    OPEN_APP_NOTIFICATIONS,
    WHITELIST_APP,
    ENABLE_SCHEDULED_MODE
}

@Immutable
data class OptimizationRecommendation(
    val id: String,
    val title: String,
    val subtitle: String,
    val categoryTag: String,
    val severity: SeverityLevel,
    val actionLabel: String,
    val actionType: RecommendationActionType,
    val targetPackageName: String? = null,
    val targetAppLabel: String? = null,
    val estimatedBenefit: String
)

enum class RoutineModeType(
    val displayName: String,
    val guidanceSummary: String
) {
    MORNING_RAMP("Morning Ramp", "Keep essentials responsive while limiting idle background sync."),
    FOCUS_WORK("Focus & Work", "Prioritize productivity apps and reduce non-whitelisted app distractions."),
    EVENING_UNWIND("Evening Unwind", "Trim high-drain media/social background activity before night."),
    SLEEP_SAVER("Sleep Guard", "Ideal window for Battery Saver and zero non-critical wakeups."),
    CUSTOM("Custom Window", "User-configured schedule with personalized optimization alerts.")
}

@Immutable
data class RoutineInsightSummary(
    val peakHourLabel: String,
    val quietWindowLabel: String,
    val activeBlockTitle: String,
    val activeBlockMode: RoutineModeType,
    val learnedDaysCount: Int
)

@Immutable
data class SmartCheckSession(
    val initialScore: Int,
    val projectedScore: Int,
    val recommendations: List<OptimizationRecommendation>,
    val reviewedIds: Set<String> = emptySet()
)
