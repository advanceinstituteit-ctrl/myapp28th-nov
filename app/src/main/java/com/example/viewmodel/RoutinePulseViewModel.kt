package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.HourlyActivityBucketEntity
import com.example.data.local.OptimizationLogEntity
import com.example.data.local.OptimizationMode
import com.example.data.local.OptimizationPreferencesStore
import com.example.data.local.RoutineBlockEntity
import com.example.data.local.RoutinePulseDatabase
import com.example.data.local.UserOptimizationPreferences
import com.example.data.local.WhitelistedAppEntity
import com.example.data.repository.RoutinePulseRepository
import com.example.data.system.DeviceTelemetryCollector
import com.example.domain.AppUsageDisplayItem
import com.example.domain.BatteryTelemetry
import com.example.domain.DeviceTelemetry
import com.example.domain.InstalledAppInfo
import com.example.domain.MemoryTelemetry
import com.example.domain.OptimizationAdvisorEngine
import com.example.domain.OptimizationRecommendation
import com.example.domain.RoutineInsightSummary
import com.example.domain.RoutineModeType
import com.example.domain.RoutinePatternAnalyzer
import com.example.domain.SmartCheckSession
import com.example.domain.StorageTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RoutinePulseUiState(
    val telemetry: DeviceTelemetry = DeviceTelemetry(
        battery = BatteryTelemetry(85, false, 30f, false, "Good"),
        memory = MemoryTelemetry(4096, 1800, 56, false),
        storage = StorageTelemetry(64f, 28f, 56),
        hasUsageAccess = false,
        hasNotificationPermission = false,
        totalScreenTimeMs = 0L,
        capturedAtMs = 0L
    ),
    val healthScore: Int = 86,
    val appUsageItems: List<AppUsageDisplayItem> = emptyList(),
    val hourlyBuckets: List<HourlyActivityBucketEntity> = emptyList(),
    val routineBlocks: List<RoutineBlockEntity> = emptyList(),
    val routineInsight: RoutineInsightSummary = RoutineInsightSummary(
        peakHourLabel = "Learning from activity",
        quietWindowLabel = "23:00 – 06:00",
        activeBlockTitle = "Focus & Work",
        activeBlockMode = RoutineModeType.FOCUS_WORK,
        learnedDaysCount = 0
    ),
    val recommendations: List<OptimizationRecommendation> = emptyList(),
    val whitelistedApps: List<WhitelistedAppEntity> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val preferences: UserOptimizationPreferences = UserOptimizationPreferences(),
    val recentLogs: List<OptimizationLogEntity> = emptyList(),
    val localRecordCount: Int = 0,
    val smartCheckSession: SmartCheckSession? = null,
    val isRefreshing: Boolean = false,
    val snackbarMessage: String? = null
)

private data class LocalDbSnapshot(
    val usage: List<com.example.data.local.DailyAppUsageEntity>,
    val hourly: List<HourlyActivityBucketEntity>,
    val routines: List<RoutineBlockEntity>,
    val whitelist: List<WhitelistedAppEntity>,
    val logs: List<OptimizationLogEntity>
)

private data class DynamicUiOverlay(
    val telemetry: DeviceTelemetry,
    val installedApps: List<InstalledAppInfo>,
    val smartCheck: SmartCheckSession?,
    val isRefreshing: Boolean,
    val snackbar: String?
)

class RoutinePulseViewModel(application: Application) : AndroidViewModel(application) {

    private val analyzer = RoutinePatternAnalyzer()
    private val advisor = OptimizationAdvisorEngine()
    private val collector = DeviceTelemetryCollector(application)
    private val repository = RoutinePulseRepository(
        context = application,
        database = RoutinePulseDatabase.getInstance(application),
        preferencesStore = OptimizationPreferencesStore(application),
        telemetryCollector = collector,
        routineAnalyzer = analyzer
    )

    private val telemetryState = MutableStateFlow(collector.collectTelemetrySnapshot(0L))
    private val installedAppsState = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val smartCheckState = MutableStateFlow<SmartCheckSession?>(null)
    private val isRefreshingState = MutableStateFlow(false)
    private val snackbarState = MutableStateFlow<String?>(null)

