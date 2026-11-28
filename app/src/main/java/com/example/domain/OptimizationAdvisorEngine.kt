package com.example.domain

import com.example.data.local.OptimizationMode
import com.example.data.local.UserOptimizationPreferences
import kotlin.math.roundToInt

class OptimizationAdvisorEngine {

    fun calculateHealthScore(
        telemetry: DeviceTelemetry,
        usageItems: List<AppUsageDisplayItem>,
        preferences: UserOptimizationPreferences
    ): Int {
        var score = 100

        // Battery level & thermal penalties
        if (!telemetry.battery.isCharging && telemetry.battery.levelPct <= preferences.lowBatteryThresholdPct) {
            score -= if (telemetry.battery.isPowerSaveMode) 8 else 18
        }
        if (telemetry.battery.temperatureC >= 40f) {
            score -= 14
        } else if (telemetry.battery.temperatureC >= 37f) {
            score -= 6
        }

        // Memory pressure penalties
        when {
            telemetry.memory.isLowMemory || telemetry.memory.usedPct >= 88 -> score -= 18
            telemetry.memory.usedPct >= 76 -> score -= 9
        }

        // Storage pressure penalties
        when {
            telemetry.storage.usedPct >= 90 -> score -= 18
            telemetry.storage.usedPct >= 80 -> score -= 10
        }

        // Heavy non-whitelisted app activity penalty
        val alertThresholdMs = preferences.highUsageAlertMinutes * 60_000L
        val heavyUnprotectedApps = usageItems.filter {
            !it.isWhitelisted && it.foregroundMs >= alertThresholdMs
        }
        score -= (heavyUnprotectedApps.size * 6).coerceAtMost(18)

        // Slight penalty if usage access is not yet granted (limits routine diagnostics)
        if (!telemetry.hasUsageAccess) {
            score -= 5
        }

        return score.coerceIn(20, 100)
    }

