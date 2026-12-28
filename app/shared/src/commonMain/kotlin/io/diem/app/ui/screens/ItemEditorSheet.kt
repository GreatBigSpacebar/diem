package io.diem.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import core.diem.lib.domain.TaskTreeRules
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.model.Attachment
import core.diem.lib.model.AttachmentSource
import core.diem.lib.model.DeadlineMode
import core.diem.lib.model.Event
import core.diem.lib.model.FieldId
import core.diem.lib.model.FieldType
import core.diem.lib.model.FieldValue
import core.diem.lib.model.Item
import core.diem.lib.model.ItemId
import core.diem.lib.model.MissedPolicy
import core.diem.lib.model.Recurrence
import core.diem.lib.model.RecurrencePreset
import core.diem.lib.model.Strength
import core.diem.lib.model.Task
import core.diem.lib.model.TimeSpan
import core.diem.lib.model.Window
import core.diem.lib.model.validateFieldValue
import io.diem.app.platform.PlatformBackHandler
import io.diem.app.platform.rememberPlatformFilePicker
import io.diem.app.state.DiemUiState
import io.diem.app.ui.components.DiemTagChip
import io.diem.app.ui.components.ItemTypeBadge
import io.diem.app.ui.components.TagActionKind
import io.diem.app.ui.components.TagChipAction
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemEditorPane(
    item: Item?,
    state: DiemUiState,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSave: (Item) -> Unit,
    onDelete: (Item) -> Unit,
    onAddDependency: (dependentId: ItemId, prerequisiteId: ItemId) -> Unit,
    onRemoveDependency: (dependentId: ItemId, prerequisiteId: ItemId) -> Unit,
    onToggleReleaseOnCancel: (dependentId: ItemId, prerequisiteId: ItemId) -> Unit,
    onToggleInheritDeadline: (dependentId: ItemId, prerequisiteId: ItemId) -> Unit,
    onAddLinkAttachment: (itemId: ItemId, name: String, url: String, fieldId: FieldId?) -> Unit,
    onAddStoredFileAttachment: (itemId: ItemId, name: String, bytes: ByteArray, mime: String, fieldId: FieldId?) -> Unit,
    onOpenStoredAttachment: (Attachment) -> Unit,
    onDeleteAttachment: (String) -> Unit,
    onAttachmentError: (String) -> Unit,
    onOpenWindowRuleBuilder: (Window) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (showBackButton && item != null) {
        PlatformBackHandler(onBack = onBack)
    }

    if (item == null) {
        Column(
            modifier = modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Select an item to inspect or edit",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tasks, Events, and Windows open right here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val tz = state.timeZone
    val uriHandler = LocalUriHandler.current
    var pendingFileFieldId by remember(item.id) { mutableStateOf<FieldId?>(null) }
    val launchFilePicker = rememberPlatformFilePicker(
        onResult = { picked ->
            val targetField = pendingFileFieldId
            pendingFileFieldId = null
            if (picked != null) {
                onAddStoredFileAttachment(item.id, picked.name, picked.bytes, picked.mime, targetField)
            }
        },
        onError = { msg ->
            pendingFileFieldId = null
            onAttachmentError(msg)
        },
    )

    var title by remember(item.id, item.title) { mutableStateOf(item.title) }
    var note by remember(item.id, item.note) { mutableStateOf(item.note) }
    var tags by remember(item.id, item.tags) { mutableStateOf(item.tags) }
    var newTagText by remember(item.id) { mutableStateOf("") }
    var customFieldsMap by remember(item.id, item.fields) { mutableStateOf(item.fields) }
    var workspaceId by remember(item.id, item.workspaceId) { mutableStateOf(item.workspaceId) }

    // Task state
    val task = item as? Task
    var status by remember(item.id, task?.status) { mutableStateOf(task?.status ?: Status.Active) }
    var priority by remember(item.id, task?.priority) { mutableStateOf(task?.priority ?: Priority.DEFAULT) }
    var parentId by remember(item.id, task?.parentId) { mutableStateOf(task?.parentId) }
    var showAllParents by remember(item.id) { mutableStateOf(false) }
    var showAllDeps by remember(item.id) { mutableStateOf(false) }
    var estimateText by remember(item.id, task?.estimate) {
        mutableStateOf(task?.estimate?.inWholeMinutes?.toString() ?: "30")
    }
    var minBlockText by remember(item.id, task?.minBlock) {
        mutableStateOf(task?.minBlock?.inWholeMinutes?.toString() ?: "")
    }
    var safeByDateText by remember(item.id, task?.safeBy) {
        mutableStateOf(task?.safeBy?.toLocalDateTime(tz)?.date?.toString().orEmpty())
    }
    var dueByDateText by remember(item.id, task?.dueBy) {
        mutableStateOf(task?.dueBy?.toLocalDateTime(tz)?.date?.toString().orEmpty())
    }
    var startsAtDateText by remember(item.id, task?.startsAt) {
        mutableStateOf(task?.startsAt?.toLocalDateTime(tz)?.date?.toString().orEmpty())
    }

    // Event & Window state
    val event = item as? Event
    val window = item as? Window
    var isFree by remember(item.id, event?.isFree) { mutableStateOf(event?.isFree ?: false) }
    var windowStrength by remember(item.id, window?.strength) { mutableStateOf(window?.strength ?: Strength.REQUIRED) }
    var isAllDay by remember(item.id, event?.time, window?.time) {
        mutableStateOf((event?.time ?: window?.time) is TimeSpan.AllDay)
    }
    val initialDate = remember(item.id) {
        when (val ts = event?.time ?: window?.time) {
            is TimeSpan.AllDay -> ts.startDate.toString()
            is TimeSpan.LocalTimed -> ts.anchorDate.toString()
            is TimeSpan.Timed -> ts.start.toLocalDateTime(tz).date.toString()
            null -> state.calendarDate.toString()
        }
    }
    var spanDateText by remember(item.id) { mutableStateOf(initialDate) }
    var spanStartHour by remember(item.id) {
        mutableStateOf(
            when (val ts = event?.time ?: window?.time) {
                is TimeSpan.LocalTimed -> ts.startTime.hour.toString().padStart(2, '0')
                is TimeSpan.Timed -> ts.start.toLocalDateTime(tz).hour.toString().padStart(2, '0')
                else -> "09"
            },
        )
    }
    var spanDurationHours by remember(item.id) {
        mutableStateOf(
            when (val ts = event?.time ?: window?.time) {
                is TimeSpan.LocalTimed -> ts.duration.inWholeHours.coerceAtLeast(1).toString()
                is TimeSpan.Timed -> ts.duration.inWholeHours.coerceAtLeast(1).toString()
                else -> "1"
            },
        )
    }

    // Recurrence state (shared across Task, Event, Window)
    var recurrence by remember(item.id) {
        mutableStateOf(
            when (item) {
                is Task -> item.recurrence
                is Event -> item.recurrence
                is Window -> item.recurrence
            },
        )
    }

    // Attachments state
    var linkName by remember(item.id) { mutableStateOf("") }
    var linkUrl by remember(item.id) { mutableStateOf("") }

    val tasksById = remember(state.items) { state.items.filterIsInstance<Task>().associateBy { it.id } }
    val childrenByParent = remember(tasksById) { TaskTreeRules.childrenMap(tasksById.values) }
    val allItemAttachments = remember(state.attachments, item.id) { state.attachments.filter { it.itemId == item.id } }
    val generalAttachments = remember(allItemAttachments) { allItemAttachments.filter { it.fieldId == null } }
    val wsFields = remember(state.customFields, workspaceId, item.type) {
        state.customFields.filter { it.workspaceId == workspaceId && item.type in it.appliesTo }
    }

    fun buildUpdatedItem(): Item {
        val cleanedTags = tags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        return when (item) {
            is Task -> {
                val safeInst = safeByDateText.trim().takeIf { it.isNotEmpty() }?.let {
                    runCatching { LocalDate.parse(it).atTime(17, 0).toInstant(tz) }.getOrNull()
                }
                val dueInst = dueByDateText.trim().takeIf { it.isNotEmpty() }?.let {
                    runCatching { LocalDate.parse(it).atTime(23, 59).toInstant(tz) }.getOrNull()
                }
                val startInst = startsAtDateText.trim().takeIf { it.isNotEmpty() }?.let {
                    runCatching { LocalDate.parse(it).atTime(9, 0).toInstant(tz) }.getOrNull()
                }
                item.copy(
                    workspaceId = workspaceId,
                    title = title.trim().ifEmpty { item.title },
                    note = note,
                    tags = cleanedTags,
                    fields = customFieldsMap,
                    status = status,
                    priority = priority,
                    parentId = parentId,
                    estimate = estimateText.toLongOrNull()?.coerceAtLeast(5)?.minutes,
                    minBlock = minBlockText.toLongOrNull()?.takeIf { it >= 5 }?.minutes,
                    safeBy = safeInst,
                    dueBy = dueInst,
                    startsAt = startInst,
                    recurrence = recurrence,
                    timeZoneId = tz.id,
                )
            }
            is Event -> {
                val parsedDate = runCatching { LocalDate.parse(spanDateText.trim()) }.getOrDefault(state.calendarDate)
                val newSpan = if (isAllDay) {
                    TimeSpan.AllDay(parsedDate, parsedDate)
                } else {
                    val hr = spanStartHour.toIntOrNull()?.coerceIn(0, 23) ?: 9
                    val dur = spanDurationHours.toLongOrNull()?.coerceAtLeast(1) ?: 1L
                    TimeSpan.LocalTimed(parsedDate, LocalTime(hr, 0), dur.hours, tz.id)
                }
                item.copy(
                    workspaceId = workspaceId,
                    title = title.trim().ifEmpty { item.title },
                    note = note,
                    tags = cleanedTags,
                    fields = customFieldsMap,
                    time = newSpan,
                    isFree = isFree,
                    recurrence = recurrence,
                )
            }
            is Window -> {
                val parsedDate = runCatching { LocalDate.parse(spanDateText.trim()) }.getOrDefault(state.calendarDate)
                val newSpan = if (isAllDay) {
                    TimeSpan.AllDay(parsedDate, parsedDate)
                } else {
                    val hr = spanStartHour.toIntOrNull()?.coerceIn(0, 23) ?: 9
                    val dur = spanDurationHours.toLongOrNull()?.coerceAtLeast(1) ?: 8L
                    TimeSpan.LocalTimed(parsedDate, LocalTime(hr, 0), dur.hours, tz.id)
                }
                item.copy(
                    workspaceId = workspaceId,
                    title = title.trim().ifEmpty { item.title },
                    note = note,
                    tags = cleanedTags,
                    fields = customFieldsMap,
                    time = newSpan,
                    strength = windowStrength,
                    recurrence = recurrence,
                )
            }
        }
    }

    fun openAttachment(att: Attachment) {
        when (val src = att.source) {
            is AttachmentSource.Link -> {
                runCatching { uriHandler.openUri(src.url) }
                    .onFailure { onAttachmentError("Could not open link: ${src.url}") }
            }
            is AttachmentSource.StoredFile -> onOpenStoredAttachment(att)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showBackButton) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
            ItemTypeBadge(item.type)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { onDelete(item) }, modifier = Modifier.testTag("editor_delete_button")) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete item", tint = MaterialTheme.colorScheme.error)
            }
            Button(onClick = { onSave(buildUpdatedItem()) }, modifier = Modifier.testTag("editor_save_button")) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save", maxLines = 1, softWrap = false)
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("editor_title_input"),
        )

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Notes") },
            minLines = 3,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        // Workspace selector
        Text("Workspace", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            state.workspaces.forEach { ws ->
                FilterChip(
                    selected = workspaceId == ws.id,
                    onClick = { workspaceId = ws.id },
                    label = { Text(ws.name, maxLines = 1, softWrap = false) },
                )
            }
        }

        // Tags
        Text("Tags", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            tags.sorted().forEach { tag ->
                DiemTagChip(
                    label = tag,
                    trailingAction = TagChipAction(TagActionKind.Remove, "Remove $tag") { tags = tags - tag },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newTagText,
                onValueChange = { newTagText = it },
                placeholder = { Text("Add tag...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    val t = newTagText.trim().lowercase().removePrefix("#")
                    if (t.isNotEmpty()) tags = tags + t
                    newTagText = ""
                },
                enabled = newTagText.isNotBlank(),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add tag")
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Type-specific fields
        when (item) {
            is Task -> {
                val isParent = TaskTreeRules.isParent(item.id, childrenByParent)
                if (isParent) {
                    val computed = TaskTreeRules.effectiveStatus(item.id, tasksById, childrenByParent)
                    val progress = TaskTreeRules.progressOf(item.id, tasksById, childrenByParent)
                    Text(
                        text = "Parent status (computed): ${computed.name} • Progress: ${progress?.label ?: "0/0"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                } else {
                    Text("Status", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Status.DefaultAvailableStatuses.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.name, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }

                Text("Priority", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Priority.DefaultAvailablePriorities.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.name, maxLines = 1, softWrap = false) },
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = estimateText,
                        onValueChange = { estimateText = it.filter(Char::isDigit) },
                        label = { Text("Estimate (min)", maxLines = 1, softWrap = false) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = minBlockText,
                        onValueChange = { minBlockText = it.filter(Char::isDigit) },
                        label = { Text("Min block (min)", maxLines = 1, softWrap = false) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = safeByDateText,
                        onValueChange = { safeByDateText = it },
                        label = { Text("Safe by", maxLines = 1, softWrap = false) },
                        placeholder = { Text("YYYY-MM-DD", maxLines = 1, softWrap = false) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = dueByDateText,
                        onValueChange = { dueByDateText = it },
                        label = { Text("Due by", maxLines = 1, softWrap = false) },
                        placeholder = { Text("YYYY-MM-DD", maxLines = 1, softWrap = false) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                OutlinedTextField(
                    value = startsAtDateText,
                    onValueChange = { startsAtDateText = it },
                    label = { Text("Starts at (YYYY-MM-DD, req. if repeating)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Parent task selector (untruncated with expand toggle)
                val parentCandidates = tasksById.values.filter { it.id != item.id }
                val shownParents = if (showAllParents) parentCandidates else parentCandidates.take(6)
                Text("Parent Task", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = parentId == null,
                        onClick = { parentId = null },
                        label = { Text("None", maxLines = 1, softWrap = false) },
                    )
                    shownParents.forEach { candidate ->
                        FilterChip(
                            selected = parentId == candidate.id,
                            onClick = { parentId = candidate.id },
                            label = { Text(candidate.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                    if (parentCandidates.size > 6) {
                        FilterChip(
                            selected = false,
                            onClick = { showAllParents = !showAllParents },
                            label = {
                                Text(
                                    if (showAllParents) "Show less" else "+${parentCandidates.size - 6} more",
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                    }
                }

                // Dependencies section
                Text("Dependencies (Blocked by)", style = MaterialTheme.typography.labelLarge)
                item.dependsOn.forEach { dep ->
                    val preTitle = tasksById[dep.taskId]?.title ?: dep.taskId
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(preTitle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onRemoveDependency(item.id, dep.taskId) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove dependency", modifier = Modifier.size(18.dp))
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = dep.releaseOnCancel,
                                        onCheckedChange = { onToggleReleaseOnCancel(item.id, dep.taskId) },
                                    )
                                    Text("Release on cancel", style = MaterialTheme.typography.bodySmall, maxLines = 1, softWrap = false)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = dep.inheritDeadline,
                                        onCheckedChange = { onToggleInheritDeadline(item.id, dep.taskId) },
                                    )
                                    Text("Inherit deadline", style = MaterialTheme.typography.bodySmall, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
                val otherTasks = tasksById.values.filter { c -> c.id != item.id && item.dependsOn.none { it.taskId == c.id } }
                val shownDeps = if (showAllDeps) otherTasks else otherTasks.take(6)
                if (otherTasks.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        shownDeps.forEach { candidate ->
                            OutlinedButton(onClick = { onAddDependency(item.id, candidate.id) }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(candidate.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (otherTasks.size > 6) {
                            OutlinedButton(onClick = { showAllDeps = !showAllDeps }) {
                                Text(
                                    if (showAllDeps) "Show less" else "+${otherTasks.size - 6} more",
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            is Event, is Window -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(checked = isAllDay, onCheckedChange = { isAllDay = it })
                    Text("All-day", style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedTextField(
                    value = spanDateText,
                    onValueChange = { spanDateText = it },
                    label = { Text("Date (YYYY-MM-DD)", maxLines = 1, softWrap = false) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!isAllDay) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = spanStartHour,
                            onValueChange = { spanStartHour = it.filter(Char::isDigit) },
                            label = { Text("Hour (0–23)", maxLines = 1, softWrap = false) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = spanDurationHours,
                            onValueChange = { spanDurationHours = it.filter(Char::isDigit) },
                            label = { Text("Hours", maxLines = 1, softWrap = false) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (item is Event) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(checked = isFree, onCheckedChange = { isFree = it })
                        Text("Free (tasks may be scheduled over this event)", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (item is Window) {
                    Text("Window Strength", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Strength.entries.forEach { s ->
                            FilterChip(
                                selected = windowStrength == s,
                                onClick = { windowStrength = s },
                                label = { Text(s.name.lowercase().replaceFirstChar { it.uppercase() }, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    OutlinedButton(onClick = { onOpenWindowRuleBuilder(item) }) {
                        Text("Rule: ${item.rule.summary(state.workspaceNames)}")
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Recurrence Editor (shared across Task, Event, Window)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Repetition", style = MaterialTheme.typography.labelLarge)
        }
        val anchorDate = runCatching { LocalDate.parse(spanDateText.trim()) }.getOrDefault(state.calendarDate)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RecurrencePreset.entries.filter { it != RecurrencePreset.CUSTOM }.forEach { preset ->
                val isSelected = when (preset) {
                    RecurrencePreset.NONE -> recurrence == null
                    RecurrencePreset.DAILY -> recurrence?.frequency == core.diem.lib.model.RecurrenceFrequency.DAILY
                    RecurrencePreset.EVERY_WEEKDAY -> recurrence?.summary(anchorDate) == "Every weekday"
                    RecurrencePreset.WEEKLY -> recurrence?.frequency == core.diem.lib.model.RecurrenceFrequency.WEEKLY &&
                        recurrence?.summary(anchorDate) != "Every weekday"
                    RecurrencePreset.MONTHLY_ON_WEEKDAY -> recurrence?.frequency == core.diem.lib.model.RecurrenceFrequency.MONTHLY
                    RecurrencePreset.ANNUALLY -> recurrence?.frequency == core.diem.lib.model.RecurrenceFrequency.YEARLY
                    RecurrencePreset.CUSTOM -> false
                }
                FilterChip(
                    selected = isSelected,
                    onClick = { recurrence = Recurrence.fromPreset(preset, anchorDate, tz.id) },
                    label = { Text(preset.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }, maxLines = 1, softWrap = false) },
                )
            }
        }
        recurrence?.let { r ->
            if (item is Task) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DeadlineMode.entries.forEach { dm ->
                        FilterChip(
                            selected = r.deadlineMode == dm,
                            onClick = { recurrence = r.copy(deadlineMode = dm) },
                            label = { Text(dm.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MissedPolicy.entries.forEach { mp ->
                        FilterChip(
                            selected = r.missedPolicy == mp,
                            onClick = { recurrence = r.copy(missedPolicy = mp) },
                            label = { Text("Missed: ${mp.name.lowercase().replaceFirstChar { it.uppercase() }}", maxLines = 1, softWrap = false) },
                        )
                    }
                }
            }
            Text(
                text = "Summary: ${r.summary(anchorDate)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Custom Fields (all 14 types)
        if (wsFields.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Custom Fields", style = MaterialTheme.typography.labelLarge)
            wsFields.forEach { def ->
                val current = customFieldsMap[def.id]
                when (def.type) {
                    FieldType.CHECKBOX -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = (current as? FieldValue.Bool)?.value == true,
                                onCheckedChange = { customFieldsMap = customFieldsMap + (def.id to FieldValue.Bool(it)) },
                            )
                            Text(def.name)
                        }
                    }
                    FieldType.NUMBER, FieldType.MONEY, FieldType.RATING, FieldType.PROGRESS -> {
                        var text by remember(item.id, def.id) {
                            mutableStateOf((current as? FieldValue.Number)?.scaledValue?.toString().orEmpty())
                        }
                        val err = current?.let { validateFieldValue(def, it) }
                        val hint = when (def.type) {
                            FieldType.MONEY -> "${def.currency} (scaled by 10^${def.decimals})"
                            FieldType.RATING -> "0–${def.maxRating}"
                            FieldType.PROGRESS -> "0–100%"
                            else -> if (def.decimals > 0) "scaled by 10^${def.decimals}" else "whole number"
                        }
                        OutlinedTextField(
                            value = text,
                            onValueChange = { raw ->
                                text = raw.filter { it.isDigit() || it == '-' }
                                if (text.isBlank()) {
                                    customFieldsMap = customFieldsMap - def.id
                                } else {
                                    text.toLongOrNull()?.let { n ->
                                        customFieldsMap = customFieldsMap + (def.id to FieldValue.Number(n))
                                    }
                                }
                            },
                            label = { Text("${def.name} ($hint)") },
                            isError = err != null,
                            supportingText = err?.let { { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    FieldType.DATE -> {
                        val existingDate = current as? FieldValue.Date
                        var dateText by remember(item.id, def.id) {
                            mutableStateOf(existingDate?.date?.toString().orEmpty())
                        }
                        var timeText by remember(item.id, def.id) {
                            mutableStateOf(
                                existingDate?.time?.let {
                                    "${it.hour.toString().padStart(2, '0')}:${it.minute.toString().padStart(2, '0')}"
                                }.orEmpty(),
                            )
                        }
                        val parseError = dateText.isNotBlank() && runCatching { LocalDate.parse(dateText.trim()) }.isFailure
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(def.name, style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = dateText,
                                    onValueChange = { raw ->
                                        dateText = raw
                                        if (raw.isBlank()) {
                                            customFieldsMap = customFieldsMap - def.id
                                        } else {
                                            runCatching { LocalDate.parse(raw.trim()) }.getOrNull()?.let { ld ->
                                                val lt = runCatching { LocalTime.parse(timeText.trim()) }.getOrNull()
                                                customFieldsMap = customFieldsMap + (def.id to FieldValue.Date(ld, lt))
                                            }
                                        }
                                    },
                                    label = { Text("Date", maxLines = 1, softWrap = false) },
                                    placeholder = { Text("YYYY-MM-DD", maxLines = 1, softWrap = false) },
                                    isError = parseError,
                                    singleLine = true,
                                    modifier = Modifier.weight(1.3f),
                                )
                                OutlinedTextField(
                                    value = timeText,
                                    onValueChange = { raw ->
                                        timeText = raw
                                        val ld = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
                                        if (ld != null) {
                                            val lt = runCatching { LocalTime.parse(raw.trim()) }.getOrNull()
                                            customFieldsMap = customFieldsMap + (def.id to FieldValue.Date(ld, lt))
                                        }
                                    },
                                    label = { Text("Time (opt.)", maxLines = 1, softWrap = false) },
                                    placeholder = { Text("HH:mm", maxLines = 1, softWrap = false) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    FieldType.DROPDOWN -> {
                        val selectedOpt = (current as? FieldValue.SingleOption)?.optionId
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(def.name, style = MaterialTheme.typography.bodyMedium)
                            if (def.options.isEmpty()) {
                                Text(
                                    "No options configured. Edit this field in Settings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    def.options.forEach { opt ->
                                        FilterChip(
                                            selected = selectedOpt == opt.id,
                                            onClick = {
                                                val next = if (selectedOpt == opt.id) null else opt.id
                                                customFieldsMap = if (next == null) {
                                                    customFieldsMap - def.id
                                                } else {
                                                    customFieldsMap + (def.id to FieldValue.SingleOption(next))
                                                }
                                            },
                                            label = { Text(opt.label, maxLines = 1, softWrap = false) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    FieldType.LABELS -> {
                        val selectedSet = (current as? FieldValue.MultiOption)?.optionIds.orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(def.name, style = MaterialTheme.typography.bodyMedium)
                            if (def.options.isEmpty()) {
                                Text(
                                    "No label options configured. Edit this field in Settings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    def.options.forEach { opt ->
                                        val active = opt.id in selectedSet
                                        FilterChip(
                                            selected = active,
                                            onClick = {
                                                val next = if (active) selectedSet - opt.id else selectedSet + opt.id
                                                customFieldsMap = if (next.isEmpty()) {
                                                    customFieldsMap - def.id
                                                } else {
                                                    customFieldsMap + (def.id to FieldValue.MultiOption(next))
                                                }
                                            },
                                            label = { Text(opt.label, maxLines = 1, softWrap = false) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    FieldType.FILES -> {
                        val fieldAttachments = allItemAttachments.filter { it.fieldId == def.id }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${def.name} (${fieldAttachments.size})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedButton(
                                    onClick = {
                                        pendingFileFieldId = def.id
                                        launchFilePicker()
                                    },
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Attach file", maxLines = 1, softWrap = false)
                                }
                            }
                            fieldAttachments.forEach { att ->
                                AttachmentRowCard(
                                    attachment = att,
                                    onOpen = { openAttachment(att) },
                                    onDelete = { onDeleteAttachment(att.id) },
                                )
                            }
                        }
                    }
                    FieldType.TEXT, FieldType.LONG_TEXT, FieldType.WEBSITE, FieldType.EMAIL, FieldType.PHONE -> {
                        var text by remember(item.id, def.id) {
                            mutableStateOf((current as? FieldValue.Text)?.value.orEmpty())
                        }
                        val err = current?.let { validateFieldValue(def, it) }
                        OutlinedTextField(
                            value = text,
                            onValueChange = { raw ->
                                text = raw
                                customFieldsMap = if (raw.isEmpty()) {
                                    customFieldsMap - def.id
                                } else {
                                    customFieldsMap + (def.id to FieldValue.Text(raw))
                                }
                            },
                            label = { Text(def.name) },
                            isError = err != null,
                            supportingText = err?.let { { Text(it) } },
                            singleLine = def.type != FieldType.LONG_TEXT,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // General Attachments
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = "Attachments (${generalAttachments.size})",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    pendingFileFieldId = null
                    launchFilePicker()
                },
                modifier = Modifier.testTag("editor_attach_file_button"),
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add file", maxLines = 1, softWrap = false)
            }
        }
        generalAttachments.forEach { att ->
            AttachmentRowCard(
                attachment = att,
                onOpen = { openAttachment(att) },
                onDelete = { onDeleteAttachment(att.id) },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = linkName,
                onValueChange = { linkName = it },
                placeholder = { Text("Link label (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = linkUrl,
                    onValueChange = { linkUrl = it },
                    placeholder = { Text("https://...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = {
                        onAddLinkAttachment(item.id, linkName, linkUrl, null)
                        linkName = ""
                        linkUrl = ""
                    },
                    enabled = linkUrl.isNotBlank(),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Attach link")
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun AttachmentRowCard(
    attachment: Attachment,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (attachment.source is AttachmentSource.Link) Icons.Rounded.Link else Icons.Rounded.AttachFile,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val detail = when (val src = attachment.source) {
                    is AttachmentSource.Link -> src.url
                    is AttachmentSource.StoredFile -> "${(src.size / 1024L).coerceAtLeast(1L)} KB • ${src.mime}"
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onOpen) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open attachment", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove attachment", modifier = Modifier.size(18.dp))
            }
        }
    }
}
