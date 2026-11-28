package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.routinePulseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "routine_pulse_prefs"
)

enum class OptimizationMode(val label: String) {
    MANUAL("Manual"),
    SCHEDULED("Scheduled")
}

data class UserOptimizationPreferences(
    val mode: OptimizationMode = OptimizationMode.MANUAL,
    val scheduleIntervalHours: Int = 12,
    val lowBatteryThresholdPct: Int = 25,
    val highUsageAlertMinutes: Int = 60,
    val retentionDays: Int = 14,
    val nudgeNotificationsEnabled: Boolean = false
)

class OptimizationPreferencesStore(private val context: Context) {

    private object Keys {
        val OPTIMIZATION_MODE = stringPreferencesKey("optimization_mode")
        val SCHEDULE_INTERVAL_HOURS = intPreferencesKey("schedule_interval_hours")
        val LOW_BATTERY_THRESHOLD = intPreferencesKey("low_battery_threshold")
        val HIGH_USAGE_ALERT_MINUTES = intPreferencesKey("high_usage_alert_minutes")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val NUDGE_NOTIFICATIONS_ENABLED = booleanPreferencesKey("nudge_notifications_enabled")
    }

    val preferencesFlow: Flow<UserOptimizationPreferences> =
        context.routinePulseDataStore.data.map { prefs ->
            val modeName = prefs[Keys.OPTIMIZATION_MODE] ?: OptimizationMode.MANUAL.name
            val mode = runCatching { OptimizationMode.valueOf(modeName) }
                .getOrDefault(OptimizationMode.MANUAL)
            UserOptimizationPreferences(
                mode = mode,
                scheduleIntervalHours = prefs[Keys.SCHEDULE_INTERVAL_HOURS] ?: 12,
                lowBatteryThresholdPct = prefs[Keys.LOW_BATTERY_THRESHOLD] ?: 25,
                highUsageAlertMinutes = prefs[Keys.HIGH_USAGE_ALERT_MINUTES] ?: 60,
                retentionDays = prefs[Keys.RETENTION_DAYS] ?: 14,
                nudgeNotificationsEnabled = prefs[Keys.NUDGE_NOTIFICATIONS_ENABLED] ?: false
            )
        }

    suspend fun setOptimizationMode(mode: OptimizationMode) {
        context.routinePulseDataStore.edit { it[Keys.OPTIMIZATION_MODE] = mode.name }
    }

    suspend fun setScheduleIntervalHours(hours: Int) {
        context.routinePulseDataStore.edit { it[Keys.SCHEDULE_INTERVAL_HOURS] = hours }
    }

    suspend fun setRetentionDays(days: Int) {
        context.routinePulseDataStore.edit { it[Keys.RETENTION_DAYS] = days }
    }

    suspend fun setNudgeNotificationsEnabled(enabled: Boolean) {
        context.routinePulseDataStore.edit { it[Keys.NUDGE_NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setHighUsageAlertMinutes(minutes: Int) {
        context.routinePulseDataStore.edit { it[Keys.HIGH_USAGE_ALERT_MINUTES] = minutes }
    }
}
