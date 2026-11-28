package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.OptimizationMode
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.TelemetryMonoMedium
import com.example.ui.theme.TelemetryMonoSmall
import com.example.viewmodel.RoutinePulseUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WhitelistPrivacyScreen(
    state: RoutinePulseUiState,
    onSetMode: (OptimizationMode) -> Unit,
    onSetIntervalHours: (Int) -> Unit,
    onSetNudgeNotifications: (Boolean) -> Unit,
    onSetRetentionDays: (Int) -> Unit,
    onToggleWhitelist: (String, String, String, Boolean) -> Unit,
    onToggleNotifProtection: (String, Boolean) -> Unit,
    onGrantUsageAccess: () -> Unit,
    onClearLocalHistory: () -> Unit,
    onNotifyPermissionDenied: () -> Unit,
    modifier: Modifier = Modifier
) {
    var appSearch by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    val telemetryColors = LocalTelemetryColors.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                onSetNudgeNotifications(true)
            } else {
                onSetNudgeNotifications(false)
                onNotifyPermissionDenied()
            }
        }
    )

    val whitelistByPkg = remember(state.whitelistedApps) {
        state.whitelistedApps.associateBy { it.packageName }
    }

    val filteredInstalled by remember(state.installedApps, whitelistByPkg, appSearch) {
        derivedStateOf {
            state.installedApps
                .filter { app ->
                    appSearch.isBlank() ||
                        app.appLabel.contains(appSearch, ignoreCase = true) ||
                        app.category.contains(appSearch, ignoreCase = true)
                }
                .sortedByDescending { it.packageName in whitelistByPkg }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Optimization Mode (Manual vs Scheduled WorkManager)
            item(key = "mode_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.section_optimization_mode),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilterChip(
                                selected = state.preferences.mode == OptimizationMode.MANUAL,
                                onClick = { onSetMode(OptimizationMode.MANUAL) },
                                label = { Text("Manual Checks") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("mode_manual_chip")
                            )
                            FilterChip(
                                selected = state.preferences.mode == OptimizationMode.SCHEDULED,
                                onClick = { onSetMode(OptimizationMode.SCHEDULED) },
                                label = { Text("Scheduled (WorkManager)") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("mode_scheduled_chip")
                            )
                        }

                        if (state.preferences.mode == OptimizationMode.SCHEDULED) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Periodic check cadence (battery-not-low constraint)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(6, 12, 24).forEach { hours ->
                                        FilterChip(
                                            selected = state.preferences.scheduleIntervalHours == hours,
                                            onClick = { onSetIntervalHours(hours) },
                                            label = { Text("Every ${hours}h") }
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Calm Optimization Nudges",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Single grouped notification only when health drops below 82",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.preferences.nudgeNotificationsEnabled,
                                onCheckedChange = { wantEnabled ->
                                    if (wantEnabled &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !state.telemetry.hasNotificationPermission
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onSetNudgeNotifications(wantEnabled)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Privacy & Play Policy Audit
            item(key = "privacy_audit") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = telemetryColors.optimal
                            )
                            Text(
                                text = stringResource(R.string.section_privacy_audit),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        PrivacyAuditRow("Cloud Network Access", "Disabled (0 internet permissions)", true)
                        PrivacyAuditRow("Auto-Backup Extraction", "Blocked (allowBackup=false)", true)
                        PrivacyAuditRow(
                            "Usage Access",
                            if (state.telemetry.hasUsageAccess) "Granted (Local only)" else "Not granted",
                            state.telemetry.hasUsageAccess
                        )
                        PrivacyAuditRow("Local SQLite Records", "${state.localRecordCount} daily app entries", true)

                        if (!state.telemetry.hasUsageAccess) {
                            OutlinedButton(
                                onClick = onGrantUsageAccess,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Configure Usage Access in System Settings")
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Local History Auto-Prune Window",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(7, 14, 30).forEach { days ->
                                    FilterChip(
                                        selected = state.preferences.retentionDays == days,
                                        onClick = { onSetRetentionDays(days) },
                                        label = { Text("$days days") }
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("clear_local_data_button"),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteForever,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_clear_history))
                        }
                    }
                }
            }

            // Important App & Notification Whitelist
            item(key = "whitelist_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.section_whitelist),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${state.whitelistedApps.size} protected",
                            style = TelemetryMonoSmall,
                            color = telemetryColors.optimal
                        )
                    }

                    OutlinedTextField(
                        value = appSearch,
                        onValueChange = { appSearch = it },
                        placeholder = { Text("Search installed apps to protect...") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.Search, contentDescription = "Search whitelist")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("whitelist_search_input")
                    )
                }
            }

            items(filteredInstalled.take(30), key = { it.packageName }) { app ->
                val wlEntry = whitelistByPkg[app.packageName]
                val isProtected = wlEntry != null
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    border = BorderStroke(
                        1.dp,
                        if (isProtected) telemetryColors.optimal.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = if (isProtected) telemetryColors.optimal else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = app.appLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.category,
                                        style = TelemetryMonoSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Switch(
                                checked = isProtected,
                                onCheckedChange = {
                                    onToggleWhitelist(
                                        app.packageName,
                                        app.appLabel,
                                        app.category,
                                        isProtected
                                    )
                                }
                            )
                        }

                        if (wlEntry != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Protect Priority Notifications",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                FilterChip(
                                    selected = wlEntry.protectNotifications,
                                    onClick = {
                                        onToggleNotifProtection(
                                            wlEntry.packageName,
                                            !wlEntry.protectNotifications
                                        )
                                    },
                                    label = { Text(if (wlEntry.protectNotifications) "Protected" else "Standard") }
                                )
                            }
                        }
                    }
                }
            }

            if (state.recentLogs.isNotEmpty()) {
                item(key = "history_header") {
                    Text(
                        text = stringResource(R.string.section_optimization_history),
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                items(state.recentLogs.take(6), key = { it.id }) { log ->
                    val timeLabel = remember(log.timestampMs) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(log.timestampMs))
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${log.triggerType} • $timeLabel",
                                    style = TelemetryMonoSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = log.summary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                text = "${log.healthScoreAfter}/100",
                                style = TelemetryMonoMedium,
                                color = telemetryColors.optimal
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.dialog_clear_title)) },
            text = { Text(stringResource(R.string.dialog_clear_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearLocalHistory()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.dialog_confirm_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }
}

@Composable
private fun PrivacyAuditRow(
    title: String,
    status: String,
    isOptimal: Boolean
) {
    val telemetryColors = LocalTelemetryColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = if (isOptimal) telemetryColors.optimal else telemetryColors.caution,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = status,
                style = TelemetryMonoSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
