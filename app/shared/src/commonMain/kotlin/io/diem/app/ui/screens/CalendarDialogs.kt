package io.diem.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import core.diem.lib.model.Block
import core.diem.lib.model.InputParsing
import core.diem.lib.model.ItemId
import core.diem.lib.model.Strength
import core.diem.lib.model.Task
import core.diem.lib.model.Workspace
import core.diem.lib.model.WorkspaceId
import io.diem.app.ui.components.DiemDatePickerDialog
import io.diem.app.ui.components.DiemTimePickerDialog
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

enum class CalendarCreateKind(val label: String) {
    EVENT("Event"),
    TASK("Task"),
    WINDOW("Window"),
    PIN_BLOCK("Pin task"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarCreateDialog(
    initialDate: LocalDate,
    initialTime: LocalTime,
    workspaces: List<Workspace>,
    defaultWorkspaceId: WorkspaceId,
    tasks: List<Task>,
    timeZone: TimeZone,
    onCreateEvent: (wsId: WorkspaceId, title: String, isFree: Boolean, date: LocalDate, time: LocalTime, durationMin: Int, isAllDay: Boolean) -> Unit,
    onCreateTask: (wsId: WorkspaceId, title: String, pinStart: Instant?, estimateMin: Int) -> Unit,
    onCreateWindow: (wsId: WorkspaceId, title: String, strength: Strength, anchorDate: LocalDate, startTime: LocalTime, durationMin: Int, repeating: Boolean) -> Unit,
    onCreatePinnedBlock: (taskId: ItemId, start: Instant, durationMin: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var kind by remember { mutableStateOf(CalendarCreateKind.EVENT) }
    var wsId by remember { mutableStateOf(defaultWorkspaceId) }
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(initialDate) }
    var time by remember { mutableStateOf(initialTime) }
    var durationText by remember { mutableStateOf("1h") }
    var isAllDay by remember { mutableStateOf(false) }
    var isFree by remember { mutableStateOf(false) }
    var pinTaskOnCalendar by remember { mutableStateOf(true) }
    var windowStrength by remember { mutableStateOf(Strength.REQUIRED) }
    var windowRepeating by remember { mutableStateOf(true) }
    var selectedTaskId by remember { mutableStateOf(tasks.firstOrNull()?.id) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val defaultDur = when (kind) {
        CalendarCreateKind.WINDOW -> 480
        CalendarCreateKind.TASK, CalendarCreateKind.PIN_BLOCK -> 30
        CalendarCreateKind.EVENT -> 60
    }
    val parsedDurMins = (InputParsing.parseForgivingDurationMinutes(durationText)?.toInt() ?: defaultDur).coerceAtLeast(15)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to Calendar", maxLines = 1, softWrap = false) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CalendarCreateKind.entries.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = {
                                kind = k
                                durationText = when (k) {
                                    CalendarCreateKind.WINDOW -> "4h"
                                    CalendarCreateKind.EVENT -> "1h"
                                    CalendarCreateKind.TASK, CalendarCreateKind.PIN_BLOCK -> "30m"
                                }
                            },
                            label = { Text(k.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("calendar_create_kind_${k.name.lowercase()}"),
                        )
                    }
                }

                if (kind == CalendarCreateKind.PIN_BLOCK) {
                    if (tasks.isEmpty()) {
                        Text(
                            "No tasks yet. Switch to Task above to create one first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text("Choose task to pin", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            tasks.take(12).forEach { t ->
                                FilterChip(
                                    selected = selectedTaskId == t.id,
                                    onClick = { selectedTaskId = t.id },
                                    label = { Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("${kind.label} title (optional)") },
                        placeholder = { Text("Untitled ${kind.label}") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("calendar_create_title_input"),
                    )

                    if (workspaces.size > 1) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            workspaces.forEach { ws ->
                                FilterChip(
                                    selected = wsId == ws.id,
                                    onClick = { wsId = ws.id },
                                    leadingIcon = {
                                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(ws.colorHex)))
                                    },
                                    label = { Text(ws.name, maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                    }
                }

                // Conditional date & time controls
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(date.toString(), maxLines = 1, softWrap = false)
                    }
                    val showTime = (kind == CalendarCreateKind.EVENT && !isAllDay) ||
                        kind == CalendarCreateKind.WINDOW ||
                        kind == CalendarCreateKind.PIN_BLOCK ||
                        (kind == CalendarCreateKind.TASK && pinTaskOnCalendar)
                    if (showTime) {
                        OutlinedButton(onClick = { showTimePicker = true }) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(InputParsing.formatTime24(time), maxLines = 1, softWrap = false)
                        }
                    }
                }

                val showDuration = kind != CalendarCreateKind.EVENT || !isAllDay
                AnimatedVisibility(
                    visible = showDuration,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val presets = if (kind == CalendarCreateKind.WINDOW) {
                            listOf("1h", "2h", "4h", "8h")
                        } else {
                            listOf("15m", "30m", "45m", "1h", "2h")
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            presets.forEach { p ->
                                FilterChip(
                                    selected = durationText.trim().equals(p, ignoreCase = true),
                                    onClick = { durationText = p },
                                    label = { Text(p, maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { durationText = it },
                            label = { Text("Duration (e.g. 45m, 1.5h, 90)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                when (kind) {
                    CalendarCreateKind.EVENT -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Switch(checked = isAllDay, onCheckedChange = { isAllDay = it })
                            Text("All-day", style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Switch(checked = isFree, onCheckedChange = { isFree = it })
                            Text("Free (allow tasks over it)", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    CalendarCreateKind.TASK -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Switch(checked = pinTaskOnCalendar, onCheckedChange = { pinTaskOnCalendar = it })
                            Text("Pin block at this time", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    CalendarCreateKind.WINDOW -> {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Strength.entries.forEach { s ->
                                FilterChip(
                                    selected = windowStrength == s,
                                    onClick = { windowStrength = s },
                                    label = { Text(s.name.lowercase().replaceFirstChar { it.uppercase() }, maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Switch(checked = windowRepeating, onCheckedChange = { windowRepeating = it })
                            Text("Repeat every weekday", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    CalendarCreateKind.PIN_BLOCK -> Unit
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val slotInstant = date.atTime(time).toInstant(timeZone)
                    when (kind) {
                        CalendarCreateKind.EVENT -> onCreateEvent(wsId, title, isFree, date, time, parsedDurMins, isAllDay)
                        CalendarCreateKind.TASK -> onCreateTask(wsId, title, if (pinTaskOnCalendar) slotInstant else null, parsedDurMins)
                        CalendarCreateKind.WINDOW -> onCreateWindow(wsId, title, windowStrength, date, time, parsedDurMins, windowRepeating)
                        CalendarCreateKind.PIN_BLOCK -> selectedTaskId?.let { tid -> onCreatePinnedBlock(tid, slotInstant, parsedDurMins) }
                    }
                    onDismiss()
                },
                enabled = kind != CalendarCreateKind.PIN_BLOCK || selectedTaskId != null,
                modifier = Modifier.testTag("calendar_create_confirm_button"),
            ) {
                Text(if (kind == CalendarCreateKind.PIN_BLOCK) "Pin block" else "Create", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", maxLines = 1, softWrap = false) }
        },
    )

    if (showDatePicker) {
        DiemDatePickerDialog(
            initialDate = date,
            onSelect = { date = it },
            onDismiss = { showDatePicker = false },
        )
    }
    if (showTimePicker) {
        DiemTimePickerDialog(
            title = "Start time",
            initialTime = time,
            onSelect = { time = it },
            onDismiss = { showTimePicker = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarBlockActionDialog(
    block: Block,
    task: Task?,
    timeZone: TimeZone,
    onEditTask: (ItemId) -> Unit,
    onUpdateBlock: (blockId: String, start: Instant, durationMinutes: Int, pinned: Boolean) -> Unit,
    onDeleteBlock: (blockId: String) -> Unit,
    onDeleteTask: (Task) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialLocal = remember(block.id, block.start) { block.start.toLocalDateTime(timeZone) }
    var date by remember(block.id) { mutableStateOf(initialLocal.date) }
    var time by remember(block.id) { mutableStateOf(initialLocal.time) }
    var durationText by remember(block.id) {
        mutableStateOf(InputParsing.formatDurationShort(block.duration.inWholeMinutes.coerceAtLeast(15)))
    }
    var pinned by remember(block.id) { mutableStateOf(block.pinned) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val parsedDurMins = (InputParsing.parseForgivingDurationMinutes(durationText)?.toInt() ?: block.duration.inWholeMinutes.toInt()).coerceAtLeast(15)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = task?.title ?: "Task Block",
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Pinned (never auto-moved)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(date.toString(), maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(onClick = { showTimePicker = true }) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(InputParsing.formatTime24(time), maxLines = 1, softWrap = false)
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("15m", "30m", "45m", "1h", "2h").forEach { d ->
                        FilterChip(
                            selected = durationText.trim().equals(d, ignoreCase = true),
                            onClick = { durationText = d },
                            label = { Text(d, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it },
                    label = { Text("Duration (e.g. 45m, 1.5h, 90)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (task != null) {
                        OutlinedButton(onClick = {
                            onDismiss()
                            onEditTask(task.id)
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit task", maxLines = 1, softWrap = false)
                        }
                    }
                    TextButton(onClick = {
                        onDeleteBlock(block.id)
                        onDismiss()
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Remove block", maxLines = 1, softWrap = false)
                    }
                    if (task != null) {
                        TextButton(onClick = {
                            onDeleteTask(task)
                            onDismiss()
                        }) {
                            Text(
                                "Delete task",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val newStart = date.atTime(time).toInstant(timeZone)
                    onUpdateBlock(block.id, newStart, parsedDurMins, pinned)
                    onDismiss()
                },
            ) {
                Text("Save block", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", maxLines = 1, softWrap = false) }
        },
    )

    if (showDatePicker) {
        DiemDatePickerDialog(
            initialDate = date,
            onSelect = { date = it },
            onDismiss = { showDatePicker = false },
        )
    }
    if (showTimePicker) {
        DiemTimePickerDialog(
            title = "Block start time",
            initialTime = time,
            onSelect = { time = it },
            onDismiss = { showTimePicker = false },
        )
    }
}
