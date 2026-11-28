package com.example

import com.example.data.local.HourlyActivityBucketEntity
import com.example.data.local.UserOptimizationPreferences
import com.example.domain.AppUsageDisplayItem
import com.example.domain.BatteryTelemetry
import com.example.domain.DeviceTelemetry
import com.example.domain.MemoryTelemetry
import com.example.domain.OptimizationAdvisorEngine
import com.example.domain.RoutineModeType
import com.example.domain.RoutinePatternAnalyzer
import com.example.domain.StorageTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun whitelistedHeavyAppsAreExcludedFromRecommendations() {
        val advisor = OptimizationAdvisorEngine()
        val telemetry = DeviceTelemetry(
            battery = BatteryTelemetry(75, false, 31f, false, "Good"),
            memory = MemoryTelemetry(4096, 2200, 46, false),
            storage = StorageTelemetry(64f, 34f, 47),
            hasUsageAccess = true,
            hasNotificationPermission = true,
            totalScreenTimeMs = 150 * 60_000L,
            capturedAtMs = 1000L
        )
        val usage = listOf(
            AppUsageDisplayItem(
                packageName = "com.important.messenger",
                appLabel = "Messenger",
                foregroundMs = 120 * 60_000L,
                launchCount = 24,
                lastUsedEpochMs = 1000L,
                estimatedImpactScore = 0.85f,
                isWhitelisted = true,
                protectNotifications = true
            ),
            AppUsageDisplayItem(
                packageName = "com.heavy.videoapp",
                appLabel = "VideoStream",
                foregroundMs = 110 * 60_000L,
                launchCount = 15,
                lastUsedEpochMs = 1000L,
                estimatedImpactScore = 0.80f,
                isWhitelisted = false,
                protectNotifications = false
            )
        )
        val recs = advisor.generateRecommendations(
            telemetry = telemetry,
            usageItems = usage,
            activeRoutineMode = RoutineModeType.FOCUS_WORK,
            preferences = UserOptimizationPreferences()
        )
        assertTrue(recs.none { it.targetPackageName == "com.important.messenger" })
        assertTrue(recs.any { it.targetPackageName == "com.heavy.videoapp" })
    }

    @Test
    fun routineAnalyzerInfersQuietSleepAndPeakBlocks() {
        val analyzer = RoutinePatternAnalyzer()
        val buckets = (0..23).map { hour ->
            HourlyActivityBucketEntity(
                dateKey = "2026-11-28",
                hourOfDay = hour,
                totalForegroundMs = when (hour) {
                    in 0..6 -> 0L
                    in 13..16 -> 45 * 60_000L
                    else -> 12 * 60_000L
                },
                launchCount = if (hour in 0..6) 0 else 6,
                dominantAppLabel = "Browser"
            )
        }
        val learned = analyzer.inferRoutineBlocksFromBuckets(buckets)
        assertEquals(4, learned.size)
        assertTrue(learned.any { it.modeType == RoutineModeType.SLEEP_SAVER.name })
        assertTrue(learned.any { it.modeType == RoutineModeType.FOCUS_WORK.name })
    }

    @Test
    fun healthScoreDropsUnderLowBatteryAndHighStoragePressure() {
        val advisor = OptimizationAdvisorEngine()
        val healthy = DeviceTelemetry(
            battery = BatteryTelemetry(85, false, 30f, false, "Good"),
            memory = MemoryTelemetry(4096, 2400, 41, false),
            storage = StorageTelemetry(64f, 40f, 38),
            hasUsageAccess = true,
            hasNotificationPermission = true,
            totalScreenTimeMs = 30 * 60_000L,
            capturedAtMs = 1000L
        )
        val stressed = DeviceTelemetry(
            battery = BatteryTelemetry(15, false, 41f, false, "Overheat"),
            memory = MemoryTelemetry(4096, 300, 92, true),
            storage = StorageTelemetry(64f, 4f, 94),
            hasUsageAccess = true,
            hasNotificationPermission = true,
            totalScreenTimeMs = 180 * 60_000L,
            capturedAtMs = 1000L
        )
        val prefs = UserOptimizationPreferences()
        val healthyScore = advisor.calculateHealthScore(healthy, emptyList(), prefs)
        val stressedScore = advisor.calculateHealthScore(stressed, emptyList(), prefs)
        assertTrue(healthyScore >= 90)
        assertTrue(stressedScore < 50)
    }
}
