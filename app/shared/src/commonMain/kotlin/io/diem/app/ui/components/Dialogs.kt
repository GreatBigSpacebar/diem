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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import core.diem.lib.domain.InheritanceSuggestion
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.EditScope
import core.diem.lib.model.FieldOption
import core.diem.lib.model.FieldType
import core.diem.lib.model.Filter
import core.diem.lib.model.Item
import core.diem.lib.model.ItemType
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.ViewKind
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
    items: List<Item> = emptyList(),
    onApply: (Filter) -> Unit,
    onDismiss: () -> Unit,
) {
    val parsed = remember(initialFilter) { parseSimpleFilter(initialFilter) }
    var selectedType by remember(initialFilter) { mutableStateOf(parsed.type) }
    var selectedPriority by remember(initialFilter) { mutableStateOf(parsed.priority) }
    var selectedStatus by remember(initialFilter) { mutableStateOf(parsed.status) }
    var selectedWorkspace by remember(initialFilter) { mutableStateOf(parsed.workspaceId) }
    var selectedItemId by remember(initialFilter) { mutableStateOf(parsed.itemId) }
    var tagText by remember(initialFilter) { mutableStateOf(parsed.tag.orEmpty()) }
    var queryText by remember(initialFilter) { mutableStateOf(parsed.textQuery.orEmpty()) }
    var hasDeadlineOnly by remember(initialFilter) { mutableStateOf(parsed.hasDeadline) }
    var useOrCombinator by remember(initialFilter) { mutableStateOf(parsed.useOr) }
    var negateAll by remember(initialFilter) { mutableStateOf(parsed.negated) }

    val wsNames = remember(workspaces) { workspaces.associate { it.id to it.name } }
    val itemTitles = remember(items) { items.associate { it.id to it.title } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Current: ${initialFilter.summary(wsNames, itemTitles)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Combine conditions", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !useOrCombinator,
                        onClick = { useOrCombinator = false },
                        label = { Text("Match ALL (AND)", maxLines = 1, softWrap = false) },
                    )
                    FilterChip(
                        selected = useOrCombinator,
                        onClick = { useOrCombinator = true },
                        label = { Text("Match ANY (OR)", maxLines = 1, softWrap = false) },
                    )
                }
                Text("Type", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ItemType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = if (selectedType == t) null else t },
                            label = { Text(t.name.lowercase().replaceFirstChar { it.uppercase() }, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                Text("Workspace", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    workspaces.forEach { ws ->
                        FilterChip(
                            selected = selectedWorkspace == ws.id,
                            onClick = { selectedWorkspace = if (selectedWorkspace == ws.id) null else ws.id },
                            label = { Text(ws.name, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                Text("Status (Tasks)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Status.DefaultAvailableStatuses.forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = if (selectedStatus == st) null else st },
                            label = { Text(st.name, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                Text("Priority (Tasks)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(Priority.Critical, Priority.Major, Priority.Important, Priority.Minor).forEach { p ->
                        FilterChip(
                            selected = selectedPriority == p,
                            onClick = { selectedPriority = if (selectedPriority == p) null else p },
                            label = { Text(p.name, maxLines = 1, softWrap = false) },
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
                OutlinedTextField(
                    value = queryText,
                    onValueChange = { queryText = it },
                    label = { Text("Title / notes contains (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (items.isNotEmpty() && selectedItemId != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Specific item: ${itemTitles[selectedItemId] ?: selectedItemId}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { selectedItemId = null }) { Text("Clear") }
                    }
                }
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
                        selectedItemId?.let { add(Filter.SpecificItem(it)) }
                        if (tagText.isNotBlank()) add(Filter.HasTag(tagText.trim().lowercase().removePrefix("#")))
                        if (queryText.isNotBlank()) add(Filter.TextContains(queryText.trim()))
                        if (hasDeadlineOnly) add(Filter.HasDeadline)
                    }
                    val combined = when (parts.size) {
                        0 -> Filter.All
                        1 -> parts.first()
                        else -> if (useOrCombinator) Filter.Or(parts) else Filter.And(parts)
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

private data class ParsedFilterDraft(
    val type: ItemType? = null,
    val priority: Priority? = null,
    val status: Status? = null,
    val workspaceId: String? = null,
    val itemId: String? = null,
    val tag: String? = null,
    val textQuery: String? = null,
    val hasDeadline: Boolean = false,
    val useOr: Boolean = false,
    val negated: Boolean = false,
)

private fun parseSimpleFilter(filter: Filter): ParsedFilterDraft {
    var negated = false
    val core = if (filter is Filter.Not) {
        negated = true
        filter.filter
    } else filter

    val useOr = core is Filter.Or
    val atoms = when (core) {
        is Filter.And -> core.filters
        is Filter.Or -> core.filters
        Filter.All, Filter.None -> emptyList()
        else -> listOf(core)
    }

    var type: ItemType? = null
    var priority: Priority? = null
    var status: Status? = null
    var workspaceId: String? = null
    var itemId: String? = null
    var tag: String? = null
    var textQuery: String? = null
    var hasDeadline = false

    atoms.forEach { atom ->
        when (atom) {
            is Filter.OfType -> if (type == null) type = atom.type
            is Filter.HasPriority -> if (priority == null) priority = atom.priority
            is Filter.HasStatus -> if (status == null) status = atom.status
            is Filter.InWorkspace -> if (workspaceId == null) workspaceId = atom.workspaceId
            is Filter.SpecificItem -> if (itemId == null) itemId = atom.itemId
            is Filter.HasTag -> if (tag == null) tag = atom.tagId
            is Filter.TextContains -> if (textQuery == null) textQuery = atom.query
            Filter.HasDeadline -> hasDeadline = true
            else -> Unit
        }
    }

    return ParsedFilterDraft(
        type = type,
        priority = priority,
        status = status,
        workspaceId = workspaceId,
        itemId = itemId,
        tag = tag,
        textQuery = textQuery,
        hasDeadline = hasDeadline,
        useOr = useOr,
        negated = negated,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceCreatorDialog(
    initial: Workspace? = null,
    onCreate: (String, Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    val palette = listOf(
        0xFF2456D3 to "Blue",
        0xFF0E8FA3 to "Teal",
        0xFF159B56 to "Green",
        0xFFE5A524 to "Amber",
        0xFFD42E3F to "Red",
    )
    var color by remember(initial?.id) { mutableStateOf(initial?.colorHex ?: palette.first().first) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Workspace" else "Edit Workspace") },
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
            Button(
                onClick = { onCreate(name, color) },
                enabled = name.isNotBlank(),
            ) {
                Text(if (initial == null) "Create" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavedViewDialog(
    title: String,
    initialName: String = "",
    allowKindPicker: Boolean,
    onConfirm: (name: String, kind: ViewKind) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var kind by remember { mutableStateOf(ViewKind.TABLE) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("View name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (allowKindPicker) {
                    Text("View type", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ViewKind.entries.forEach { k ->
                            FilterChip(
                                selected = kind == k,
                                onClick = { kind = k },
                                label = { Text(k.name.lowercase().replaceFirstChar { it.uppercase() }, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name.trim(), kind) }, enabled = name.isNotBlank()) {
                Text("Save")
            }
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
    initial: CustomFieldDefinition? = null,
    onCreate: (
        wsId: String,
        name: String,
        type: FieldType,
        appliesTo: Set<ItemType>,
        currency: String,
        decimals: Int,
        maxRating: Int,
        options: List<FieldOption>,
        required: Boolean,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var wsId by remember(initial?.id) { mutableStateOf(initial?.workspaceId ?: defaultWorkspaceId) }
    var type by remember(initial?.id) { mutableStateOf(initial?.type ?: FieldType.TEXT) }
    var appliesTo by remember(initial?.id) {
        mutableStateOf(initial?.appliesTo ?: setOf(ItemType.TASK, ItemType.EVENT, ItemType.WINDOW))
    }
    var currency by remember(initial?.id) { mutableStateOf(initial?.currency ?: "USD") }
    var decimalsText by remember(initial?.id) { mutableStateOf((initial?.decimals ?: 2).toString()) }
    var maxRatingText by remember(initial?.id) { mutableStateOf((initial?.maxRating ?: 5).toString()) }
    var options by remember(initial?.id) { mutableStateOf(initial?.options ?: emptyList()) }
    var newOptionLabel by remember(initial?.id) { mutableStateOf("") }
    var optionCounter by remember(initial?.id) { mutableStateOf((initial?.options?.size ?: 0) + 1) }
    var required by remember(initial?.id) { mutableStateOf(initial?.required ?: false) }

    val isEditing = initial != null
    val needsOptions = type == FieldType.DROPDOWN || type == FieldType.LABELS

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Edit Custom Field" else "New Custom Field") },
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
                if (!isEditing) {
                    Text("Workspace", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        workspaces.forEach { ws ->
                            FilterChip(
                                selected = wsId == ws.id,
                                onClick = { wsId = ws.id },
                                label = { Text(ws.name, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    Text("Type (cannot be changed later)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FieldType.entries.forEach { ft ->
                            FilterChip(
                                selected = type == ft,
                                onClick = { type = ft },
                                label = {
                                    Text(
                                        text = ft.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() },
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Type: ${type.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }} (locked)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                when (type) {
                    FieldType.MONEY -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = currency,
                                onValueChange = { currency = it.take(5).uppercase() },
                                label = { Text("Currency") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = decimalsText,
                                onValueChange = { decimalsText = it.filter(Char::isDigit).take(1) },
                                label = { Text("Decimals") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    FieldType.NUMBER -> {
                        OutlinedTextField(
                            value = decimalsText,
                            onValueChange = { decimalsText = it.filter(Char::isDigit).take(1) },
                            label = { Text("Decimals (0–6)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    FieldType.RATING -> {
                        OutlinedTextField(
                            value = maxRatingText,
                            onValueChange = { maxRatingText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Max rating (1–10)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    FieldType.DROPDOWN, FieldType.LABELS -> {
                        Text("Options", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            options.forEach { opt ->
                                FilterChip(
                                    selected = true,
                                    onClick = { options = options.filterNot { it.id == opt.id } },
                                    label = { Text(opt.label, maxLines = 1, softWrap = false) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove ${opt.label}",
                                            modifier = Modifier.size(14.dp),
                                        )
                                    },
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = newOptionLabel,
                                onValueChange = { newOptionLabel = it },
                                placeholder = { Text("Add option...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = {
                                    val lbl = newOptionLabel.trim()
                                    if (lbl.isNotEmpty()) {
                                        val nextId = "opt_${optionCounter++}_${lbl.lowercase().filter(Char::isLetterOrDigit).take(6)}"
                                        options = options + FieldOption(id = nextId, label = lbl)
                                        newOptionLabel = ""
                                    }
                                },
                                enabled = newOptionLabel.isNotBlank(),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add option")
                            }
                        }
                    }
                    else -> Unit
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
                            label = { Text(itype.name.lowercase().replaceFirstChar { it.uppercase() }, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Required field", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Optional by default; enforce only when enabled",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = required, onCheckedChange = { required = it })
                }
                Spacer(Modifier.height(2.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val decimals = decimalsText.toIntOrNull() ?: if (type == FieldType.MONEY) 2 else 0
                    val maxRating = (maxRatingText.toIntOrNull() ?: 5).coerceIn(1, 10)
                    onCreate(wsId, name, type, appliesTo, currency, decimals, maxRating, options, required)
                },
                enabled = name.isNotBlank() && (!needsOptions || options.isNotEmpty()),
            ) {
                Text(if (isEditing) "Save" else "Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