    private val localDbFlow = combine(
        repository.observeTodayUsage(),
        repository.observeTodayHourlyBuckets(),
        repository.routineBlocksFlow,
        repository.whitelistedAppsFlow,
        repository.recentLogsFlow
    ) { usage, hourly, routines, whitelist, logs ->
        LocalDbSnapshot(usage, hourly, routines, whitelist, logs)
    }

    private val overlayFlow = combine(
        telemetryState,
        installedAppsState,
        smartCheckState,
        isRefreshingState,
        snackbarState
    ) { telemetry, apps, smartCheck, refreshing, snackbar ->
        DynamicUiOverlay(telemetry, apps, smartCheck, refreshing, snackbar)
    }

    val uiState: StateFlow<RoutinePulseUiState> = combine(
        localDbFlow,
        repository.preferencesFlow,
        repository.usageRowCountFlow,
        overlayFlow
    ) { db, prefs, rowCount, overlay ->
        val whitelistMap = db.whitelist.associateBy { it.packageName }
        val displayUsage = db.usage.map { item ->
            val wl = whitelistMap[item.packageName]
            AppUsageDisplayItem(
                packageName = item.packageName,
                appLabel = item.appLabel,
                foregroundMs = item.foregroundMs,
                launchCount = item.launchCount,
                lastUsedEpochMs = item.lastUsedEpochMs,
                estimatedImpactScore = item.estimatedImpactScore,
                isWhitelisted = wl != null,
                protectNotifications = wl?.protectNotifications ?: false
            )
        }

        val totalMs = displayUsage.sumOf { it.foregroundMs }
        val syncedTelemetry = overlay.telemetry.copy(totalScreenTimeMs = totalMs)
        val insight = analyzer.buildInsightSummary(db.routines, db.hourly)
        val healthScore = advisor.calculateHealthScore(syncedTelemetry, displayUsage, prefs)
        val recommendations = advisor.generateRecommendations(
            telemetry = syncedTelemetry,
            usageItems = displayUsage,
            activeRoutineMode = insight.activeBlockMode,
            preferences = prefs
        )

        RoutinePulseUiState(
            telemetry = syncedTelemetry,
            healthScore = healthScore,
            appUsageItems = displayUsage,
            hourlyBuckets = db.hourly,
            routineBlocks = db.routines,
            routineInsight = insight,
            recommendations = recommendations,
            whitelistedApps = db.whitelist,
            installedApps = overlay.installedApps,
            preferences = prefs,
            recentLogs = db.logs,
            localRecordCount = rowCount,
            smartCheckSession = overlay.smartCheck,
            isRefreshing = overlay.isRefreshing,
            snackbarMessage = overlay.snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RoutinePulseUiState(telemetry = telemetryState.value)
    )

    init {
        viewModelScope.launch {
            repository.ensureStarterRoutinesSeeded()
            installedAppsState.value = repository.loadInstalledLauncherApps()
            refreshTelemetry(showFeedback = false)
        }
    }

    fun refreshTelemetry(showFeedback: Boolean = false) {
        viewModelScope.launch {
            isRefreshingState.value = true
            try {
                val prefs = repository.preferencesFlow.first()
                telemetryState.value = repository.refreshDeviceTelemetryAndUsage(prefs.retentionDays)
                if (installedAppsState.value.isEmpty()) {
                    installedAppsState.value = repository.loadInstalledLauncherApps()
                }
                if (showFeedback) {
                    snackbarState.value = "Live telemetry & usage refreshed locally"
                }
            } finally {
                isRefreshingState.value = false
            }
        }
    }

    fun startSmartCheck() {
        viewModelScope.launch {
            isRefreshingState.value = true
            try {
                val prefs = repository.preferencesFlow.first()
                telemetryState.value = repository.refreshDeviceTelemetryAndUsage(prefs.retentionDays)
            } finally {
                isRefreshingState.value = false
            }
            val current = uiState.value
            val actionable = current.recommendations
            val projected = (current.healthScore + (actionable.size * 4).coerceAtMost(14)).coerceAtMost(100)
            smartCheckState.value = SmartCheckSession(
                initialScore = current.healthScore,
                projectedScore = projected,
                recommendations = actionable,
                reviewedIds = emptySet()
            )
        }
    }

    fun markRecommendationReviewed(recommendationId: String) {
        val session = smartCheckState.value ?: return
        val updated = if (recommendationId in session.reviewedIds) {
            session.reviewedIds - recommendationId
        } else {
            session.reviewedIds + recommendationId
        }
        smartCheckState.value = session.copy(reviewedIds = updated)
    }

    fun completeSmartCheck() {
        val session = smartCheckState.value ?: return
        viewModelScope.launch {
            val reviewedCount = session.reviewedIds.size
            val boost = (reviewedCount * 3).coerceAtMost(12)
            val afterScore = (session.initialScore + boost).coerceAtMost(100)
            val summary = if (reviewedCount > 0) {
                "Reviewed $reviewedCount guided action${if (reviewedCount == 1) "" else "s"} safely"
            } else {
                "Completed live health audit (${session.initialScore}/100)"
            }
            repository.recordOptimizationCheck(
                triggerType = "Manual Smart Check",
                scoreBefore = session.initialScore,
                scoreAfter = afterScore,
                actionsReviewed = reviewedCount,
                summary = summary
            )
            smartCheckState.value = null
            snackbarState.value = summary
        }
    }

    fun dismissSmartCheck() {
        smartCheckState.value = null
    }

    fun toggleWhitelist(
        packageName: String,
        appLabel: String,
        category: String = "General",
        currentlyWhitelisted: Boolean
    ) {
        viewModelScope.launch {
            repository.toggleWhitelist(packageName, appLabel, category, currentlyWhitelisted)
            snackbarState.value = if (currentlyWhitelisted) {
                "Removed $appLabel from whitelist"
            } else {
                "$appLabel added to protected whitelist"
            }
        }
    }

    fun toggleNotificationProtection(packageName: String, protect: Boolean) {
        viewModelScope.launch {
            repository.updateNotificationProtection(packageName, protect)
        }
    }

    fun saveRoutineBlock(block: RoutineBlockEntity) {
        viewModelScope.launch {
            repository.saveRoutineBlock(block)
            snackbarState.value = "Saved routine: ${block.title}"
        }
    }

    fun deleteRoutineBlock(id: Long) {
        viewModelScope.launch {
            repository.deleteRoutineBlock(id)
            snackbarState.value = "Routine window removed"
        }
    }

    fun toggleRoutineEnabled(block: RoutineBlockEntity) {
        viewModelScope.launch {
            repository.saveRoutineBlock(block.copy(isEnabled = !block.isEnabled))
        }
    }

    fun toggleRoutineNudge(block: RoutineBlockEntity) {
        viewModelScope.launch {
            repository.saveRoutineBlock(block.copy(nudgeEnabled = !block.nudgeEnabled))
        }
    }

    fun runAutoLearnRoutines() {
        viewModelScope.launch {
            val count = repository.runAutoLearnRoutines()
            snackbarState.value = "Updated $count routine windows from local activity"
        }
    }

    fun setOptimizationMode(mode: OptimizationMode) {
        viewModelScope.launch {
            val currentInterval = uiState.value.preferences.scheduleIntervalHours
            repository.setOptimizationMode(mode, currentInterval)
            snackbarState.value = if (mode == OptimizationMode.SCHEDULED) {
                "Scheduled Mode active (every ${currentInterval}h when battery is healthy)"
            } else {
                "Switched to Manual Optimization Mode"
            }
        }
    }

    fun setScheduleIntervalHours(hours: Int) {
        viewModelScope.launch {
            val currentMode = uiState.value.preferences.mode
            repository.setScheduleIntervalHours(hours, currentMode)
            snackbarState.value = "Check interval updated to every ${hours}h"
        }
    }

    fun setNudgeNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNudgeNotificationsEnabled(enabled)
            snackbarState.value = if (enabled) {
                "Calm optimization nudges enabled"
            } else {
                "Optimization nudges paused"
            }
        }
    }

    fun setRetentionDays(days: Int) {
        viewModelScope.launch {
            repository.setRetentionDays(days)
            snackbarState.value = "Local data retention set to $days days"
        }
    }

    fun clearAllLocalHistory() {
        viewModelScope.launch {
            repository.clearLocalHistory()
            refreshTelemetry(showFeedback = false)
            snackbarState.value = "All local usage & check history permanently erased"
        }
    }

    fun showMessage(message: String) {
        snackbarState.value = message
    }

    fun consumeSnackbar() {
        snackbarState.value = null
    }
}
