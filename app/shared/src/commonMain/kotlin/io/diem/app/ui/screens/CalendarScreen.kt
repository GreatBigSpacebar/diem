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
import core.diem.lib.domain.ExpandedEventInstance
import core.diem.lib.domain.ExpandedWindowInstance
import core.diem.lib.domain.ProblemKind
import core.diem.lib.domain.ScheduleOutput
import core.diem.lib.model.Block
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
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.days

private val HOUR_HEIGHT = 52.dp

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
    onSelectItem: (ItemId) -> Unit,
    onToggleBlockPinned: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tz = state.timeZone
    val displaySchedule = remember(
        state.previewSchedule, state.items, state.blocks, state.presets,
        state.recurrenceExceptions, state.occurrenceStates, state.settings, state.calendarDate,
    ) {
        state.previewSchedule ?: state.computeScheduleSnapshot()
    }
    val blocksToRender = remember(state.previewSchedule, state.blocks, workspaceFilter, state.items) {
        val raw = state.previewSchedule?.proposedBlocks ?: state.blocks
        val tasksById = state.items.filterIsInstance<Task>().associateBy { it.id }
        raw.filter { b ->
            val t = tasksById[b.taskId]
            workspaceFilter == null || t?.workspaceId == workspaceFilter
        }
    }
    val eventsToRender = remember(displaySchedule.eventInstances, workspaceFilter) {
        displaySchedule.eventInstances.filter { workspaceFilter == null || it.event.workspaceId == workspaceFilter }
    }
    val windowsToRender = remember(displaySchedule.windowInstances, workspaceFilter) {
        displaySchedule.windowInstances.filter { workspaceFilter == null || it.window.workspaceId == workspaceFilter }
    }

    val visibleDates = remember(state.calendarDate, state.calendarWeekMode) {
        if (state.calendarWeekMode) {
            val mondayOffset = state.calendarDate.dayOfWeek.ordinal
            val monday = state.calendarDate.plus(-mondayOffset, DateTimeUnit.DAY)
            (0..6).map { monday.plus(it, DateTimeUnit.DAY) }
        } else {
            listOf(state.calendarDate)
        }
    }

    var showMobilePresetsDialog by remember { mutableStateOf(false) }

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
                            OutlinedButton(
                                onClick = {
                                    val today = kotlin.time.Clock.System.now().toLocalDateTime(tz).date
                                    onSelectDate(today)
                                },
                            ) {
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
                        OutlinedButton(onClick = {
                            val today = kotlin.time.Clock.System.now().toLocalDateTime(tz).date
                            onSelectDate(today)
                        }) {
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

                // Preview / out-of-date banner (FlowRow avoids squishing text on narrow phones)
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

                // Shared horizontal scroll on compact Week mode so 7 columns stay readable instead of crushing to ~42dp
                val useHorizScroll = isCompact && state.calendarWeekMode
                val dayColWidth = if (useHorizScroll) 96.dp else 0.dp
                val hScrollState = rememberScrollState()
                val allDayEvents = eventsToRender.filter { it.isAllDay }
                val tasksById = remember(state.items) { state.items.filterIsInstance<Task>().associateBy { it.id } }
                val mono = LocalDiemTokens.current.monoFont
                val gridScroll = rememberScrollState(initial = 400) // Start scrolled near 07:00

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
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = d.day.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }

                // All-day row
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
                                    val dayStart = d.atTime(0, 0).toInstant(tz)
                                    val dayEnd = dayStart + 1.days
                                    allDayEvents.filter { it.start < dayEnd && it.end > dayStart }.forEach { ei ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(4.dp),
                                            onClick = { onSelectItem(ei.event.id) },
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

                // Scrollable 24-hour time grid (handles midnight-spanning items cleanly!)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(gridScroll),
                ) {
                    // Fixed Time gutter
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

                    // Day columns
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .then(if (useHorizScroll) Modifier.horizontalScroll(hScrollState) else Modifier)
                            .padding(end = 8.dp),
                    ) {
                        visibleDates.forEach { d ->
                            val dayStart = d.atTime(0, 0).toInstant(tz)
                            val dayEnd = dayStart + 1.days
                            val colMod = if (useHorizScroll) Modifier.width(dayColWidth) else Modifier.weight(1f)
                            DayGridColumn(
                                dayStart = dayStart,
                                dayEnd = dayEnd,
                                windows = windowsToRender.filter { it.start < dayEnd && it.end > dayStart },
                                events = eventsToRender.filter { !it.isAllDay && it.start < dayEnd && it.end > dayStart },
                                blocks = blocksToRender.filter { it.start < dayEnd && it.end > dayStart },
                                atRiskIds = displaySchedule.atRiskTaskIds,
                                tasksById = tasksById,
                                onSelectItem = onSelectItem,
                                onToggleBlockPinned = onToggleBlockPinned,
                                modifier = colMod
                                    .height(HOUR_HEIGHT * 24)
                                    .border(width = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant),
                            )
                        }
                    }
                }
            }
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
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showMobilePresetsDialog = false }) { Text("Done") }
                },
            )
        }
    }
}

