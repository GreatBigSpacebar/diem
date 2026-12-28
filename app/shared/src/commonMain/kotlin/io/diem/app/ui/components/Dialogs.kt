package io.diem.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import core.diem.lib.domain.InheritanceSuggestion
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.model.EditScope
import core.diem.lib.model.FieldType
import core.diem.lib.model.Filter
import core.diem.lib.model.ItemType
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.Window
import core.diem.lib.model.Workspace
import io.diem.app.state.RecurrenceScopePrompt

@Composable
fun RecurrenceScopeDialog(
    prompt: RecurrenceScopePrompt,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(prompt.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (prompt.isDelete) "Which occurrences should be removed?"
                    else "Which occurrences should receive this change?",
                )
                Button(onClick = { prompt.onConfirm(EditScope.THIS_ONE) }, modifier = Modifier.fillMaxWidth()) {
                    Text("This one")
                }
                OutlinedButton(
                    onClick = { prompt.onConfirm(EditScope.THIS_AND_FOLLOWING) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("This and following")
                }
                OutlinedButton(onClick = { prompt.onConfirm(EditScope.ALL) }, modifier = Modifier.fillMaxWidth()) {
                    Text("All occurrences")
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ReschedulePromptDialog(
    onDecision: (reschedule: Boolean, dontAskAgain: Boolean) -> Unit,
) {
    var dontAsk by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { onDecision(false, false) },
        title = { Text("Schedule out of date") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Your changes affect the schedule. Would you like to reschedule now?")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dontAsk, onCheckedChange = { dontAsk = it })
                    Text("Don't ask again")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onDecision(true, dontAsk) }) { Text("Reschedule") }
        },
        dismissButton = {
            TextButton(onClick = { onDecision(false, dontAsk) }) { Text("Not now") }
        },
    )
}

