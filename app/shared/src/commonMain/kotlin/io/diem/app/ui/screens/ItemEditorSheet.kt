package io.diem.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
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
import core.diem.lib.model.InputParsing
import core.diem.lib.model.Item
import core.diem.lib.model.ItemId
import core.diem.lib.model.MissedPolicy
import core.diem.lib.model.Recurrence
import core.diem.lib.model.RecurrenceFrequency
import core.diem.lib.model.RecurrencePreset
import core.diem.lib.model.Strength
import core.diem.lib.model.Task
import core.diem.lib.model.TimeSpan
import core.diem.lib.model.Window
import io.diem.app.platform.PlatformBackHandler
import io.diem.app.platform.rememberPlatformFilePicker
import io.diem.app.state.DiemUiState
import io.diem.app.ui.components.DiemDatePickerDialog
import io.diem.app.ui.components.DiemTagChip
import io.diem.app.ui.components.DiemTimePickerDialog
import io.diem.app.ui.components.ItemTypeBadge
import io.diem.app.ui.components.TagActionKind
import io.diem.app.ui.components.TagChipAction
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes

private enum class ActiveDatePicker {
    SPAN_DATE, SAFE_BY, DUE_BY, STARTS_AT
}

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
    val today = state.calendarDate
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
    var estimateText by remember(item.id, task?.estimate) {
        mutableStateOf(InputParsing.formatDurationShort(task?.estimate?.inWholeMinutes ?: 30L))
    }
    var splitEnabled by remember(item.id, task?.minBlock) { mutableStateOf(task?.minBlock != null) }
    var minBlockText by remember(item.id, task?.minBlock) {
        mutableStateOf(task?.minBlock?.inWholeMinutes?.let(InputParsing::formatDurationShort) ?: "15m")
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
    var spanDateText by remember(item.id) {
        mutableStateOf(
            when (val ts = event?.time ?: window?.time) {
                is TimeSpan.AllDay -> ts.startDate.toString()
                is TimeSpan.LocalTimed -> ts.anchorDate.toString()
                is TimeSpan.Timed -> ts.start.toLocalDateTime(tz).date.toString()
                null -> today.toString()
            },
        )
    }
    var spanStartTimeText by remember(item.id) {
        mutableStateOf(
            when (val ts = event?.time ?: window?.time) {
                is TimeSpan.LocalTimed -> InputParsing.formatTime24(ts.startTime)
                is TimeSpan.Timed -> InputParsing.formatTime24(ts.start.toLocalDateTime(tz).time)
                else -> "09:00"
            },
        )
    }
    var spanDurationText by remember(item.id) {
        mutableStateOf(
            when (val ts = event?.time ?: window?.time) {
                is TimeSpan.LocalTimed -> InputParsing.formatDurationShort(ts.duration.inWholeMinutes.coerceAtLeast(15))
                is TimeSpan.Timed -> InputParsing.formatDurationShort(ts.duration.inWholeMinutes.coerceAtLeast(15))
                else -> if (item is Window) "8h" else "1h"
            },
        )
    }

    // Shared recurrence state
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

    // Progressive disclosure UI toggles (mount heavy sections only when needed or already populated)
    var showDeadlines by remember(item.id) {
        mutableStateOf(task?.safeBy != null || task?.dueBy != null)
    }
    var showRecurrenceEditor by remember(item.id) { mutableStateOf(recurrence != null) }
    var showTagsEditor by remember(item.id) { mutableStateOf(item.tags.isNotEmpty()) }
    var showNotesEditor by remember(item.id) { mutableStateOf(item.note.isNotBlank()) }
    var showTreeSection by remember(item.id) {
        mutableStateOf(task?.parentId != null || task?.dependsOn?.isNotEmpty() == true)
    }
    var showAllParents by remember(item.id) { mutableStateOf(false) }
    var showAllDeps by remember(item.id) { mutableStateOf(false) }
    var showLinkComposer by remember(item.id) { mutableStateOf(false) }
    var showCustomFields by remember(item.id) {
        mutableStateOf(
            item.fields.isNotEmpty() || state.customFields.any {
                it.workspaceId == item.workspaceId && item.type in it.appliesTo && it.required
            },
        )
    }
    var activeDatePicker by remember(item.id) { mutableStateOf<ActiveDatePicker?>(null) }
    var showSpanTimePicker by remember(item.id) { mutableStateOf(false) }

    val tasksById = remember(state.items) { state.items.filterIsInstance<Task>().associateBy { it.id } }
    val childrenByParent = remember(tasksById) { TaskTreeRules.childrenMap(tasksById.values) }
    val allItemAttachments = remember(state.attachments, item.id) { state.attachments.filter { it.itemId == item.id } }
    val generalAttachments = remember(allItemAttachments) { allItemAttachments.filter { it.fieldId == null } }
    val wsFields = remember(state.customFields, workspaceId, item.type) {
        state.customFields.filter { it.workspaceId == workspaceId && item.type in it.appliesTo }
    }

    val parsedSafeDate = InputParsing.parseForgivingDate(safeByDateText, today)
    val parsedDueDate = InputParsing.parseForgivingDate(dueByDateText, today)
    val parsedStartsAt = InputParsing.parseForgivingDate(startsAtDateText, today)
    val parsedSpanDate = InputParsing.parseForgivingDate(spanDateText, today) ?: today
    val parsedSpanTime = InputParsing.parseForgivingTime(spanStartTimeText) ?: LocalTime(9, 0)
    val parsedSpanDurationMins = InputParsing.parseForgivingDurationMinutes(spanDurationText) ?: if (item is Window) 480L else 60L

    fun buildUpdatedItem(): Item {
        val cleanedTags = tags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val finalTitle = title.trim().ifEmpty {
            when (item) {
                is Task -> "Untitled Task"
                is Event -> "Untitled Event"
                is Window -> "Untitled Window"
            }
        }
        return when (item) {
            is Task -> {
                val safeInst = parsedSafeDate?.atTime(17, 0)?.toInstant(tz)
                val dueInst = parsedDueDate?.atTime(23, 59)?.toInstant(tz)
                val startInst = parsedStartsAt?.atTime(9, 0)?.toInstant(tz)
                    ?: if (recurrence != null) today.atTime(9, 0).toInstant(tz) else null
                val estMins = InputParsing.parseForgivingDurationMinutes(estimateText)?.coerceAtLeast(5)
                val minBlkMins = if (splitEnabled) {
                    InputParsing.parseForgivingDurationMinutes(minBlockText)?.coerceAtLeast(5)
                } else null
                item.copy(
                    workspaceId = workspaceId,
                    title = finalTitle,
                    note = note,
                    tags = cleanedTags,
                    fields = customFieldsMap,
                    status = status,
                    priority = priority,
                    parentId = parentId,
                    estimate = estMins?.minutes,
                    minBlock = minBlkMins?.minutes,
                    safeBy = safeInst,
                    dueBy = dueInst,
                    startsAt = startInst,
                    recurrence = recurrence,
                    timeZoneId = tz.id,
                )
            }
            is Event -> {
                val newSpan = if (isAllDay) {
                    TimeSpan.AllDay(parsedSpanDate, parsedSpanDate)
                } else {
                    TimeSpan.LocalTimed(parsedSpanDate, parsedSpanTime, parsedSpanDurationMins.coerceAtLeast(15).minutes, tz.id)
                }
                item.copy(
                    workspaceId = workspaceId,
                    title = finalTitle,
                    note = note,
                    tags = cleanedTags,
                    fields = customFieldsMap,
                    time = newSpan,
                    isFree = isFree,
                    recurrence = recurrence,
                )
            }
            is Window -> {
                val newSpan = if (isAllDay) {
                    TimeSpan.AllDay(parsedSpanDate, parsedSpanDate)
                } else {
                    TimeSpan.LocalTimed(parsedSpanDate, parsedSpanTime, parsedSpanDurationMins.coerceAtLeast(15).minutes, tz.id)
                }
                item.copy(
                    workspaceId = workspaceId,
                    title = finalTitle,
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
                val url = InputParsing.normalizeUrl(src.url)
                runCatching { uriHandler.openUri(url) }
                    .onFailure { onAttachmentError("Could not open link: $url") }
            }
            is AttachmentSource.StoredFile -> onOpenStoredAttachment(att)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Google Calendar Web–style slim header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showBackButton) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                }
            }
            ItemTypeBadge(item.type)
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { onDelete(item) },
                modifier = Modifier.testTag("editor_delete_button"),
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete item",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = { onSave(buildUpdatedItem()) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.padding(end = 4.dp).testTag("editor_save_button"),
            ) {
                Text("Save", maxLines = 1, softWrap = false)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Borderless hero "Add title" field inspired by Google Calendar Web
            Column(modifier = Modifier.fillMaxWidth().padding(start = 36.dp, end = 4.dp)) {
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Add title",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                )
                            }
                            inner()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("editor_title_input"),
                )
                HorizontalDivider(
                    thickness = 2.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                )
            }

            // Type-specific primary schedule / status section
            when (item) {
                is Task -> {
                    val isParent = TaskTreeRules.isParent(item.id, childrenByParent)
                    ModalRow(icon = Icons.Rounded.Flag) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isParent) {
                                val computed = TaskTreeRules.effectiveStatus(item.id, tasksById, childrenByParent)
                                val progress = TaskTreeRules.progressOf(item.id, tasksById, childrenByParent)
                                Text(
                                    text = "Parent status: ${computed.name} • ${progress?.label ?: "0/0"} done",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Status.DefaultAvailableStatuses.forEach { st ->
                                        FilterChip(
                                            selected = status == st,
                                            onClick = { status = st },
                                            label = { Text(st.name, maxLines = 1, softWrap = false) },
                                        )
                                    }
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Priority.DefaultAvailablePriorities.forEach { p ->
                                    FilterChip(
                                        selected = priority == p,
                                        onClick = { priority = p },
                                        label = { Text(p.name, maxLines = 1, softWrap = false) },
                                    )
                                }
                            }
                        }
                    }

                    // Estimate & conditional split toggle
                    ModalRow(icon = Icons.Rounded.Schedule) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf("15m", "30m", "45m", "1h", "2h").forEach { preset ->
                                    val presetMins = InputParsing.parseForgivingDurationMinutes(preset)
                                    val curMins = InputParsing.parseForgivingDurationMinutes(estimateText)
                                    FilterChip(
                                        selected = curMins == presetMins,
                                        onClick = { estimateText = preset },
                                        label = { Text(preset, maxLines = 1, softWrap = false) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = estimateText,
                                onValueChange = { estimateText = it },
                                label = { Text("Estimate (e.g. 45m, 1.5h, 90)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Switch(checked = splitEnabled, onCheckedChange = { splitEnabled = it })
                                Text("Split into smaller blocks", style = MaterialTheme.typography.bodyMedium)
                            }
                            AnimatedVisibility(
                                visible = splitEnabled,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                OutlinedTextField(
                                    value = minBlockText,
                                    onValueChange = { minBlockText = it },
                                    label = { Text("Min block length (e.g. 15m, 30m)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // Progressive disclosure Deadlines row
                    ModalRow(icon = Icons.Rounded.CalendarToday) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ExpandableTriggerRow(
                                label = when {
                                    parsedSafeDate != null && parsedDueDate != null -> "Safe $parsedSafeDate • Due $parsedDueDate"
                                    parsedDueDate != null -> "Due $parsedDueDate"
                                    parsedSafeDate != null -> "Safe by $parsedSafeDate"
                                    else -> "Add deadlines"
                                },
                                expanded = showDeadlines,
                                onToggle = { showDeadlines = !showDeadlines },
                            )
                            AnimatedVisibility(
                                visible = showDeadlines,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DateFieldAssistRow(
                                        label = "Safe by",
                                        text = safeByDateText,
                                        parsedDate = parsedSafeDate,
                                        today = today,
                                        onTextChange = { safeByDateText = it },
                                        onOpenPicker = { activeDatePicker = ActiveDatePicker.SAFE_BY },
                                    )
                                    DateFieldAssistRow(
                                        label = "Due by",
                                        text = dueByDateText,
                                        parsedDate = parsedDueDate,
                                        today = today,
                                        onTextChange = { dueByDateText = it },
                                        onOpenPicker = { activeDatePicker = ActiveDatePicker.DUE_BY },
                                    )
                                    if (parsedSafeDate != null && parsedDueDate != null && parsedSafeDate > parsedDueDate) {
                                        Text(
                                            text = "Tip: Safe by is after Due by; it will be aligned to Due by on save.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                is Event, is Window -> {
                    ModalRow(icon = Icons.Rounded.Schedule) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DateFieldAssistRow(
                                label = "Date",
                                text = spanDateText,
                                parsedDate = parsedSpanDate,
                                today = today,
                                onTextChange = { spanDateText = it },
                                onOpenPicker = { activeDatePicker = ActiveDatePicker.SPAN_DATE },
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Switch(checked = isAllDay, onCheckedChange = { isAllDay = it })
                                Text("All-day", style = MaterialTheme.typography.bodyMedium)
                            }
                            AnimatedVisibility(
                                visible = !isAllDay,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        OutlinedButton(onClick = { showSpanTimePicker = true }) {
                                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Start: ${InputParsing.formatTime24(parsedSpanTime)}", maxLines = 1, softWrap = false)
                                        }
                                        listOf("30m", "1h", "2h", "4h", "8h").forEach { d ->
                                            val dMins = InputParsing.parseForgivingDurationMinutes(d)
                                            FilterChip(
                                                selected = parsedSpanDurationMins == dMins,
                                                onClick = { spanDurationText = d },
                                                label = { Text(d, maxLines = 1, softWrap = false) },
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = spanStartTimeText,
                                            onValueChange = { spanStartTimeText = it },
                                            label = { Text("Start time") },
                                            placeholder = { Text("9am, 1430…") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = spanDurationText,
                                            onValueChange = { spanDurationText = it },
                                            label = { Text("Duration") },
                                            placeholder = { Text("1h 30m, 90") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            if (item is Event) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Switch(checked = isFree, onCheckedChange = { isFree = it })
                                    Text("Free (tasks can schedule over this)", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            if (item is Window) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Strength.entries.forEach { s ->
                                        FilterChip(
                                            selected = windowStrength == s,
                                            onClick = { windowStrength = s },
                                            label = {
                                                Text(
                                                    s.name.lowercase().replaceFirstChar { it.uppercase() },
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            },
                                        )
                                    }
                                }
                                OutlinedButton(onClick = { onOpenWindowRuleBuilder(item) }) {
                                    Text("Rule: ${item.rule.summary(state.workspaceNames)}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Progressive disclosure Recurrence row
            ModalRow(icon = Icons.Rounded.Repeat) {
                val anchorDate = parsedSpanDate
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpandableTriggerRow(
                        label = recurrence?.summary(anchorDate) ?: "Does not repeat",
                        expanded = showRecurrenceEditor,
                        onToggle = { showRecurrenceEditor = !showRecurrenceEditor },
                    )
                    AnimatedVisibility(
                        visible = showRecurrenceEditor,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                RecurrencePreset.entries.filter { it != RecurrencePreset.CUSTOM }.forEach { preset ->
                                    val isSelected = when (preset) {
                                        RecurrencePreset.NONE -> recurrence == null
                                        RecurrencePreset.DAILY -> recurrence?.frequency == RecurrenceFrequency.DAILY
                                        RecurrencePreset.EVERY_WEEKDAY -> recurrence?.summary(anchorDate) == "Every weekday"
                                        RecurrencePreset.WEEKLY -> recurrence?.frequency == RecurrenceFrequency.WEEKLY &&
                                            recurrence?.summary(anchorDate) != "Every weekday"
                                        RecurrencePreset.MONTHLY_ON_WEEKDAY -> recurrence?.frequency == RecurrenceFrequency.MONTHLY
                                        RecurrencePreset.ANNUALLY -> recurrence?.frequency == RecurrenceFrequency.YEARLY
                                        RecurrencePreset.CUSTOM -> false
                                    }
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            recurrence = Recurrence.fromPreset(preset, anchorDate, tz.id)
                                            if (item is Task && recurrence != null && startsAtDateText.isBlank()) {
                                                startsAtDateText = today.toString()
                                            }
                                        },
                                        label = {
                                            Text(
                                                preset.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() },
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        },
                                    )
                                }
                            }
                            recurrence?.let { r ->
                                if (item is Task) {
                                    DateFieldAssistRow(
                                        label = "Starts on",
                                        text = startsAtDateText,
                                        parsedDate = parsedStartsAt,
                                        today = today,
                                        onTextChange = { startsAtDateText = it },
                                        onOpenPicker = { activeDatePicker = ActiveDatePicker.STARTS_AT },
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        DeadlineMode.entries.forEach { dm ->
                                            FilterChip(
                                                selected = r.deadlineMode == dm,
                                                onClick = { recurrence = r.copy(deadlineMode = dm) },
                                                label = {
                                                    Text(
                                                        dm.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() },
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                },
                                            )
                                        }
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        MissedPolicy.entries.forEach { mp ->
                                            FilterChip(
                                                selected = r.missedPolicy == mp,
                                                onClick = { recurrence = r.copy(missedPolicy = mp) },
                                                label = {
                                                    Text(
                                                        "Missed: ${mp.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Workspace selector
            ModalRow(icon = Icons.Rounded.FolderOpen) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    state.workspaces.forEach { ws ->
                        FilterChip(
                            selected = workspaceId == ws.id,
                            onClick = { workspaceId = ws.id },
                            leadingIcon = {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(Color(ws.colorHex)))
                            },
                            label = { Text(ws.name, maxLines = 1, softWrap = false) },
                        )
                    }
                }
            }

            // Progressive disclosure Description / Notes
            ModalRow(icon = Icons.Rounded.Notes) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpandableTriggerRow(
                        label = if (note.isBlank()) "Add description" else "Description",
                        expanded = showNotesEditor,
                        onToggle = { showNotesEditor = !showNotesEditor },
                    )
                    AnimatedVisibility(
                        visible = showNotesEditor,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            placeholder = { Text("Add details or links...") },
                            minLines = 3,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Progressive disclosure Tags
            ModalRow(icon = Icons.Rounded.Label) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpandableTriggerRow(
                        label = if (tags.isEmpty()) "Add tags" else "Tags (${tags.size})",
                        expanded = showTagsEditor,
                        onToggle = { showTagsEditor = !showTagsEditor },
                    )
                    AnimatedVisibility(
                        visible = showTagsEditor,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (tags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    tags.sorted().forEach { tag ->
                                        DiemTagChip(
                                            label = tag,
                                            trailingAction = TagChipAction(TagActionKind.Remove, "Remove $tag") {
                                                tags = tags - tag
                                            },
                                        )
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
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
                        }
                    }
                }
            }

            // Task Tree & Dependencies (progressive disclosure)
            if (item is Task) {
                val parentLabel = parentId?.let { tasksById[it]?.title } ?: "None"
                ModalRow(icon = Icons.Rounded.AccountTree) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExpandableTriggerRow(
                            label = if (parentId == null && item.dependsOn.isEmpty()) {
                                "Link parent or dependencies"
                            } else {
                                "Parent: $parentLabel • Blocked by: ${item.dependsOn.size}"
                            },
                            expanded = showTreeSection,
                            onToggle = { showTreeSection = !showTreeSection },
                        )
                        AnimatedVisibility(
                            visible = showTreeSection,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                val parentCandidates = tasksById.values.filter { it.id != item.id }
                                val shownParents = if (showAllParents) parentCandidates else parentCandidates.take(6)
                                Text("Parent Task", style = MaterialTheme.typography.labelLarge)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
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

                                Text("Blocked by", style = MaterialTheme.typography.labelLarge)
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
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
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
                        }
                    }
                }
            }

            // Custom Fields (progressive disclosure, only mounted when workspace defines fields)
            if (wsFields.isNotEmpty()) {
                val filledCount = wsFields.count { !InputParsing.isFieldValueMissing(customFieldsMap[it.id]) }
                val reqCount = wsFields.count { it.required }
                ModalRow(icon = Icons.Rounded.Tune) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpandableTriggerRow(
                            label = buildString {
                                append("Custom fields ($filledCount/${wsFields.size})")
                                if (reqCount > 0) append(" • $reqCount required")
                            },
                            expanded = showCustomFields,
                            onToggle = { showCustomFields = !showCustomFields },
                        )
                        AnimatedVisibility(
                            visible = showCustomFields,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            ItemCustomFieldsSection(
                                itemId = item.id,
                                wsFields = wsFields,
                                customFieldsMap = customFieldsMap,
                                allItemAttachments = allItemAttachments,
                                today = today,
                                onUpdateField = { fieldId, value ->
                                    customFieldsMap = if (value == null) {
                                        customFieldsMap - fieldId
                                    } else {
                                        customFieldsMap + (fieldId to value)
                                    }
                                },
                                onPickFileForField = { fieldId ->
                                    pendingFileFieldId = fieldId
                                    launchFilePicker()
                                },
                                onOpenAttachment = ::openAttachment,
                                onDeleteAttachment = onDeleteAttachment,
                            )
                        }
                    }
                }
            }

            // Attachments
            ModalRow(icon = Icons.Rounded.AttachFile) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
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
                        OutlinedButton(onClick = { showLinkComposer = !showLinkComposer }) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (showLinkComposer) "Hide link" else "Add link", maxLines = 1, softWrap = false)
                        }
                    }
                    generalAttachments.forEach { att ->
                        AttachmentRowCard(
                            attachment = att,
                            onOpen = { openAttachment(att) },
                            onDelete = { onDeleteAttachment(att.id) },
                        )
                    }
                    AnimatedVisibility(
                        visible = showLinkComposer,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = linkName,
                                onValueChange = { linkName = it },
                                placeholder = { Text("Link label (optional)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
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
                                    placeholder = { Text("example.com or https://...") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedButton(
                                    onClick = {
                                        onAddLinkAttachment(item.id, linkName, linkUrl, null)
                                        linkName = ""
                                        linkUrl = ""
                                        showLinkComposer = false
                                    },
                                    enabled = linkUrl.isNotBlank(),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Attach link")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    // Material 3 Pickers
    activeDatePicker?.let { target ->
        val initial = when (target) {
            ActiveDatePicker.SPAN_DATE -> parsedSpanDate
            ActiveDatePicker.SAFE_BY -> parsedSafeDate ?: today
            ActiveDatePicker.DUE_BY -> parsedDueDate ?: today
            ActiveDatePicker.STARTS_AT -> parsedStartsAt ?: today
        }
        DiemDatePickerDialog(
            initialDate = initial,
            onSelect = { picked ->
                when (target) {
                    ActiveDatePicker.SPAN_DATE -> spanDateText = picked.toString()
                    ActiveDatePicker.SAFE_BY -> safeByDateText = picked.toString()
                    ActiveDatePicker.DUE_BY -> dueByDateText = picked.toString()
                    ActiveDatePicker.STARTS_AT -> startsAtDateText = picked.toString()
                }
            },
            onClear = if (target == ActiveDatePicker.SPAN_DATE) null else {
                {
                    when (target) {
                        ActiveDatePicker.SAFE_BY -> safeByDateText = ""
                        ActiveDatePicker.DUE_BY -> dueByDateText = ""
                        ActiveDatePicker.STARTS_AT -> startsAtDateText = ""
                        ActiveDatePicker.SPAN_DATE -> Unit
                    }
                }
            },
            onDismiss = { activeDatePicker = null },
        )
    }

    if (showSpanTimePicker) {
        DiemTimePickerDialog(
            title = "Start time",
            initialTime = parsedSpanTime,
            onSelect = { picked -> spanStartTimeText = InputParsing.formatTime24(picked) },
            onDismiss = { showSpanTimePicker = false },
        )
    }
}

@Composable
private fun ModalRow(
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.width(24.dp).padding(top = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
private fun ExpandableTriggerRow(
    label: String,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (expanded) FontWeight.SemiBold else FontWeight.Normal,
            color = if (expanded) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "Collapse" else "Expand",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DateFieldAssistRow(
    label: String,
    text: String,
    parsedDate: LocalDate?,
    today: LocalDate,
    onTextChange: (String) -> Unit,
    onOpenPicker: () -> Unit,
) {
    val tomorrow = remember(today) { today.plus(1, DateTimeUnit.DAY) }
    val nextWeek = remember(today) { today.plus(7, DateTimeUnit.DAY) }
    val softTip = text.isNotBlank() && parsedDate == null
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedButton(onClick = onOpenPicker) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(parsedDate?.toString() ?: "Pick $label", maxLines = 1, softWrap = false)
            }
            FilterChip(
                selected = parsedDate == today,
                onClick = { onTextChange(today.toString()) },
                label = { Text("Today", maxLines = 1, softWrap = false) },
            )
            FilterChip(
                selected = parsedDate == tomorrow,
                onClick = { onTextChange(tomorrow.toString()) },
                label = { Text("Tomorrow", maxLines = 1, softWrap = false) },
            )
            FilterChip(
                selected = parsedDate == nextWeek,
                onClick = { onTextChange(nextWeek.toString()) },
                label = { Text("+1w", maxLines = 1, softWrap = false) },
            )
            if (text.isNotBlank()) {
                TextButton(onClick = { onTextChange("") }) {
                    Text("Clear", maxLines = 1, softWrap = false)
                }
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            label = { Text(label) },
            placeholder = { Text("today, fri, 12/28, +3d…") },
            supportingText = if (softTip) {
                { Text("Try 'today', 'tomorrow', 'mon', or YYYY-MM-DD") }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
