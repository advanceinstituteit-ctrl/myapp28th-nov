package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RoutineBlockEntity
import com.example.domain.RoutineModeType
import com.example.ui.theme.TelemetryMonoMedium
import com.example.ui.theme.TelemetryMonoSmall
import com.example.viewmodel.RoutinePulseUiState
import java.util.Calendar
import java.util.Locale

@Composable
fun RoutinesScreen(
    state: RoutinePulseUiState,
    onAutoLearn: () -> Unit,
    onSaveRoutine: (RoutineBlockEntity) -> Unit,
    onDeleteRoutine: (Long) -> Unit,
    onToggleEnabled: (RoutineBlockEntity) -> Unit,
    onToggleNudge: (RoutineBlockEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingBlock by remember { mutableStateOf<RoutineBlockEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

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
            item(key = "routines_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.section_routine_blocks),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Hybrid on-device schedule: RoutinePulse learns peak & sleep windows automatically, and you can edit or add custom routines anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 24-Hour Visual Routine Timeline
            item(key = "timeline_card") {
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
                                text = "24-Hour Routine Strip",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Now: ${state.routineInsight.activeBlockTitle}",
                                style = TelemetryMonoSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        RoutineTimelineBar(blocks = state.routineBlocks)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onAutoLearn,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("auto_learn_routines_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_auto_learn))
                            }

                            Button(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("add_routine_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_add_routine))
                            }
                        }
                    }
                }
            }

            items(state.routineBlocks, key = { it.id }) { block ->
                RoutineBlockCard(
                    block = block,
                    onToggleEnabled = { onToggleEnabled(block) },
                    onToggleNudge = { onToggleNudge(block) },
                    onEdit = { editingBlock = block },
                    onDelete = { onDeleteRoutine(block.id) }
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showCreateDialog) {
        RoutineEditorDialog(
            initialBlock = null,
            onSave = { newBlock ->
                onSaveRoutine(newBlock)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    editingBlock?.let { block ->
        RoutineEditorDialog(
            initialBlock = block,
            onSave = { updated ->
                onSaveRoutine(updated)
                editingBlock = null
            },
            onDismiss = { editingBlock = null }
        )
    }
}

@Composable
private fun RoutineTimelineBar(blocks: List<RoutineBlockEntity>) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val needleColor = MaterialTheme.colorScheme.error
    val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            val slotW = size.width / 24f
            drawRoundRect(
                color = trackColor,
                size = Size(size.width, 16.dp.toPx()),
                topLeft = Offset(0f, 5.dp.toPx()),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )

            blocks.filter { it.isEnabled }.forEach { block ->
                val color = routineModeColor(block.modeType)
                for (hour in 0 until 24) {
                    val active = if (block.startHour < block.endHour) {
                        hour in block.startHour until block.endHour
                    } else {
                        hour >= block.startHour || hour < block.endHour
                    }
                    if (active) {
                        drawRect(
                            color = color.copy(alpha = 0.85f),
                            topLeft = Offset(hour * slotW, 5.dp.toPx()),
                            size = Size(slotW + 0.5f, 16.dp.toPx())
                        )
                    }
                }
            }

            // Current hour marker needle
            val needleX = (currentHour + 0.5f) * slotW
            drawLine(
                color = needleColor,
                start = Offset(needleX, 0f),
                end = Offset(needleX, size.height),
                strokeWidth = 3.dp.toPx()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { label ->
                Text(
                    text = label,
                    style = TelemetryMonoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RoutineBlockCard(
    block: RoutineBlockEntity,
    onToggleEnabled: () -> Unit,
    onToggleNudge: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val modeColor = routineModeColor(block.modeType)
    val modeLabel = runCatching { RoutineModeType.valueOf(block.modeType).displayName }
        .getOrDefault("Custom")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(
            1.dp,
            if (block.isEnabled) modeColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = modeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${formatHourLabel(block.startHour)} – ${formatHourLabel(block.endHour)}",
                            style = TelemetryMonoMedium,
                            color = modeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (block.isAutoLearned) "AUTO" else "CUSTOM",
                            style = TelemetryMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Switch(
                    checked = block.isEnabled,
                    onCheckedChange = { onToggleEnabled() }
                )
            }

            Text(
                text = block.title,
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = "$modeLabel • ${block.description}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = block.nudgeEnabled,
                    onClick = onToggleNudge,
                    label = { Text(if (block.nudgeEnabled) "Nudges On" else "Nudges Muted") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )

                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit ${block.title}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete ${block.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineEditorDialog(
    initialBlock: RoutineBlockEntity?,
    onSave: (RoutineBlockEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initialBlock?.title ?: "Deep Focus") }
    var description by remember {
        mutableStateOf(
            initialBlock?.description ?: "Limit background drainers while keeping whitelisted apps ready."
        )
    }
    var startHour by remember { mutableIntStateOf(initialBlock?.startHour ?: 14) }
    var endHour by remember { mutableIntStateOf(initialBlock?.endHour ?: 17) }
    var selectedMode by remember {
        mutableStateOf(
            initialBlock?.let {
                runCatching { RoutineModeType.valueOf(it.modeType) }.getOrDefault(RoutineModeType.CUSTOM)
            } ?: RoutineModeType.FOCUS_WORK
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = if (initialBlock == null) "Add Routine Window" else "Edit Routine Window")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Routine Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HourStepper(
                        label = "Start",
                        hour = startHour,
                        onChange = { startHour = (it + 24) % 24 },
                        modifier = Modifier.weight(1f)
                    )
                    HourStepper(
                        label = "End",
                        hour = endHour,
                        onChange = { endHour = (it + 24) % 24 },
                        modifier = Modifier.weight(1f)
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RoutineModeType.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Guidance Note") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim().ifEmpty { "Custom Window" }
                    onSave(
                        RoutineBlockEntity(
                            id = initialBlock?.id ?: 0L,
                            title = cleanTitle,
                            startHour = startHour,
                            endHour = endHour,
                            modeType = selectedMode.name,
                            description = description.trim().ifEmpty { selectedMode.guidanceSummary },
                            isAutoLearned = false,
                            isEnabled = initialBlock?.isEnabled ?: true,
                            nudgeEnabled = initialBlock?.nudgeEnabled ?: true
                        )
                    )
                }
            ) {
                Text(stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        }
    )
}

@Composable
private fun HourStepper(
    label: String,
    hour: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = label, style = TelemetryMonoSmall)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(
                    onClick = { onChange(hour - 1) },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(34.dp)
                ) { Text("-") }
                Text(text = formatHourLabel(hour), style = TelemetryMonoMedium)
                OutlinedButton(
                    onClick = { onChange(hour + 1) },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(34.dp)
                ) { Text("+") }
            }
        }
    }
}

private fun routineModeColor(modeType: String): Color {
    return when (runCatching { RoutineModeType.valueOf(modeType) }.getOrNull()) {
        RoutineModeType.MORNING_RAMP -> Color(0xFF0EA5E9)
        RoutineModeType.FOCUS_WORK -> Color(0xFF0D9488)
        RoutineModeType.EVENING_UNWIND -> Color(0xFFD97706)
        RoutineModeType.SLEEP_SAVER -> Color(0xFF6366F1)
        else -> Color(0xFF14B8A6)
    }
}

private fun formatHourLabel(hour: Int): String =
    String.format(Locale.US, "%02d:00", ((hour % 24) + 24) % 24)
