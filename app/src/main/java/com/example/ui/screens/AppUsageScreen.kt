package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AppUsageDisplayItem
import com.example.ui.components.HourlyActivityChart
import com.example.ui.components.UsagePermissionBanner
import com.example.ui.components.formatDurationShort
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.TelemetryMonoMedium
import com.example.ui.theme.TelemetryMonoSmall
import com.example.viewmodel.RoutinePulseUiState
import java.util.Locale

private enum class UsageFilter(val label: String) {
    ALL("All Apps"),
    HIGH_IMPACT("High Impact"),
    WHITELISTED("Whitelisted")
}

@Composable
fun AppUsageScreen(
    state: RoutinePulseUiState,
    onGrantUsageAccess: () -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onOpenAppNotifications: (String) -> Unit,
    onToggleWhitelist: (String, String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(UsageFilter.ALL) }

    val filteredUsage by remember(state.appUsageItems, searchQuery, activeFilter) {
        derivedStateOf {
            state.appUsageItems.filter { item ->
                val matchesQuery = searchQuery.isBlank() ||
                    item.appLabel.contains(searchQuery, ignoreCase = true) ||
                    item.packageName.contains(searchQuery, ignoreCase = true)
                val matchesFilter = when (activeFilter) {
                    UsageFilter.ALL -> true
                    UsageFilter.HIGH_IMPACT -> item.estimatedImpactScore >= 0.45f && !item.isWhitelisted
                    UsageFilter.WHITELISTED -> item.isWhitelisted
                }
                matchesQuery && matchesFilter
            }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "usage_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.section_app_breakdown),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Inspect daily foreground activity and jump directly to Android's Battery & Notification controls.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!state.telemetry.hasUsageAccess) {
                item(key = "usage_gate") {
                    UsagePermissionBanner(onGrantClick = onGrantUsageAccess)
                }
            }

            // 24-hour rhythm card
            item(key = "hourly_chart") {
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.section_hourly_activity),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = formatDurationShort(state.telemetry.totalScreenTimeMs),
                                style = TelemetryMonoMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        HourlyActivityChart(buckets = state.hourlyBuckets)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "PEAK HOUR",
                                    style = TelemetryMonoSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = state.routineInsight.peakHourLabel,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "QUIET WINDOW",
                                    style = TelemetryMonoSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = state.routineInsight.quietWindowLabel,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // Search & Filter Controls
            item(key = "search_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search apps by name or package...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search apps"
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_search_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UsageFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = { Text(filter.label) },
                                modifier = Modifier.testTag("filter_${filter.name.lowercase(Locale.US)}")
                            )
                        }
                    }
                }
            }

            if (filteredUsage.isEmpty()) {
                item(key = "empty_usage") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (state.telemetry.hasUsageAccess) {
                                    "No matching apps recorded yet today"
                                } else {
                                    "Per-app metrics unlock after granting Usage Access"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Use the Privacy tab to pre-whitelist essential apps at any time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredUsage, key = { it.packageName }) { item ->
                    AppUsageCard(
                        item = item,
                        onOpenAppInfo = { onOpenAppInfo(item.packageName) },
                        onOpenNotifications = { onOpenAppNotifications(item.packageName) },
                        onToggleWhitelist = {
                            onToggleWhitelist(item.packageName, item.appLabel, item.isWhitelisted)
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun AppUsageCard(
    item: AppUsageDisplayItem,
    onOpenAppInfo: () -> Unit,
    onOpenNotifications: () -> Unit,
    onToggleWhitelist: () -> Unit
) {
    val telemetryColors = LocalTelemetryColors.current
    val impactColor = when {
        item.isWhitelisted -> telemetryColors.optimal
        item.estimatedImpactScore >= 0.65f -> telemetryColors.alert
        item.estimatedImpactScore >= 0.35f -> telemetryColors.caution
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(impactColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.appLabel.take(1).uppercase(Locale.US),
                        style = MaterialTheme.typography.titleMedium,
                        color = impactColor,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.appLabel,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.isWhitelisted) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = telemetryColors.optimal.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "PROTECTED",
                                    style = TelemetryMonoSmall,
                                    color = telemetryColors.optimal,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${item.launchCount} opens today • ${item.packageName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = formatDurationShort(item.foregroundMs),
                    style = TelemetryMonoMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            LinearProgressIndicator(
                progress = { item.estimatedImpactScore.coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
                color = impactColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenAppInfo,
                        modifier = Modifier.height(42.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Open App Battery Settings",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Battery & Info", style = MaterialTheme.typography.labelMedium)
                    }

                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = "Open notification settings for ${item.appLabel}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onToggleWhitelist,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (item.isWhitelisted) Icons.Filled.Shield else Icons.Outlined.Shield,
                        contentDescription = if (item.isWhitelisted) {
                            "Remove ${item.appLabel} from whitelist"
                        } else {
                            "Add ${item.appLabel} to whitelist"
                        },
                        tint = if (item.isWhitelisted) telemetryColors.optimal else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
