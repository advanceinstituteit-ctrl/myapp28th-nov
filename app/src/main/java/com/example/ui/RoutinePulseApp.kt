package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.local.OptimizationMode
import com.example.data.system.SafeSettingsNavigator
import com.example.domain.OptimizationRecommendation
import com.example.domain.RecommendationActionType
import com.example.ui.screens.AppUsageScreen
import com.example.ui.screens.PulseHomeScreen
import com.example.ui.screens.RoutinesScreen
import com.example.ui.screens.WhitelistPrivacyScreen
import com.example.viewmodel.RoutinePulseViewModel

enum class RoutinePulseDestination(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    PULSE(
        routeId = "pulse_home",
        labelRes = R.string.nav_pulse,
        selectedIcon = Icons.Filled.MonitorHeart,
        unselectedIcon = Icons.Outlined.MonitorHeart
    ),
    APPS(
        routeId = "app_usage",
        labelRes = R.string.nav_apps,
        selectedIcon = Icons.Filled.Apps,
        unselectedIcon = Icons.Outlined.Apps
    ),
    ROUTINES(
        routeId = "routines_schedule",
        labelRes = R.string.nav_routines,
        selectedIcon = Icons.Filled.Schedule,
        unselectedIcon = Icons.Outlined.Schedule
    ),
    PRIVACY(
        routeId = "whitelist_privacy",
        labelRes = R.string.nav_privacy,
        selectedIcon = Icons.Filled.Shield,
        unselectedIcon = Icons.Outlined.Shield
    )
}

@Composable
fun RoutinePulseApp(
    viewModel: RoutinePulseViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentDestination by rememberSaveable { mutableStateOf(RoutinePulseDestination.PULSE) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Automatically refresh telemetry and permission status when returning from System Settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshTelemetry(showFeedback = false)
    }

    LaunchedEffect(state.snackbarMessage) {
        val message = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeSnackbar()
    }

    // Standard back navigation from secondary tabs back to Pulse Home
    BackHandler(enabled = currentDestination != RoutinePulseDestination.PULSE) {
        currentDestination = RoutinePulseDestination.PULSE
    }

    val handleRecommendationAction: (OptimizationRecommendation) -> Unit = { rec ->
        when (rec.actionType) {
            RecommendationActionType.OPEN_USAGE_ACCESS -> {
                if (!SafeSettingsNavigator.openUsageAccessSettings(context)) {
                    viewModel.showMessage("Open Settings > Apps > Special app access > Usage access")
                }
            }
            RecommendationActionType.OPEN_APP_INFO -> {
                val pkg = rec.targetPackageName ?: context.packageName
                if (!SafeSettingsNavigator.openAppInfoSettings(context, pkg)) {
                    viewModel.showMessage("Unable to open App Info on this device")
                }
            }
            RecommendationActionType.OPEN_BATTERY_OPTIMIZATION -> {
                if (!SafeSettingsNavigator.openBatteryOptimizationSettings(context)) {
                    viewModel.showMessage("Open System Settings > Battery to adjust app restrictions")
                }
            }
            RecommendationActionType.OPEN_BATTERY_SAVER -> {
                if (!SafeSettingsNavigator.openBatterySaverSettings(context)) {
                    viewModel.showMessage("Open System Settings > Battery Saver")
                }
            }
            RecommendationActionType.OPEN_STORAGE_SETTINGS -> {
                if (!SafeSettingsNavigator.openStorageSettings(context)) {
                    viewModel.showMessage("Open System Settings > Storage")
                }
            }
            RecommendationActionType.OPEN_APP_NOTIFICATIONS -> {
                val pkg = rec.targetPackageName ?: context.packageName
                SafeSettingsNavigator.openAppNotificationSettings(context, pkg)
            }
            RecommendationActionType.WHITELIST_APP -> {
                val pkg = rec.targetPackageName
                val label = rec.targetAppLabel
                if (pkg != null && label != null) {
                    viewModel.toggleWhitelist(pkg, label, currentlyWhitelisted = false)
                }
            }
            RecommendationActionType.ENABLE_SCHEDULED_MODE -> {
                viewModel.setOptimizationMode(OptimizationMode.SCHEDULED)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        RoutinePulseDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.routeId}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        RoutinePulseDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.routeId}")
                            )
                        }
                    }
                }

                when (currentDestination) {
                    RoutinePulseDestination.PULSE -> PulseHomeScreen(
                        state = state,
                        onRefresh = { viewModel.refreshTelemetry(showFeedback = true) },
                        onRunSmartCheck = { viewModel.startSmartCheck() },
                        onGrantUsageAccess = { SafeSettingsNavigator.openUsageAccessSettings(context) },
                        onRecommendationAction = handleRecommendationAction,
                        onWhitelistFromRec = { pkg, label ->
                            viewModel.toggleWhitelist(pkg, label, currentlyWhitelisted = false)
                        },
                        onOpenRoutinesTab = { currentDestination = RoutinePulseDestination.ROUTINES },
                        onToggleReviewedInCheck = { viewModel.markRecommendationReviewed(it) },
                        onCompleteSmartCheck = { viewModel.completeSmartCheck() },
                        onDismissSmartCheck = { viewModel.dismissSmartCheck() }
                    )

                    RoutinePulseDestination.APPS -> AppUsageScreen(
                        state = state,
                        onGrantUsageAccess = { SafeSettingsNavigator.openUsageAccessSettings(context) },
                        onOpenAppInfo = { pkg -> SafeSettingsNavigator.openAppInfoSettings(context, pkg) },
                        onOpenAppNotifications = { pkg ->
                            SafeSettingsNavigator.openAppNotificationSettings(context, pkg)
                        },
                        onToggleWhitelist = { pkg, label, currentlyWhitelisted ->
                            viewModel.toggleWhitelist(pkg, label, currentlyWhitelisted = currentlyWhitelisted)
                        }
                    )

                    RoutinePulseDestination.ROUTINES -> RoutinesScreen(
                        state = state,
                        onAutoLearn = { viewModel.runAutoLearnRoutines() },
                        onSaveRoutine = { viewModel.saveRoutineBlock(it) },
                        onDeleteRoutine = { viewModel.deleteRoutineBlock(it) },
                        onToggleEnabled = { viewModel.toggleRoutineEnabled(it) },
                        onToggleNudge = { viewModel.toggleRoutineNudge(it) }
                    )

                    RoutinePulseDestination.PRIVACY -> WhitelistPrivacyScreen(
                        state = state,
                        onSetMode = { viewModel.setOptimizationMode(it) },
                        onSetIntervalHours = { viewModel.setScheduleIntervalHours(it) },
                        onSetNudgeNotifications = { viewModel.setNudgeNotificationsEnabled(it) },
                        onSetRetentionDays = { viewModel.setRetentionDays(it) },
                        onToggleWhitelist = { pkg, label, category, currentlyWhitelisted ->
                            viewModel.toggleWhitelist(pkg, label, category, currentlyWhitelisted)
                        },
                        onToggleNotifProtection = { pkg, protect ->
                            viewModel.toggleNotificationProtection(pkg, protect)
                        },
                        onGrantUsageAccess = { SafeSettingsNavigator.openUsageAccessSettings(context) },
                        onClearLocalHistory = { viewModel.clearAllLocalHistory() },
                        onNotifyPermissionDenied = {
                            viewModel.showMessage("Notification permission denied — scheduled checks still log locally")
                        }
                    )
                }
            }
        }
    }
}
