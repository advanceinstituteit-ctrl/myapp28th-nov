package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches RoutinePulse`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("RoutinePulse", context.getString(R.string.app_name))
    }

    @Test
    fun `whitelisted heavy apps are excluded from optimization recommendations`() {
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
            )
        )
        val recs = advisor.generateRecommendations(
            telemetry = telemetry,
            usageItems = usage,
            activeRoutineMode = RoutineModeType.FOCUS_WORK,
            preferences = UserOptimizationPreferences()
        )
        assertTrue(recs.none { it.targetPackageName == "com.important.messenger" })
    }

    @Test
    fun `routine analyzer infers quiet sleep window from hourly buckets`() {
        val analyzer = RoutinePatternAnalyzer()
        val buckets = (0..23).map { hour ->
            HourlyActivityBucketEntity(
                dateKey = "2026-11-28",
                hourOfDay = hour,
                totalForegroundMs = if (hour in 0..6) 0L else 25 * 60_000L,
                launchCount = if (hour in 0..6) 0 else 8,
                dominantAppLabel = "Browser"
            )
        }
        val learned = analyzer.inferRoutineBlocksFromBuckets(buckets)
        assertEquals(4, learned.size)
        assertTrue(learned.any { it.modeType == RoutineModeType.SLEEP_SAVER.name })
    }
}
