package com.example.data.system

import android.Manifest
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import androidx.core.content.ContextCompat
import com.example.data.local.DailyAppUsageEntity
import com.example.data.local.HourlyActivityBucketEntity
import com.example.domain.BatteryTelemetry
import com.example.domain.DeviceTelemetry
import com.example.domain.InstalledAppInfo
import com.example.domain.MemoryTelemetry
import com.example.domain.StorageTelemetry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class CollectedUsageBundle(
    val dailyEntries: List<DailyAppUsageEntity>,
    val hourlyBuckets: List<HourlyActivityBucketEntity>,
    val totalScreenTimeMs: Long
)

class DeviceTelemetryCollector(private val context: Context) {

    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayDateKey(): String = dateFormatter.format(Date())

    fun dateKeyDaysAgo(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return dateFormatter.format(cal.time)
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun collectBatteryTelemetry(): BatteryTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 80

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val tempC = rawTemp / 10f

        val healthInt = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
            ?: BatteryManager.BATTERY_HEALTH_GOOD
        val healthLabel = when (healthInt) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over-Voltage"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
            else -> "Normal"
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = powerManager?.isPowerSaveMode ?: false

        return BatteryTelemetry(
            levelPct = pct,
            isCharging = isCharging,
            temperatureC = tempC,
            isPowerSaveMode = isPowerSave,
            healthLabel = healthLabel
        )
    }

    fun collectMemoryTelemetry(): MemoryTelemetry {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availMb = (memInfo.availMem / (1024L * 1024L)).coerceIn(0L, totalMb)
        val usedPct = (((totalMb - availMb).toDouble() / totalMb.toDouble()) * 100.0).toInt().coerceIn(0, 100)

        return MemoryTelemetry(
            totalMb = totalMb,
            availableMb = availMb,
            usedPct = usedPct,
            isLowMemory = memInfo.lowMemory
        )
    }

    fun collectStorageTelemetry(): StorageTelemetry {
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.totalBytes.coerceAtLeast(1L)
        val availBytes = stat.availableBytes.coerceIn(0L, totalBytes)
        val bytesPerGb = 1024f * 1024f * 1024f
        val totalGb = totalBytes / bytesPerGb
        val availGb = availBytes / bytesPerGb
        val usedPct = (((totalBytes - availBytes).toDouble() / totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)

        return StorageTelemetry(
            totalGb = totalGb,
            availableGb = availGb,
            usedPct = usedPct
        )
    }

    fun collectInstalledLauncherApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        return activities
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                InstalledAppInfo(
                    packageName = pkg,
                    appLabel = label,
                    category = inferCategoryFromPackage(pkg, label)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appLabel.lowercase(Locale.US) }
    }