@Composable
fun DeadlineInheritanceDialog(
    suggestion: InheritanceSuggestion,
    predecessorTitle: String,
    dependentTitle: String,
    onDecision: (inherit: Boolean, dontAskAgain: Boolean) -> Unit,
) {
    var dontAsk by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { onDecision(false, false) },
        title = { Text("Inherit deadline?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "'$predecessorTitle' has a missing or later deadline than '$dependentTitle' needs. " +
                        "Inherit an earlier deadline so the scheduler can finish it in time?",
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dontAsk, onCheckedChange = { dontAsk = it })
                    Text("Don't ask again")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onDecision(true, dontAsk) }) { Text("Inherit") }
        },
        dismissButton = {
            TextButton(onClick = { onDecision(false, dontAsk) }) { Text("Not now") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterBuilderDialog(
    title: String,
    initialFilter: Filter,
    workspaces: List<Workspace>,
    onApply: (Filter) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedType by remember { mutableStateOf<ItemType?>(null) }
    var selectedPriority by remember { mutableStateOf<Priority?>(null) }
    var selectedStatus by remember { mutableStateOf<Status?>(null) }
    var selectedWorkspace by remember { mutableStateOf<String?>(null) }
    var tagText by remember { mutableStateOf("") }
    var hasDeadlineOnly by remember { mutableStateOf(false) }
    var negateAll by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Current: ${initialFilter.summary()}", style = MaterialTheme.typography.bodySmall)
                Text("Type", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ItemType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = if (selectedType == t) null else t },
                            label = { Text(t.name) },
                        )
                    }
                }
                Text("Workspace", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    workspaces.forEach { ws ->
                        FilterChip(
                            selected = selectedWorkspace == ws.id,
                            onClick = { selectedWorkspace = if (selectedWorkspace == ws.id) null else ws.id },
                            label = { Text(ws.name) },
                        )
                    }
                }
                Text("Priority", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(Priority.Critical, Priority.Major, Priority.Minor).forEach { p ->
                        FilterChip(
                            selected = selectedPriority == p,
                            onClick = { selectedPriority = if (selectedPriority == p) null else p },
                            label = { Text(p.name) },
                        )
                    }
                }
                OutlinedTextField(
                    value = tagText,
                    onValueChange = { tagText = it },
                    label = { Text("Tag (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasDeadlineOnly, onCheckedChange = { hasDeadlineOnly = it })
                    Text("Has deadline")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = negateAll, onCheckedChange = { negateAll = it })
                    Text("Invert rule (NOT)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parts = buildList {
                        selectedType?.let { add(Filter.OfType(it)) }
                        selectedWorkspace?.let { add(Filter.InWorkspace(it)) }
                        selectedPriority?.let { add(Filter.HasPriority(it)) }
                        selectedStatus?.let { add(Filter.HasStatus(it)) }
                        if (tagText.isNotBlank()) add(Filter.HasTag(tagText.trim().lowercase()))
                        if (hasDeadlineOnly) add(Filter.HasDeadline)
                    }
                    val combined = when (parts.size) {
                        0 -> Filter.All
                        1 -> parts.first()
                        else -> Filter.And(parts)
                    }
                    onApply(if (negateAll && combined != Filter.All) Filter.Not(combined) else combined)
                },
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onApply(Filter.All) }) { Text("Clear") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceCreatorDialog(
    onCreate: (String, Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    val palette = listOf(
        0xFF2456D3 to "Blue",
        0xFF0E8FA3 to "Teal",
        0xFF159B56 to "Green",
        0xFFE5A524 to "Amber",
        0xFFD42E3F to "Red",
    )
    var color by remember { mutableStateOf(palette.first().first) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Workspace") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Workspace name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Color", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    palette.forEach { (hex, label) ->
                        val selected = color == hex
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { color = hex }
                                .semantics {
                                    contentDescription = if (selected) "$label color selected" else "Select $label color"
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(name, color) }, enabled = name.isNotBlank()) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresetEditorDialog(
    initial: SchedulerPreset?,
    windows: List<Window>,
    onSave: (SchedulerPreset) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var bufferText by remember { mutableStateOf((initial?.bufferMinutes ?: 5).toString()) }
    var maxHoursText by remember { mutableStateOf((initial?.maxDailyHours ?: 8).toString()) }
    var selectedWindowIds by remember { mutableStateOf(initial?.windowIds ?: emptySet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Scheduler Preset" else "Edit Preset") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Preset name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bufferText,
                        onValueChange = { bufferText = it.filter(Char::isDigit) },
                        label = { Text("Buffer (min)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = maxHoursText,
                        onValueChange = { maxHoursText = it.filter(Char::isDigit) },
                        label = { Text("Max hrs/day") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (windows.isNotEmpty()) {
                    Text("Included windows", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        windows.forEach { w ->
                            FilterChip(
                                selected = w.id in selectedWindowIds,
                                onClick = {
                                    selectedWindowIds = if (w.id in selectedWindowIds) {
                                        selectedWindowIds - w.id
                                    } else selectedWindowIds + w.id
                                },
                                label = { Text(w.title) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val preset = (initial ?: SchedulerPreset(id = "preset_${name.hashCode()}", name = name.trim())).copy(
                        name = name.trim(),
                        bufferMinutes = bufferText.toIntOrNull() ?: 5,
                        maxDailyHours = maxHoursText.toIntOrNull()?.coerceAtLeast(1) ?: 8,
                        windowIds = selectedWindowIds,
                    )
                    onSave(preset)
                },
                enabled = name.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomFieldCreatorDialog(
    workspaces: List<Workspace>,
    defaultWorkspaceId: String,
    onCreate: (String, String, FieldType, Set<ItemType>) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var wsId by remember { mutableStateOf(defaultWorkspaceId) }
    var type by remember { mutableStateOf(FieldType.TEXT) }
    var appliesTo by remember { mutableStateOf(setOf(ItemType.TASK, ItemType.EVENT, ItemType.WINDOW)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Custom Field") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Field name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    workspaces.forEach { ws ->
                        FilterChip(selected = wsId == ws.id, onClick = { wsId = ws.id }, label = { Text(ws.name) })
                    }
                }
                Text("Type (cannot be changed later)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldType.entries.forEach { ft ->
                        FilterChip(
                            selected = type == ft,
                            onClick = { type = ft },
                            label = { Text(ft.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
                Text("Applies to", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ItemType.entries.forEach { itype ->
                        val active = itype in appliesTo
                        FilterChip(
                            selected = active,
                            onClick = {
                                val next = if (active) appliesTo - itype else appliesTo + itype
                                if (next.isNotEmpty()) appliesTo = next
                            },
                            label = { Text(itype.name) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(wsId, name, type, appliesTo) }, enabled = name.isNotBlank()) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
