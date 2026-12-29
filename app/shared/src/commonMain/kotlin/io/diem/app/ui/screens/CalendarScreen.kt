package io.diem.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.unit.sp
import core.diem.lib.domain.CalendarProjection
import core.diem.lib.domain.ExpandedEventInstance
import core.diem.lib.domain.ExpandedWindowInstance
import core.diem.lib.domain.ProblemKind
import core.diem.lib.domain.ScheduleOutput
import core.diem.lib.model.Block
import core.diem.lib.model.Item
import core.diem.lib.model.ItemId
import core.diem.lib.model.RecurrenceExpander
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.Strength
import core.diem.lib.model.Task
import core.diem.lib.model.WorkspaceId
import io.diem.app.state.DiemUiState
import io.diem.app.theme.LocalDiemTokens
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

private val HOUR_HEIGHT = 52.dp

private sealed interface DayTimedEntry {
    val start: Instant
    val end: Instant

    data class EventEntry(val instance: ExpandedEventInstance) : DayTimedEntry {
        override val start: Instant get() = instance.start
        override val end: Instant get() = instance.end
    }

    data class BlockEntry(val block: Block) : DayTimedEntry {
        override val start: Instant get() = block.start
        override val end: Instant get() = block.end
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    state: DiemUiState,
    workspaceFilter: WorkspaceId?,
    onShiftDays: (Int) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onSetWeekMode: (Boolean) -> Unit,
    onTogglePreset: (String) -> Unit,
    onNewPreset: () -> Unit,
    onRequestSchedule: () -> Unit,
    onAcceptPreview: () -> Unit,
    onDiscardPreview: () -> Unit,
    onUndoSchedule: () -> Unit,
    onSelectItem: (ItemId, LocalDate?) -> Unit,
    onCreateTask: (wsId: WorkspaceId, title: String, pinStart: Instant?, estimateMin: Int) -> Unit,
    onCreateEvent: (wsId: WorkspaceId, title: String, isFree: Boolean, date: LocalDate, time: LocalTime, durationMin: Int, isAllDay: Boolean) -> Unit,
    onCreateWindow: (wsId: WorkspaceId, title: String, strength: Strength, anchorDate: LocalDate, startTime: LocalTime, durationMin: Int, repeating: Boolean) -> Unit,
    onCreatePinnedBlock: (taskId: ItemId, start: Instant, durationMin: Int) -> Unit,
    onUpdateBlock: (blockId: String, start: Instant, durationMin: Int, pinned: Boolean) -> Unit,
    onDeleteBlock: (blockId: String) -> Unit,
    onDeleteItem: (Item) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tz = state.timeZone
    val nowInstant = remember(state.calendarDate, state.items.size) { Clock.System.now() }
    val nowLocal = remember(nowInstant, tz) { nowInstant.toLocalDateTime(tz) }

    val visibleDates = remember(state.calendarDate, state.calendarWeekMode) {
        if (state.calendarWeekMode) {
            val mondayOffset = state.calendarDate.dayOfWeek.ordinal
            val monday = state.calendarDate.plus(-mondayOffset, DateTimeUnit.DAY)
            (0..6).map { monday.plus(it, DateTimeUnit.DAY) }
        } else {
            listOf(state.calendarDate)
        }
    }

    val displaySchedule = remember(
        state.previewSchedule, state.items, state.blocks, state.presets,
        state.recurrenceExceptions, state.occurrenceStates, state.settings, state.calendarDate,
    ) {
        state.previewSchedule ?: state.computeScheduleSnapshot()
    }

    // Project ALL events & windows directly for the visible date range (fixes missing recurrence outside horizon & overnight tails)
    val projection = remember(state.items, state.recurrenceExceptions, visibleDates, tz, workspaceFilter) {
        CalendarProjection.project(
            items = state.items,
            exceptions = state.recurrenceExceptions,
            rangeStart = visibleDates.first(),
            rangeEndInclusive = visibleDates.last(),
            timeZone = tz,
            workspaceFilter = workspaceFilter,
        )
    }

    val blocksToRender = remember(state.previewSchedule, state.blocks, workspaceFilter, state.items) {
        val raw = state.previewSchedule?.proposedBlocks ?: state.blocks
        val tasksById = state.items.filterIsInstance<Task>().associateBy { it.id }
        raw.filter { b ->
            val t = tasksById[b.taskId]
            workspaceFilter == null || t?.workspaceId == workspaceFilter
        }
    }

    val tasksList = remember(state.items, workspaceFilter) {
        state.items.filterIsInstance<Task>().filter { workspaceFilter == null || it.workspaceId == workspaceFilter }
    }
    val allTasksById = remember(state.items) { state.items.filterIsInstance<Task>().associateBy { it.id } }