@Composable
private fun DayGridColumn(
    dayStart: kotlin.time.Instant,
    dayEnd: kotlin.time.Instant,
    windows: List<ExpandedWindowInstance>,
    events: List<ExpandedEventInstance>,
    blocks: List<Block>,
    atRiskIds: Set<ItemId>,
    tasksById: Map<ItemId, Task>,
    onSelectItem: (ItemId) -> Unit,
    onToggleBlockPinned: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        // Hour divider lines
        for (h in 0..23) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                modifier = Modifier.offset(y = HOUR_HEIGHT * h),
            )
        }

        // Background Window bands
        windows.forEach { wi ->
            val clampedStart = if (wi.start < dayStart) dayStart else wi.start
            val clampedEnd = if (wi.end > dayEnd) dayEnd else wi.end
            val startMin = (clampedStart - dayStart).inWholeMinutes.coerceIn(0, 1440)
            val durMin = (clampedEnd - clampedStart).inWholeMinutes.coerceAtLeast(15)
            val topDp = HOUR_HEIGHT * (startMin / 60f)
            val heightDp = HOUR_HEIGHT * (durMin / 60f)
            val tint = if (wi.window.strength == Strength.REQUIRED) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = topDp)
                    .height(heightDp)
                    .background(tint)
                    .clickable { onSelectItem(wi.window.id) }
                    .padding(3.dp),
            ) {
                Text(
                    text = wi.window.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Events
        events.forEach { ei ->
            val clampedStart = if (ei.start < dayStart) dayStart else ei.start
            val clampedEnd = if (ei.end > dayEnd) dayEnd else ei.end
            val startMin = (clampedStart - dayStart).inWholeMinutes.coerceIn(0, 1440)
            val durMin = (clampedEnd - clampedStart).inWholeMinutes.coerceAtLeast(20)
            val topDp = HOUR_HEIGHT * (startMin / 60f)
            val heightDp = HOUR_HEIGHT * (durMin / 60f)
            Surface(
                color = if (ei.event.isFree) {
                    MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (ei.violatesWindow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                ),
                shape = RoundedCornerShape(6.dp),
                onClick = { onSelectItem(ei.event.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 3.dp)
                    .offset(y = topDp)
                    .height(heightDp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = ei.event.title,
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

        // Task Blocks
        blocks.forEach { block ->
            val clampedStart = if (block.start < dayStart) dayStart else block.start
            val clampedEnd = if (block.end > dayEnd) dayEnd else block.end
            val startMin = (clampedStart - dayStart).inWholeMinutes.coerceIn(0, 1440)
            val durMin = (clampedEnd - clampedStart).inWholeMinutes.coerceAtLeast(20)
            val topDp = HOUR_HEIGHT * (startMin / 60f)
            val heightDp = HOUR_HEIGHT * (durMin / 60f)
            val title = tasksById[block.taskId]?.title ?: block.taskId
            val isAtRisk = block.taskId in atRiskIds

            Surface(
                color = if (isAtRisk) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isAtRisk) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                ),
                shape = RoundedCornerShape(6.dp),
                onClick = { onSelectItem(block.taskId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .offset(y = topDp)
                    .height(heightDp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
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
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Button(
            onClick = onRequestSchedule,
            modifier = Modifier.fillMaxWidth().testTag("sidebar_schedule_button"),
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (outOfDate) "Reschedule*" else "Schedule")
        }

        // Mini month grid
        MiniMonthCalendar(selectedDate = selectedDate, onSelectDate = onSelectDate)

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Scheduler Presets list (color + checkbox like Google Calendar sidebar)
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

        // Problems list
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
