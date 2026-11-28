package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.OptimizationRecommendation
import com.example.domain.SmartCheckSession
import com.example.ui.components.HealthScoreGauge
import com.example.ui.components.RecommendationCard
import com.example.ui.components.TelemetryBentoTile
import com.example.ui.components.UsagePermissionBanner
import com.example.ui.components.formatDurationShort
import com.example.ui.theme.HeroOverlayDark
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.TelemetryMonoMedium
import com.example.ui.theme.TelemetryMonoSmall
import com.example.viewmodel.RoutinePulseUiState
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulseHomeScreen(
    state: RoutinePulseUiState,
    onRefresh: () -> Unit,
    onRunSmartCheck: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    onRecommendationAction: (OptimizationRecommendation) -> Unit,
    onWhitelistFromRec: (String, String) -> Unit,
    onOpenRoutinesTab: () -> Unit,
    onToggleReviewedInCheck: (String) -> Unit,
    onCompleteSmartCheck: () -> Unit,
    onDismissSmartCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val telemetryColors = LocalTelemetryColors.current
    val battery = state.telemetry.battery
    val memory = state.telemetry.memory
    val storage = state.telemetry.storage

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
            // Hero Instrument Header
            item(key = "hero_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = HeroOverlayDark,
                    tonalElevation = 4.dp
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_telemetry_hero),
                            contentDescription = "RoutinePulse telemetry visual backdrop",
                            contentScale = ContentScale.Crop,
                            alpha = 0.42f,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            HeroOverlayDark.copy(alpha = 0.55f),
                                            HeroOverlayDark.copy(alpha = 0.90f)
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Shield,
                                            contentDescription = "Local privacy protection",
                                            tint = Color(0xFF5EEAD4),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "100% On-Device • ${state.preferences.mode.label} Mode",
                                            style = TelemetryMonoSmall,
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = onRefresh,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .testTag("refresh_telemetry_button")
                                ) {
                                    if (state.isRefreshing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = stringResource(R.string.action_refresh),
                                            tint = Color.White
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HealthScoreGauge(score = state.healthScore)

                                Spacer(modifier = Modifier.width(14.dp))

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    HeroQuickStat(
                                        label = "WHITELISTED",
                                        value = "${state.whitelistedApps.size} protected"
                                    )
                                    HeroQuickStat(
                                        label = "SUGGESTIONS",
                                        value = "${state.recommendations.size} ready"
                                    )
                                    HeroQuickStat(
                                        label = "THERMAL",
                                        value = "${battery.temperatureC.roundToInt()}°C • ${battery.healthLabel}"
                                    )
                                }
                            }

                            Button(
                                onClick = onRunSmartCheck,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("run_smart_check_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF2DD4BF),
                                    contentColor = Color(0xFF042F2E)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.action_run_smart_check),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (!state.telemetry.hasUsageAccess) {
                item(key = "usage_banner") {
                    UsagePermissionBanner(onGrantClick = onGrantUsageAccess)
                }
            }

            // 2x2 Live Telemetry Bento Grid
            item(key = "telemetry_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val batteryAccent = when {
                            battery.levelPct <= 20 -> telemetryColors.alert
                            battery.levelPct <= 40 -> telemetryColors.caution
                            else -> telemetryColors.optimal
                        }
                        TelemetryBentoTile(
                            title = stringResource(R.string.metric_battery),
                            primaryValue = "${battery.levelPct}%",
                            subtitle = when {
                                battery.isCharging -> "Charging • ${battery.temperatureC.roundToInt()}°C"
                                battery.isPowerSaveMode -> "Battery Saver On"
                                else -> "Discharging • ${battery.temperatureC.roundToInt()}°C"
                            },
                            progressFraction = battery.levelPct / 100f,
                            accentColor = batteryAccent,
                            icon = if (battery.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                            modifier = Modifier.weight(1f)
                        )

                        val ramAccent = when {
                            memory.usedPct >= 85 -> telemetryColors.alert
                            memory.usedPct >= 72 -> telemetryColors.caution
                            else -> MaterialTheme.colorScheme.primary
                        }
                        TelemetryBentoTile(
                            title = stringResource(R.string.metric_ram),
                            primaryValue = "${memory.usedPct}%",
                            subtitle = "${memory.availableMb} MB free / ${memory.totalMb} MB",
                            progressFraction = memory.usedPct / 100f,
                            accentColor = ramAccent,
                            icon = Icons.Filled.Memory,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val storageAccent = when {
                            storage.usedPct >= 88 -> telemetryColors.alert
                            storage.usedPct >= 78 -> telemetryColors.caution
                            else -> MaterialTheme.colorScheme.secondary
                        }
                        TelemetryBentoTile(
                            title = stringResource(R.string.metric_storage),
                            primaryValue = "${storage.usedPct}%",
                            subtitle = String.format(Locale.US, "%.1f GB free", storage.availableGb),
                            progressFraction = storage.usedPct / 100f,
                            accentColor = storageAccent,
                            icon = Icons.Filled.Storage,
                            modifier = Modifier.weight(1f)
                        )

                        TelemetryBentoTile(
                            title = stringResource(R.string.metric_screen_time),
                            primaryValue = if (state.telemetry.hasUsageAccess) {
                                formatDurationShort(state.telemetry.totalScreenTimeMs)
                            } else {
                                "Locked"
                            },
                            subtitle = if (state.telemetry.hasUsageAccess) {
                                "${state.appUsageItems.size} active apps today"
                            } else {
                                "Grant Usage Access"
                            },
                            progressFraction = if (state.telemetry.hasUsageAccess) {
                                (state.telemetry.totalScreenTimeMs / (6f * 3_600_000f)).coerceIn(0.05f, 1f)
                            } else {
                                0.08f
                            },
                            accentColor = MaterialTheme.colorScheme.primary,
                            icon = Icons.Filled.Smartphone,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Active Routine Window Summary Card
            item(key = "active_routine") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = stringResource(R.string.section_active_routine),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.section_active_routine).uppercase(Locale.US),
                                style = TelemetryMonoSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = state.routineInsight.activeBlockTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = state.routineInsight.activeBlockMode.guidanceSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        TextButton(
                            onClick = onOpenRoutinesTab,
                            modifier = Modifier.testTag("view_routines_shortcut")
                        ) {
                            Text("Edit")
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            item(key = "recs_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.section_smart_suggestions),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${state.recommendations.size} items",
                        style = TelemetryMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(state.recommendations, key = { it.id }) { rec ->
                val whitelistCallback = if (rec.targetPackageName != null && rec.targetAppLabel != null) {
                    { onWhitelistFromRec(rec.targetPackageName, rec.targetAppLabel) }
                } else {
                    null
                }
                RecommendationCard(
                    recommendation = rec,
                    onPrimaryAction = { onRecommendationAction(rec) },
                    onWhitelistTarget = whitelistCallback
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    state.smartCheckSession?.let { session ->
        SmartCheckBottomSheet(
            session = session,
            onActionClick = onRecommendationAction,
            onToggleReviewed = onToggleReviewedInCheck,
            onComplete = onCompleteSmartCheck,
            onDismiss = onDismissSmartCheck
        )
    }
}

@Composable
private fun HeroQuickStat(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = TelemetryMonoSmall,
            color = Color.White.copy(alpha = 0.62f)
        )
        Text(
            text = value,
            style = TelemetryMonoMedium,
            color = Color.White
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartCheckBottomSheet(
    session: SmartCheckSession,
    onActionClick: (OptimizationRecommendation) -> Unit,
    onToggleReviewed: (String) -> Unit,
    onComplete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Guided Smart Check",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Policy-safe actions • Whitelisted apps excluded",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${session.initialScore} → ${session.projectedScore}",
                        style = TelemetryMonoMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            session.recommendations.take(4).forEach { rec ->
                val isReviewed = rec.id in session.reviewedIds
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(
                        1.dp,
                        if (isReviewed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Checkbox(
                            checked = isReviewed,
                            onCheckedChange = { onToggleReviewed(rec.id) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.title,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = rec.estimatedBenefit,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                onToggleReviewed(rec.id)
                                onActionClick(rec)
                            }
                        ) {
                            Text(rec.actionLabel)
                        }
                    }
                }
            }

            Button(
                onClick = onComplete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("complete_smart_check_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Complete & Log Check")
            }
        }
    }
}