    var showMobilePresetsDialog by remember { mutableStateOf(false) }
    var createSlot by remember { mutableStateOf<Pair<LocalDate, LocalTime>?>(null) }
    var selectedBlock by remember { mutableStateOf<Block?>(null) }

    val defaultWorkspaceId = workspaceFilter ?: state.workspaces.firstOrNull()?.id ?: "ws_personal"

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val showSidebar = maxWidth >= 820.dp
        val isCompact = maxWidth < 600.dp
        val gutterWidth = if (isCompact) 46.dp else 56.dp
        val monthTitle = remember(visibleDates) {
            val first = visibleDates.first()
            "${first.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${first.year}"
        }

        Row(modifier = Modifier.fillMaxSize()) {
            if (showSidebar) {
                CalendarSidebar(
                    selectedDate = state.calendarDate,
                    presets = state.presets,
                    schedule = displaySchedule,
                    outOfDate = state.scheduleOutOfDate,
                    onSelectDate = onSelectDate,
                    onTogglePreset = onTogglePreset,
                    onNewPreset = onNewPreset,
                    onRequestSchedule = onRequestSchedule,
                    onNewItem = { createSlot = state.calendarDate to LocalTime(9, 0) },
                    modifier = Modifier.width(248.dp).fillMaxHeight(),
                )
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // Header toolbar: two clean rows on compact phones so labels never wrap vertically
                if (isCompact) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { onShiftDays(if (state.calendarWeekMode) -7 else -1) }) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous")
                            }
                            Text(
                                text = monthTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                            )
                            IconButton(onClick = { onShiftDays(if (state.calendarWeekMode) 7 else 1) }) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next")
                            }
                            OutlinedButton(onClick = { onSelectDate(nowLocal.date) }) {
                                Text("Today", maxLines = 1, softWrap = false)
                            }
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = !state.calendarWeekMode,
                                onClick = { onSetWeekMode(false) },
                                label = { Text("Day", maxLines = 1, softWrap = false) },
                            )
                            FilterChip(
                                selected = state.calendarWeekMode,
                                onClick = { onSetWeekMode(true) },
                                label = { Text("Week", maxLines = 1, softWrap = false) },
                            )
                            OutlinedButton(onClick = { showMobilePresetsDialog = true }) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                val notes = displaySchedule.problems.size
                                Text(
                                    text = if (notes > 0) "Presets ($notes)" else "Presets",
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Button(
                                onClick = onRequestSchedule,
                                modifier = Modifier.testTag("calendar_schedule_button"),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (state.scheduleOutOfDate) "Reschedule*" else "Schedule", maxLines = 1, softWrap = false)
                            }
                            if (state.lastUndoBlocks != null) {
                                IconButton(onClick = onUndoSchedule) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo schedule")
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(onClick = { onShiftDays(if (state.calendarWeekMode) -7 else -1) }) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous")
                        }
                        OutlinedButton(onClick = { onSelectDate(nowLocal.date) }) {
                            Text("Today", maxLines = 1, softWrap = false)
                        }
                        IconButton(onClick = { onShiftDays(if (state.calendarWeekMode) 7 else 1) }) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next")
                        }
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = !state.calendarWeekMode,
                            onClick = { onSetWeekMode(false) },
                            label = { Text("Day", maxLines = 1, softWrap = false) },
                        )
                        FilterChip(
                            selected = state.calendarWeekMode,
                            onClick = { onSetWeekMode(true) },
                            label = { Text("Week", maxLines = 1, softWrap = false) },
                        )
                        if (!showSidebar) {
                            OutlinedButton(onClick = { showMobilePresetsDialog = true }) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Presets", maxLines = 1, softWrap = false)
                            }
                            Button(
                                onClick = onRequestSchedule,
                                modifier = Modifier.testTag("calendar_schedule_button"),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Schedule", maxLines = 1, softWrap = false)
                            }
                        }
                        if (state.lastUndoBlocks != null) {
                            IconButton(onClick = onUndoSchedule) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo schedule")
                            }
                        }
                    }
                }

                // Preview / out-of-date banner
                if (state.previewSchedule != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        FlowRow(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Preview: ${state.previewSchedule.proposedBlocks.size} blocks, ${state.previewSchedule.problems.size} note(s)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onDiscardPreview) {
                                    Text("Discard", maxLines = 1, softWrap = false)
                                }
                                Button(onClick = onAcceptPreview, modifier = Modifier.testTag("preview_accept_button")) {
                                    Text("Accept", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                } else if (state.scheduleOutOfDate) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Schedule is out of date",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(onClick = onRequestSchedule) {
                                Text("Preview", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                // Shared horizontal scroll on compact Week mode so 7 columns stay readable
                val useHorizScroll = isCompact && state.calendarWeekMode
                val dayColWidth = if (useHorizScroll) 108.dp else 0.dp
                val hScrollState = rememberScrollState()
                val allDayEvents = projection.events.filter { it.isAllDay }
                val mono = LocalDiemTokens.current.monoFont
                val gridScroll = rememberScrollState(initial = 400) // Start near 07:00

                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.width(gutterWidth))
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .then(if (useHorizScroll) Modifier.horizontalScroll(hScrollState) else Modifier)
                            .padding(end = 8.dp),
                    ) {
                        visibleDates.forEach { d ->
                            val isSelected = d == state.calendarDate
                            val isToday = d == nowLocal.date
                            val colMod = if (useHorizScroll) Modifier.width(dayColWidth) else Modifier.weight(1f)
                            Column(
                                modifier = colMod
                                    .clickable { onSelectDate(d) }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = d.dayOfWeek.name.take(3),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isToday || isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                                else -> Color.Transparent
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = d.day.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onBackground
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }

                // All-day row (multi-day & single all-day events)
                if (allDayEvents.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Spacer(Modifier.width(gutterWidth))
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .then(if (useHorizScroll) Modifier.horizontalScroll(hScrollState) else Modifier)
                                .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            visibleDates.forEach { d ->
                                val colMod = if (useHorizScroll) Modifier.width(dayColWidth) else Modifier.weight(1f)
                                Column(modifier = colMod, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    val (dayStart, dayEnd) = CalendarProjection.dayBounds(d, tz)
                                    allDayEvents.filter { it.start < dayEnd && it.end > dayStart }.forEach { ei ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(4.dp),
                                            onClick = { onSelectItem(ei.event.id, ei.originalDate) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = ei.event.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Scrollable 24-hour time grid (handles midnight-spanning items, overlap lanes, & tap-to-create slots)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(gridScroll),
                ) {
                    Column(modifier = Modifier.width(gutterWidth)) {
                        for (h in 0..23) {
                            Box(
                                modifier = Modifier.height(HOUR_HEIGHT).fillMaxWidth().padding(end = 6.dp),
                                contentAlignment = Alignment.TopEnd,
                            ) {
                                Text(
                                    text = "${h.toString().padStart(2, '0')}:00",
                                    fontFamily = mono,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .then(if (useHorizScroll) Modifier.horizontalScroll(hScrollState) else Modifier)
                            .padding(end = 8.dp),
                    ) {
                        visibleDates.forEach { d ->
                            val (dayStart, dayEnd) = CalendarProjection.dayBounds(d, tz)
                            val colMod = if (useHorizScroll) Modifier.width(dayColWidth) else Modifier.weight(1f)
                            val nowMinutes = if (d == nowLocal.date) nowLocal.hour * 60 + nowLocal.minute else null
                            DayGridColumn(
                                date = d,
                                dayStart = dayStart,
                                dayEnd = dayEnd,
                                nowMinutes = nowMinutes,
                                windows = projection.windows.filter { it.start < dayEnd && it.end > dayStart },
                                events = projection.events.filter { !it.isAllDay && it.start < dayEnd && it.end > dayStart },
                                blocks = blocksToRender.filter { it.start < dayEnd && it.end > dayStart },
                                atRiskIds = displaySchedule.atRiskTaskIds,
                                tasksById = allTasksById,
                                onTapEmptySlot = { date, hour ->
                                    onSelectDate(date)
                                    createSlot = date to LocalTime(hour, 0)
                                },
                                onSelectWindow = { wi -> onSelectItem(wi.window.id, wi.originalDate) },
                                onSelectEvent = { ei -> onSelectItem(ei.event.id, ei.originalDate) },
                                onSelectBlock = { blk -> selectedBlock = blk },
                                modifier = colMod
                                    .height(HOUR_HEIGHT * 24)
                                    .border(width = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant),
                            )
                        }
                    }
                }
            }
        }

        // Primary FAB for creating Task / Event / Window / Pinned Block directly from the Calendar
        FloatingActionButton(
            onClick = { createSlot = state.calendarDate to LocalTime(nowLocal.hour.coerceIn(7, 20), 0) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("calendar_add_fab"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add to calendar")
        }

        if (showMobilePresetsDialog) {
            AlertDialog(
                onDismissRequest = { showMobilePresetsDialog = false },
                title = { Text("Presets & Schedule Notes") },
                text = {
                    CalendarSidebar(
                        selectedDate = state.calendarDate,
                        presets = state.presets,
                        schedule = displaySchedule,
                        outOfDate = state.scheduleOutOfDate,
                        onSelectDate = {
                            onSelectDate(it)
                            showMobilePresetsDialog = false
                        },
                        onTogglePreset = onTogglePreset,
                        onNewPreset = {
                            showMobilePresetsDialog = false
                            onNewPreset()
                        },
                        onRequestSchedule = {
                            showMobilePresetsDialog = false
                            onRequestSchedule()
                        },
                        onNewItem = {
                            showMobilePresetsDialog = false
                            createSlot = state.calendarDate to LocalTime(9, 0)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showMobilePresetsDialog = false }) { Text("Done") }
                },
            )
        }

        createSlot?.let { (slotDate, slotTime) ->
            CalendarCreateDialog(
                initialDate = slotDate,
                initialTime = slotTime,
                workspaces = state.workspaces,
                defaultWorkspaceId = defaultWorkspaceId,
                tasks = tasksList,
                timeZone = tz,
                onCreateEvent = onCreateEvent,
                onCreateTask = onCreateTask,
                onCreateWindow = onCreateWindow,
                onCreatePinnedBlock = onCreatePinnedBlock,
                onDismiss = { createSlot = null },
            )
        }

        selectedBlock?.let { blk ->
            CalendarBlockActionDialog(
                block = blk,
                task = allTasksById[blk.taskId],
                timeZone = tz,
                onEditTask = { id -> onSelectItem(id, null) },
                onUpdateBlock = onUpdateBlock,
                onDeleteBlock = onDeleteBlock,
                onDeleteTask = onDeleteItem,
                onDismiss = { selectedBlock = null },
            )
        }
    }
}

@Composable
private fun DayGridColumn(
    date: LocalDate,
    dayStart: Instant,
    dayEnd: Instant,
    nowMinutes: Int?,
    windows: List<ExpandedWindowInstance>,
    events: List<ExpandedEventInstance>,
    blocks: List<Block>,
    atRiskIds: Set<ItemId>,
    tasksById: Map<ItemId, Task>,
    onTapEmptySlot: (LocalDate, Int) -> Unit,
    onSelectWindow: (ExpandedWindowInstance) -> Unit,
    onSelectEvent: (ExpandedEventInstance) -> Unit,
    onSelectBlock: (Block) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val columnWidth = maxWidth

        // Interactive empty hour slots (tap any hour to create a Task/Event/Window or pin a block)
        for (h in 0..23) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = HOUR_HEIGHT * h)
                    .height(HOUR_HEIGHT)
                    .clickable { onTapEmptySlot(date, h) },
            ) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }

        // Background Window bands (midnight-safe clipping)
        windows.forEach { wi ->
            val slice = CalendarProjection.clipToDay(wi.start, wi.end, dayStart, dayEnd, minDurationMinutes = 15L)
                ?: return@forEach
            val topDp = HOUR_HEIGHT * (slice.startMinutes / 60f)
            val heightDp = HOUR_HEIGHT * (slice.durationMinutes / 60f)
            val tint = if (wi.window.strength == Strength.REQUIRED) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f)
            }
            val label = buildString {
                if (slice.continuesFromPrevDay) append("↑ ")
                append(wi.window.title)
                if (slice.continuesToNextDay) append(" ↓")
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = topDp)
                    .height(heightDp)
                    .background(tint)
                    .border(
                        width = 0.5.dp,
                        color = if (wi.window.strength == Strength.REQUIRED) {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                        },
                    )
                    .clickable { onSelectWindow(wi) }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Timed Events + Task Blocks laid out side-by-side when overlapping
        val entries = remember(events, blocks) {
            events.map { DayTimedEntry.EventEntry(it) } + blocks.map { DayTimedEntry.BlockEntry(it) }
        }
        val lanedEntries = remember(entries, dayStart, dayEnd) {
            val sliced = entries.mapNotNull { entry ->
                val slice = CalendarProjection.clipToDay(entry.start, entry.end, dayStart, dayEnd, minDurationMinutes = 20L)
                if (slice == null) null else entry to slice
            }
            CalendarProjection.assignLanes(sliced) { it.second }
        }

        lanedEntries.forEach { laned ->
            val entry = laned.item.first
            val slice = laned.slice
            val topDp = HOUR_HEIGHT * (slice.startMinutes / 60f)
            val heightDp = HOUR_HEIGHT * (slice.durationMinutes / 60f)
            val laneWidth = (columnWidth - 4.dp) / laned.totalLanes
            val leftOffset = 2.dp + laneWidth * laned.lane
            val cardWidth = (laneWidth - 2.dp).coerceAtLeast(24.dp)

            when (entry) {
                is DayTimedEntry.EventEntry -> {
                    val ei = entry.instance
                    val title = buildString {
                        if (slice.continuesFromPrevDay) append("↑ ")
                        append(ei.event.title)
                        if (slice.continuesToNextDay) append(" ↓")
                    }
                    Surface(
                        color = if (ei.event.isFree) {
                            MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.88f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (ei.violatesWindow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        ),
                        shape = RoundedCornerShape(6.dp),
                        onClick = { onSelectEvent(ei) },
                        modifier = Modifier
                            .offset(x = leftOffset, y = topDp)
                            .width(cardWidth)
                            .height(heightDp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (ei.violatesWindow) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = "Violates Required window",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                    }
                }
                is DayTimedEntry.BlockEntry -> {
                    val block = entry.block
                    val rawTitle = tasksById[block.taskId]?.title ?: block.taskId
                    val title = buildString {
                        if (slice.continuesFromPrevDay) append("↑ ")
                        append(rawTitle)
                        if (slice.continuesToNextDay) append(" ↓")
                    }
                    val isAtRisk = block.taskId in atRiskIds
                    Surface(
                        color = if (isAtRisk) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isAtRisk) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        ),
                        shape = RoundedCornerShape(6.dp),
                        onClick = { onSelectBlock(block) },
                        modifier = Modifier
                            .offset(x = leftOffset, y = topDp)
                            .width(cardWidth)
                            .height(heightDp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAtRisk) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (block.pinned) {
                                Icon(
                                    Icons.Rounded.PushPin,
                                    contentDescription = "Pinned block",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Current-time horizontal indicator line on today's column
        if (nowMinutes != null) {
            val topDp = HOUR_HEIGHT * (nowMinutes / 60f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = topDp - 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                )
                HorizontalDivider(
                    thickness = 1.5.dp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CalendarSidebar(
    selectedDate: LocalDate,
    presets: List<SchedulerPreset>,
    schedule: ScheduleOutput,
    outOfDate: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onTogglePreset: (String) -> Unit,
    onNewPreset: () -> Unit,
    onRequestSchedule: () -> Unit,
    onNewItem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedButton(
            onClick = onNewItem,
            modifier = Modifier.fillMaxWidth().testTag("sidebar_create_button"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Create", maxLines = 1, softWrap = false)
        }
        Button(
            onClick = onRequestSchedule,
            modifier = Modifier.fillMaxWidth().testTag("sidebar_schedule_button"),
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (outOfDate) "Reschedule*" else "Schedule", maxLines = 1, softWrap = false)
        }

        MiniMonthCalendar(selectedDate = selectedDate, onSelectDate = onSelectDate)

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Presets", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = onNewPreset) {
                Icon(Icons.Rounded.Add, contentDescription = "New preset", modifier = Modifier.size(18.dp))
            }
        }
        presets.forEach { preset ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onTogglePreset(preset.id) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = preset.enabled,
                    onCheckedChange = { onTogglePreset(preset.id) },
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(preset.colorHex)),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(preset.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${preset.maxDailyHours}h/d • ${preset.bufferMinutes}m buf",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                    )
                }
            }
        }

        if (schedule.problems.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Problems (${schedule.problems.size})", style = MaterialTheme.typography.titleSmall)
            schedule.problems.take(8).forEach { problem ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (problem.kind == ProblemKind.AT_RISK) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(problem.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text(problem.message, style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMonthCalendar(
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
) {
    val firstOfMonth = LocalDate(selectedDate.year, selectedDate.month, 1)
    val daysCount = RecurrenceExpander.daysInMonth(selectedDate.year, selectedDate.month)
    val leadingBlanks = firstOfMonth.dayOfWeek.ordinal
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "${selectedDate.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${selectedDate.year}",
            style = MaterialTheme.typography.labelLarge,
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { l ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(l, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val totalCells = ((leadingBlanks + daysCount + 6) / 7) * 7
        for (week in 0 until (totalCells / 7)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (dow in 0..6) {
                    val dayNum = week * 7 + dow - leadingBlanks + 1
                    if (dayNum in 1..daysCount) {
                        val date = LocalDate(selectedDate.year, selectedDate.month, dayNum)
                        val active = date == selectedDate
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { onSelectDate(date) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = dayNum.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f).height(36.dp))
                    }
                }
            }
        }
    }
}