    fun collectTodayUsageBundle(): CollectedUsageBundle {
        val dateKey = todayDateKey()
        if (!hasUsageStatsPermission()) {
            return CollectedUsageBundle(emptyList(), emptyList(), 0L)
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return CollectedUsageBundle(emptyList(), emptyList(), 0L)

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = cal.timeInMillis
        val endMs = System.currentTimeMillis()

        // 1. Query UsageEvents for accurate hourly bucketing and launch counts
        val hourlyMs = LongArray(24)
        val hourlyLaunches = IntArray(24)
        val hourlyTopPkgMs = Array(24) { mutableMapOf<String, Long>() }
        val launchCounts = mutableMapOf<String, Int>()
        val activeStartByPkg = mutableMapOf<String, Long>()
        val eventForegroundByPkg = mutableMapOf<String, Long>()
        val lastUsedByPkg = mutableMapOf<String, Long>()

        val events = usm.queryEvents(startMs, endMs)
        val event = UsageEvents.Event()
        val resumedType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }
        val pausedType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_PAUSED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_BACKGROUND
        }

        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg == context.packageName) continue

            @Suppress("DEPRECATION")
            val isResume = event.eventType == resumedType ||
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            @Suppress("DEPRECATION")
            val isPause = event.eventType == pausedType ||
                event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND

            if (isResume) {
                activeStartByPkg[pkg] = event.timeStamp
                launchCounts[pkg] = (launchCounts[pkg] ?: 0) + 1
                lastUsedByPkg[pkg] = maxOf(lastUsedByPkg[pkg] ?: 0L, event.timeStamp)

                val eventCal = Calendar.getInstance().apply { timeInMillis = event.timeStamp }
                val hour = eventCal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                hourlyLaunches[hour]++
            } else if (isPause) {
                val start = activeStartByPkg.remove(pkg) ?: continue
                val duration = (event.timeStamp - start).coerceIn(0L, 4 * 60 * 60_000L)
                if (duration > 0L) {
                    eventForegroundByPkg[pkg] = (eventForegroundByPkg[pkg] ?: 0L) + duration
                    lastUsedByPkg[pkg] = maxOf(lastUsedByPkg[pkg] ?: 0L, event.timeStamp)
                    val eventCal = Calendar.getInstance().apply { timeInMillis = start }
                    val hour = eventCal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                    hourlyMs[hour] += duration
                    hourlyTopPkgMs[hour][pkg] = (hourlyTopPkgMs[hour][pkg] ?: 0L) + duration
                }
            }
        }

        // 2. Merge with UsageStats aggregate for fallback reliability across OEMs
        val statsList = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs).orEmpty()
        val combinedPkgMs = mutableMapOf<String, Long>()
        statsList.forEach { stat ->
            val pkg = stat.packageName ?: return@forEach
            if (pkg == context.packageName || stat.totalTimeInForeground <= 0L) return@forEach
            combinedPkgMs[pkg] = (combinedPkgMs[pkg] ?: 0L) + stat.totalTimeInForeground
            lastUsedByPkg[pkg] = maxOf(lastUsedByPkg[pkg] ?: 0L, stat.lastTimeUsed)
        }
        eventForegroundByPkg.forEach { (pkg, dur) ->
            combinedPkgMs[pkg] = maxOf(combinedPkgMs[pkg] ?: 0L, dur)
        }

        val labelCache = mutableMapOf<String, String>()
        val dailyEntries = combinedPkgMs.entries
            .filter { it.value >= 10_000L } // Ignore < 10s transient system flashes
            .map { (pkg, fgMs) ->
                val label = labelCache.getOrPut(pkg) { resolveAppLabel(pkg) }
                val launches = (launchCounts[pkg] ?: 1).coerceAtLeast(1)
                val minutes = fgMs / 60_000f
                val impact = ((minutes / 90f) * 0.7f + (launches / 25f) * 0.3f).coerceIn(0.05f, 1.0f)
                DailyAppUsageEntity(
                    dateKey = dateKey,
                    packageName = pkg,
                    appLabel = label,
                    foregroundMs = fgMs,
                    launchCount = launches,
                    lastUsedEpochMs = lastUsedByPkg[pkg] ?: endMs,
                    estimatedImpactScore = impact
                )
            }
            .sortedByDescending { it.foregroundMs }

        val hourlyBuckets = (0..23).map { hour ->
            val topPkg = hourlyTopPkgMs[hour].maxByOrNull { it.value }?.key
            val dominantLabel = topPkg?.let { labelCache.getOrPut(it) { resolveAppLabel(it) } } ?: ""
            HourlyActivityBucketEntity(
                dateKey = dateKey,
                hourOfDay = hour,
                totalForegroundMs = hourlyMs[hour],
                launchCount = hourlyLaunches[hour],
                dominantAppLabel = dominantLabel
            )
        }

        val totalMs = dailyEntries.sumOf { it.foregroundMs }
        return CollectedUsageBundle(dailyEntries, hourlyBuckets, totalMs)
    }

    fun collectTelemetrySnapshot(totalScreenTimeMs: Long): DeviceTelemetry {
        return DeviceTelemetry(
            battery = collectBatteryTelemetry(),
            memory = collectMemoryTelemetry(),
            storage = collectStorageTelemetry(),
            hasUsageAccess = hasUsageStatsPermission(),
            hasNotificationPermission = hasNotificationPermission(),
            totalScreenTimeMs = totalScreenTimeMs,
            capturedAtMs = System.currentTimeMillis()
        )
    }

    private fun resolveAppLabel(packageName: String): String {
        return try {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase(Locale.US) }
        }
    }

    private fun inferCategoryFromPackage(packageName: String, label: String): String {
        val haystack = "$packageName $label".lowercase(Locale.US)
        return when {
            listOf("dialer", "phone", "call", "telecom", "contacts").any { it in haystack } -> "Calls & Emergency"
            listOf("whatsapp", "messaging", "mms", "sms", "telegram", "signal", "chat", "mail", "gmail").any { it in haystack } -> "Messaging"
            listOf("bank", "pay", "upi", "wallet", "finance").any { it in haystack } -> "Finance"
            listOf("clock", "alarm", "calendar", "deskclock", "health", "fit").any { it in haystack } -> "Essentials"
            listOf("video", "youtube", "music", "spotify", "media", "netflix").any { it in haystack } -> "Media"
            listOf("social", "instagram", "facebook", "twitter", "reddit", "snap").any { it in haystack } -> "Social"
            else -> "General"
        }
    }
}
