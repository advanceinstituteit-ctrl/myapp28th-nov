package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.OptimizationLogEntity
import com.example.data.local.OptimizationPreferencesStore
import com.example.data.local.RoutinePulseDatabase
import com.example.data.system.DeviceTelemetryCollector
import com.example.domain.AppUsageDisplayItem
import com.example.domain.OptimizationAdvisorEngine
import com.example.domain.RoutineModeType
import com.example.domain.RoutinePatternAnalyzer
import kotlinx.coroutines.flow.first

class ScheduledOptimizationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = RoutinePulseDatabase.getInstance(applicationContext)
        val collector = DeviceTelemetryCollector(applicationContext)
        val prefs = OptimizationPreferencesStore(applicationContext).preferencesFlow.first()
        val analyzer = RoutinePatternAnalyzer()
        val advisor = OptimizationAdvisorEngine()

        // 1. Collect fresh on-device usage if user granted Usage Access
        val usageBundle = collector.collectTodayUsageBundle()
        if (usageBundle.dailyEntries.isNotEmpty()) {
            db.dailyAppUsageDao().upsertAll(usageBundle.dailyEntries)
        }
        if (usageBundle.hourlyBuckets.isNotEmpty()) {
            db.hourlyActivityDao().upsertAll(usageBundle.hourlyBuckets)
        }

        // Prune local records older than user retention window
        val cutoffKey = collector.dateKeyDaysAgo(prefs.retentionDays)
        db.dailyAppUsageDao().pruneOlderThan(cutoffKey)
        db.hourlyActivityDao().pruneOlderThan(cutoffKey)

        // 2. Evaluate health score while honoring whitelisted apps
        val whitelisted = db.whitelistedAppDao().getAll().associateBy { it.packageName }
        val usageItems = usageBundle.dailyEntries.map { entity ->
            val wl = whitelisted[entity.packageName]
            AppUsageDisplayItem(
                packageName = entity.packageName,
                appLabel = entity.appLabel,
                foregroundMs = entity.foregroundMs,
                launchCount = entity.launchCount,
                lastUsedEpochMs = entity.lastUsedEpochMs,
                estimatedImpactScore = entity.estimatedImpactScore,
                isWhitelisted = wl != null,
                protectNotifications = wl?.protectNotifications ?: false
            )
        }

        val telemetry = collector.collectTelemetrySnapshot(usageBundle.totalScreenTimeMs)
        val blocks = db.routineBlockDao().getAllBlocks()
        val activeBlock = analyzer.resolveActiveBlock(blocks)
        val activeMode = activeBlock?.let {
            runCatching { RoutineModeType.valueOf(it.modeType) }.getOrDefault(RoutineModeType.FOCUS_WORK)
        } ?: RoutineModeType.FOCUS_WORK

        val score = advisor.calculateHealthScore(telemetry, usageItems, prefs)
        val recs = advisor.generateRecommendations(telemetry, usageItems, activeMode, prefs)

        db.optimizationLogDao().insert(
            OptimizationLogEntity(
                timestampMs = System.currentTimeMillis(),
                triggerType = "Scheduled Check",
                healthScoreBefore = score,
                healthScoreAfter = score,
                actionsReviewedCount = recs.size,
                summary = "Score $score/100 • ${recs.firstOrNull()?.title ?: "Healthy"}"
            )
        )

        // 3. Post a single calm notification nudge if enabled & attention needed
        val shouldNotify = prefs.nudgeNotificationsEnabled &&
            (activeBlock?.nudgeEnabled != false) &&
            score < 82
        if (shouldNotify) {
            postOptimizationNudge(score, recs.firstOrNull()?.title ?: "Review battery & app balance")
        }

        return Result.success()
    }

    private fun postOptimizationNudge(healthScore: Int, topSuggestion: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Routine Optimization Nudges",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Battery-friendly local reminders when optimization suggestions are ready."
            }
            manager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            1001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("RoutinePulse Check • Health $healthScore/100")
            .setContentText(topSuggestion)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val CHANNEL_ID = "routine_pulse_nudges"
        const val NOTIFICATION_ID = 2042
    }
}