    fun generateRecommendations(
        telemetry: DeviceTelemetry,
        usageItems: List<AppUsageDisplayItem>,
        activeRoutineMode: RoutineModeType,
        preferences: UserOptimizationPreferences
    ): List<OptimizationRecommendation> {
        val list = mutableListOf<OptimizationRecommendation>()

        if (!telemetry.hasUsageAccess) {
            list += OptimizationRecommendation(
                id = "enable_usage_access",
                title = "Unlock Per-App Routine Analysis",
                subtitle = "Grant local Usage Access so RoutinePulse can identify heavy foreground apps and learn your daily schedule.",
                categoryTag = "Permission",
                severity = SeverityLevel.ADVISORY,
                actionLabel = "Grant Access",
                actionType = RecommendationActionType.OPEN_USAGE_ACCESS,
                estimatedBenefit = "Enables hourly rhythm & smart app insights"
            )
        }

        if (!telemetry.battery.isCharging &&
            telemetry.battery.levelPct <= preferences.lowBatteryThresholdPct &&
            !telemetry.battery.isPowerSaveMode
        ) {
            list += OptimizationRecommendation(
                id = "enable_battery_saver",
                title = "Low Battery (${telemetry.battery.levelPct}%) — Enable Battery Saver",
                subtitle = "Android's native Battery Saver safely defers background sync and reduces display power draw.",
                categoryTag = "Battery",
                severity = SeverityLevel.HIGH,
                actionLabel = "Battery Saver",
                actionType = RecommendationActionType.OPEN_BATTERY_SAVER,
                estimatedBenefit = "+20–35% standby life"
            )
        }

        if (telemetry.battery.temperatureC >= 38f) {
            list += OptimizationRecommendation(
                id = "thermal_cooldown",
                title = "Elevated Device Temperature (${telemetry.battery.temperatureC.roundToInt()}°C)",
                subtitle = "Review background battery restrictions for active non-essential apps to lower thermal load.",
                categoryTag = "Thermal",
                severity = SeverityLevel.HIGH,
                actionLabel = "Battery Settings",
                actionType = RecommendationActionType.OPEN_BATTERY_OPTIMIZATION,
                estimatedBenefit = "Protects battery longevity"
            )
        }

        if (telemetry.storage.usedPct >= 80) {
            list += OptimizationRecommendation(
                id = "storage_cleanup",
                title = "Storage at ${telemetry.storage.usedPct}% Capacity",
                subtitle = "Only ${"%.1f".format(telemetry.storage.availableGb)} GB free. Open Android Storage Manager to review large files and cached data safely.",
                categoryTag = "Storage",
                severity = if (telemetry.storage.usedPct >= 90) SeverityLevel.HIGH else SeverityLevel.ADVISORY,
                actionLabel = "Open Storage",
                actionType = RecommendationActionType.OPEN_STORAGE_SETTINGS,
                estimatedBenefit = "Improves app launch & I/O speed"
            )
        }

        val thresholdMs = preferences.highUsageAlertMinutes * 60_000L
        val topHeavyApps = usageItems
            .filter { !it.isWhitelisted && it.foregroundMs >= thresholdMs }
            .take(3)

        topHeavyApps.forEach { app ->
            val minutes = (app.foregroundMs / 60_000L).coerceAtLeast(1)
            list += OptimizationRecommendation(
                id = "app_battery_${app.packageName}",
                title = "Review ${app.appLabel} (${minutes}m today)",
                subtitle = "High activity during ${activeRoutineMode.displayName}. Open App Info to set Battery to 'Restricted' or whitelist it if essential.",
                categoryTag = "App Activity",
                severity = if (minutes >= preferences.highUsageAlertMinutes * 2) SeverityLevel.HIGH else SeverityLevel.ADVISORY,
                actionLabel = "App Info",
                actionType = RecommendationActionType.OPEN_APP_INFO,
                targetPackageName = app.packageName,
                targetAppLabel = app.appLabel,
                estimatedBenefit = "Reduces background wakeups safely"
            )
        }

        if (telemetry.memory.usedPct >= 78 || telemetry.memory.isLowMemory) {
            list += OptimizationRecommendation(
                id = "memory_pressure",
                title = "High RAM Pressure (${telemetry.memory.usedPct}% used)",
                subtitle = "Android manages RAM automatically, but restricting rarely used background apps helps prevent launcher reloads.",
                categoryTag = "Memory",
                severity = if (telemetry.memory.isLowMemory) SeverityLevel.HIGH else SeverityLevel.ADVISORY,
                actionLabel = "Battery Limits",
                actionType = RecommendationActionType.OPEN_BATTERY_OPTIMIZATION,
                estimatedBenefit = "Smoother multitasking"
            )
        }

        if (activeRoutineMode == RoutineModeType.SLEEP_SAVER && !telemetry.battery.isPowerSaveMode) {
            list += OptimizationRecommendation(
                id = "sleep_routine_guard",
                title = "Sleep Guard Window Active",
                subtitle = "Turn on Battery Saver before sleep to curb overnight standby drain while keeping whitelisted alerts intact.",
                categoryTag = "Routine",
                severity = SeverityLevel.ADVISORY,
                actionLabel = "Battery Saver",
                actionType = RecommendationActionType.OPEN_BATTERY_SAVER,
                estimatedBenefit = "Lower overnight standby drop"
            )
        }

        if (preferences.mode == OptimizationMode.MANUAL && list.size < 4) {
            list += OptimizationRecommendation(
                id = "enable_scheduled_checks",
                title = "Automate Periodic Routine Checks",
                subtitle = "Switch to Scheduled Mode (WorkManager) for battery-aware background checks with zero wake locks.",
                categoryTag = "Automation",
                severity = SeverityLevel.OPTIMAL,
                actionLabel = "Enable Schedule",
                actionType = RecommendationActionType.ENABLE_SCHEDULED_MODE,
                estimatedBenefit = "Hands-free daily health nudges"
            )
        }

        if (list.isEmpty()) {
            list += OptimizationRecommendation(
                id = "all_optimal",
                title = "Device Running Cleanly",
                subtitle = "Battery, memory, storage, and ${activeRoutineMode.displayName} activity are all within healthy thresholds.",
                categoryTag = "Healthy",
                severity = SeverityLevel.OPTIMAL,
                actionLabel = "Battery Settings",
                actionType = RecommendationActionType.OPEN_BATTERY_OPTIMIZATION,
                estimatedBenefit = "Maintain optimal standby"
            )
        }

        return list.sortedByDescending { it.severity.ordinal }
    }
}
