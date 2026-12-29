package io.diem.app.state

import core.diem.lib.domain.FeedCard
import core.diem.lib.domain.FeedRanker
import core.diem.lib.domain.InheritanceSuggestion
import core.diem.lib.domain.ScheduleInput
import core.diem.lib.domain.ScheduleOutput
import core.diem.lib.domain.SchedulerEngine
import core.diem.lib.domain.TableContext
import core.diem.lib.domain.TableEngine
import core.diem.lib.domain.TableRow
import core.diem.lib.domain.TaskTreeRules
import core.diem.lib.domain.ValidationResult
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.tag.Tag
import core.diem.lib.model.AppSettings
import core.diem.lib.model.Attachment
import core.diem.lib.model.AttachmentId
import core.diem.lib.model.AttachmentSource
import core.diem.lib.model.AutoPolicy
import core.diem.lib.model.Block
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.Dependency
import core.diem.lib.model.EditScope
import core.diem.lib.model.Event
import core.diem.lib.model.FieldId
import core.diem.lib.model.FieldOption
import core.diem.lib.model.FieldType
import core.diem.lib.model.FieldValue
import core.diem.lib.model.FileSaveResult
import core.diem.lib.model.InputParsing
import core.diem.lib.model.validateFieldValue
import core.diem.lib.model.FileStore
import core.diem.lib.model.Filter
import core.diem.lib.model.GroupBy
import core.diem.lib.model.Item
import core.diem.lib.model.ItemId
import core.diem.lib.model.ItemType
import core.diem.lib.model.OccurrenceState
import core.diem.lib.model.PresetId
import core.diem.lib.model.Recurrence
import core.diem.lib.model.RecurrenceEnd
import core.diem.lib.model.RecurrenceException
import core.diem.lib.model.SavedView
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.SnoozeRecord
import core.diem.lib.model.SortSpec
import core.diem.lib.model.Strength
import core.diem.lib.model.Task
import core.diem.lib.model.TimeSpan
import core.diem.lib.model.ViewId
import core.diem.lib.model.ViewKind
import core.diem.lib.model.Window
import core.diem.lib.model.Workspace
import core.diem.lib.model.WorkspaceId
import core.diem.lib.model.mergePresets
import core.diem.lib.presentation.TagManager
import core.diem.lib.repository.AttachmentRepository
import core.diem.lib.repository.BlockRepository
import core.diem.lib.repository.CustomFieldRepository
import core.diem.lib.repository.ItemRepository
import core.diem.lib.repository.PresetRepository
import core.diem.lib.repository.RecurrenceRepository
import core.diem.lib.repository.SettingsRepository
import core.diem.lib.repository.ViewRepository
import core.diem.lib.repository.WorkspaceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

sealed interface DiemNavTarget {
    data object GlobalCalendar : DiemNavTarget
    data object GlobalFeed : DiemNavTarget
    data class WorkspaceView(val workspaceId: WorkspaceId, val viewId: ViewId? = null) : DiemNavTarget
    data object Tags : DiemNavTarget
    data object Settings : DiemNavTarget
}

data class RecurrenceScopePrompt(
    val title: String,
    val isDelete: Boolean,
    val onConfirm: (EditScope) -> Unit,
)

data class DiemUiState(
    val workspaces: List<Workspace> = emptyList(),
    val items: List<Item> = emptyList(),
    val blocks: List<Block> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val customFields: List<CustomFieldDefinition> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val presets: List<SchedulerPreset> = emptyList(),
    val views: List<SavedView> = emptyList(),
    val recurrenceExceptions: List<RecurrenceException> = emptyList(),
    val occurrenceStates: List<OccurrenceState> = emptyList(),
    val snoozes: List<SnoozeRecord> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val loadError: String? = null,
    val toastMessage: String? = null,
    val navTarget: DiemNavTarget = DiemNavTarget.GlobalFeed,
    val selectedItemId: ItemId? = null,
    val selectedOccurrenceDate: LocalDate? = null,
    val expandedTaskIds: Set<ItemId> = emptySet(),
    val searchQuery: String = "",
    val calendarDate: LocalDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date,
    val calendarWeekMode: Boolean = true,
    val scheduleOutOfDate: Boolean = false,
    val previewSchedule: ScheduleOutput? = null,
    val lastUndoBlocks: List<Block>? = null,
    val showRescheduleDialog: Boolean = false,
    val pendingInheritance: InheritanceSuggestion? = null,
    val recurrenceScopePrompt: RecurrenceScopePrompt? = null,
) {
    val timeZone: TimeZone
        get() = runCatching { TimeZone.of(settings.timeZoneId) }.getOrElse { TimeZone.currentSystemDefault() }

    val activeWorkspaceId: WorkspaceId?
        get() = (navTarget as? DiemNavTarget.WorkspaceView)?.workspaceId

    val workspaceNames: Map<WorkspaceId, String>
        get() = workspaces.associate { it.id to it.name }

    val selectedItem: Item?
        get() = selectedItemId?.let { id -> items.firstOrNull { it.id == id } }

    fun viewsForWorkspace(workspaceId: WorkspaceId): List<SavedView> =
        views.filter { it.workspaceId == workspaceId }

    fun currentView(): SavedView? {
        val nav = navTarget as? DiemNavTarget.WorkspaceView ?: return null
        val wsViews = viewsForWorkspace(nav.workspaceId)
        return nav.viewId?.let { id -> wsViews.firstOrNull { it.id == id } } ?: wsViews.firstOrNull()
    }

    fun tableContext(now: Instant = Clock.System.now()): TableContext = TableContext(
        allItems = items,
        blocks = blocks,
        customFields = customFields,
        workspaceNames = workspaceNames,
        timeZone = timeZone,
        now = now,
    )

    fun computeScheduleSnapshot(now: Instant = Clock.System.now()): ScheduleOutput {
        val windows = items.filterIsInstance<Window>()
        val ruleset = mergePresets(presets, windows)
        return SchedulerEngine.schedule(
            ScheduleInput(
                items = items,
                ruleset = ruleset,
                existingBlocks = blocks,
                exceptions = recurrenceExceptions,
                occurrenceStates = occurrenceStates,
                now = now,
                horizonDays = settings.horizonDays,
                defaultEstimate = settings.defaultEstimateMinutes.minutes,
                timeZone = timeZone,
            ),
        )
    }

    fun feedCards(
        now: Instant = Clock.System.now(),
        workspaceFilter: WorkspaceId? = null,
    ): List<FeedCard> {
        val liveSchedule = computeScheduleSnapshot(now).copy(proposedBlocks = blocks)
        return FeedRanker.buildFeed(
            items = items,
            schedule = liveSchedule,
            snoozes = snoozes,
            now = now,
            workspaceFilter = workspaceFilter,
        )
    }
}

class DiemStateController(
    private val workspaceRepo: WorkspaceRepository,
    private val itemRepo: ItemRepository,
    private val blockRepo: BlockRepository,
    private val fieldRepo: CustomFieldRepository,
    private val attachmentRepo: AttachmentRepository,
    private val presetRepo: PresetRepository,
    private val viewRepo: ViewRepository,
    private val recurrenceRepo: RecurrenceRepository,
    private val settingsRepo: SettingsRepository,
    private val tagManager: TagManager,
    private val fileStore: FileStore,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(DiemUiState())
    val state: StateFlow<DiemUiState> = _state.asStateFlow()

    init {
        val coreFlow = combine(
            workspaceRepo.observeWorkspaces(),
            itemRepo.observeItems(),
            blockRepo.observeBlocks(),
            tagManager.allTags,
            fieldRepo.observeFields(),
        ) { ws, items, blocks, tags, fields ->
            Tuple5(ws, items, blocks, tags, fields)
        }
        val extraFlow = combine(
            attachmentRepo.observeAttachments(),
            presetRepo.observePresets(),
            viewRepo.observeViews(),
            recurrenceRepo.observeExceptions(),
            recurrenceRepo.observeOccurrenceStates(),
        ) { atts, presets, views, ex, occ ->
            Tuple5(atts, presets, views, ex, occ)
        }
        val prefFlow = combine(
            settingsRepo.observeSettings(),
            settingsRepo.observeSnoozes(),
            settingsRepo.observeLoadError(),
        ) { settings, snoozes, err ->
            Triple(settings, snoozes, err)
        }
        scope.launch {
            combine(coreFlow, extraFlow, prefFlow) { c, e, p ->
                _state.value.copy(
                    workspaces = c.a,
                    items = c.b,
                    blocks = c.c,
                    tags = c.d,
                    customFields = c.e,
                    attachments = e.a,
                    presets = e.b,
                    views = e.c,
                    recurrenceExceptions = e.d,
                    occurrenceStates = e.e,
                    settings = p.first.let {
                        if (it.timeZoneId == "UTC") it.copy(timeZoneId = TimeZone.currentSystemDefault().id) else it
                    },
                    snoozes = p.second,
                    loadError = p.third,
                )
            }.collect { next ->
                val initialNav = if (_state.value.workspaces.isEmpty() && next.workspaces.isNotEmpty() &&
                    _state.value.navTarget == DiemNavTarget.GlobalFeed
                ) {
                    next.navTarget
                } else next.navTarget
                _state.value = next.copy(navTarget = initialNav)
            }
        }
    }

    fun navigate(target: DiemNavTarget) {
        _state.value = _state.value.copy(navTarget = target)
    }

    fun selectItem(id: ItemId?, occurrenceDate: LocalDate? = null) {
        _state.value = _state.value.copy(
            selectedItemId = id,
            selectedOccurrenceDate = if (id != null) occurrenceDate else null,
        )
    }

    fun toggleTaskExpanded(id: ItemId) {
        val current = _state.value.expandedTaskIds
        _state.value = _state.value.copy(
            expandedTaskIds = if (id in current) current - id else current + id,
        )
    }

    fun setSearchQuery(query: String) {
        _state.value = _state.value.copy(searchQuery = query)
    }

    fun setCalendarDate(date: LocalDate) {
        _state.value = _state.value.copy(calendarDate = date)
    }

    fun shiftCalendar(deltaDays: Int) {
        _state.value = _state.value.copy(calendarDate = _state.value.calendarDate.plus(deltaDays, DateTimeUnit.DAY))
    }

    fun setCalendarWeekMode(weekMode: Boolean) {
        _state.value = _state.value.copy(calendarWeekMode = weekMode)
    }

    fun dismissToast() {
        _state.value = _state.value.copy(toastMessage = null)
    }

    fun dismissLoadError() {
        scope.launch { settingsRepo.clearLoadError() }
    }

    private fun toast(message: String) {
        _state.value = _state.value.copy(toastMessage = message)
    }

    fun showToast(message: String) {
        toast(message)
    }

    // --- Workspaces & Views ---

    fun createWorkspace(name: String, colorHex: Long) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        scope.launch {
            val id = itemRepo.nextId("ws")
            val ws = Workspace(
                id = id,
                name = trimmed,
                colorHex = colorHex,
                sortOrder = _state.value.workspaces.size,
            )
            workspaceRepo.upsert(ws)
            navigate(DiemNavTarget.WorkspaceView(id))
            toast("Created workspace '$trimmed'")
        }
    }

    fun updateWorkspace(workspace: Workspace) {
        val trimmed = workspace.name.trim()
        if (trimmed.isEmpty()) {
            toast("Workspace name cannot be empty.")
            return
        }
        scope.launch {
            workspaceRepo.upsert(workspace.copy(name = trimmed))
            toast("Updated workspace '$trimmed'")
        }
    }

    fun deleteWorkspace(id: WorkspaceId) {
        scope.launch {
            workspaceRepo.delete(id)
            if (_state.value.activeWorkspaceId == id) {
                navigate(DiemNavTarget.GlobalFeed)
            }
        }
    }

    fun updateView(view: SavedView) {
        scope.launch { viewRepo.upsert(view) }
    }

    fun createSavedView(workspaceId: WorkspaceId, name: String, kind: ViewKind) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        scope.launch {
            val id = itemRepo.nextId("view")
            val view = SavedView(id = id, workspaceId = workspaceId, name = trimmed, kind = kind)
            viewRepo.upsert(view)
            navigate(DiemNavTarget.WorkspaceView(workspaceId, id))
            toast("Created view '$trimmed'")
        }
    }

    fun renameView(viewId: ViewId, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val existing = _state.value.views.firstOrNull { it.id == viewId } ?: return
        scope.launch { viewRepo.upsert(existing.copy(name = trimmed)) }
    }

    fun deleteView(viewId: ViewId) {
        val existing = _state.value.views.firstOrNull { it.id == viewId } ?: return
        val wsId = existing.workspaceId
        if (wsId != null) {
            val siblings = _state.value.viewsForWorkspace(wsId)
            if (siblings.size <= 1) {
                toast("A workspace must keep at least one view.")
                return
            }
            val fallback = siblings.firstOrNull { it.id != viewId }
            scope.launch {
                viewRepo.delete(viewId)
                val nav = _state.value.navTarget
                if (nav is DiemNavTarget.WorkspaceView && nav.viewId == viewId && fallback != null) {
                    navigate(DiemNavTarget.WorkspaceView(wsId, fallback.id))
                }
            }
        } else {
            scope.launch { viewRepo.delete(viewId) }
        }
    }

    // --- Item CRUD & Commands ---

    fun createTask(
        workspaceId: WorkspaceId,
        title: String,
        parentId: ItemId? = null,
        pinStart: Instant? = null,
        estimateMinutes: Int? = null,
        openEditor: Boolean = true,
    ) {
        val trimmed = title.trim().ifEmpty { "Untitled Task" }
        scope.launch {
            val id = itemRepo.nextId("task")
            val order = _state.value.items.size.toLong() + 1L
            val estMins = (estimateMinutes ?: _state.value.settings.defaultEstimateMinutes).coerceAtLeast(15)
            val task = Task(
                id = id,
                workspaceId = workspaceId,
                title = trimmed,
                parentId = parentId,
                status = Status.Active,
                priority = Priority.DEFAULT,
                estimate = estMins.minutes,
                createdAtOrder = order,
            )
            itemRepo.upsert(task)
            if (pinStart != null) {
                val blkId = itemRepo.nextId("blk")
                blockRepo.upsert(
                    Block(
                        id = blkId,
                        taskId = id,
                        start = pinStart,
                        end = pinStart + estMins.minutes,
                        pinned = true,
                    ),
                )
            }
            if (parentId != null) {
                _state.value = _state.value.copy(expandedTaskIds = _state.value.expandedTaskIds + parentId)
            }
            if (openEditor) selectItem(id)
        }
    }

    fun createEvent(
        workspaceId: WorkspaceId,
        title: String,
        isFree: Boolean = false,
        startDate: LocalDate? = null,
        startTime: LocalTime? = null,
        durationMinutes: Int = 60,
        isAllDay: Boolean = false,
        openEditor: Boolean = true,
    ) {
        val trimmed = title.trim().ifEmpty { "Untitled Event" }
        scope.launch {
            val id = itemRepo.nextId("event")
            val tz = _state.value.timeZone
            val timeSpan = when {
                isAllDay -> {
                    val d = startDate ?: _state.value.calendarDate
                    TimeSpan.AllDay(d, d)
                }
                startDate != null && startTime != null -> {
                    TimeSpan.LocalTimed(
                        anchorDate = startDate,
                        startTime = startTime,
                        duration = durationMinutes.coerceAtLeast(15).minutes,
                        timeZoneId = tz.id,
                    )
                }
                else -> {
                    val now = roundUpHour(Clock.System.now())
                    val targetDate = startDate ?: now.toLocalDateTime(tz).date
                    val targetTime = startTime ?: now.toLocalDateTime(tz).time
                    TimeSpan.LocalTimed(
                        anchorDate = targetDate,
                        startTime = targetTime,
                        duration = durationMinutes.coerceAtLeast(15).minutes,
                        timeZoneId = tz.id,
                    )
                }
            }
            val event = Event(
                id = id,
                workspaceId = workspaceId,
                title = trimmed,
                time = timeSpan,
                isFree = isFree,
                createdAtOrder = _state.value.items.size.toLong() + 1L,
            )
            itemRepo.upsert(event)
            markScheduleOutOfDate()
            if (openEditor) selectItem(id)
        }
    }

    fun createWindow(
        workspaceId: WorkspaceId,
        title: String,
        strength: Strength = Strength.REQUIRED,
        anchorDate: LocalDate? = null,
        startTime: LocalTime = LocalTime(9, 0),
        durationMinutes: Int = 480,
        repeating: Boolean = true,
        openEditor: Boolean = true,
    ) {
        val trimmed = title.trim().ifEmpty { "Untitled Window" }
        scope.launch {
            val id = itemRepo.nextId("window")
            val targetDate = anchorDate ?: _state.value.calendarDate
            val tzId = _state.value.timeZone.id
            val window = Window(
                id = id,
                workspaceId = workspaceId,
                title = trimmed,
                time = TimeSpan.LocalTimed(
                    anchorDate = targetDate,
                    startTime = startTime,
                    duration = durationMinutes.coerceAtLeast(15).minutes,
                    timeZoneId = tzId,
                ),
                recurrence = if (repeating) {
                    Recurrence.fromPreset(
                        core.diem.lib.model.RecurrencePreset.EVERY_WEEKDAY,
                        targetDate,
                        tzId,
                    )
                } else null,
                rule = Filter.InWorkspace(workspaceId),
                strength = strength,
                createdAtOrder = _state.value.items.size.toLong() + 1L,
            )
            itemRepo.upsert(window)
            markScheduleOutOfDate()
            if (openEditor) selectItem(id)
        }
    }

    fun saveItem(updated: Item, occurrenceDate: LocalDate? = null) {
        val defaultTitle = when (updated) {
            is Task -> "Untitled Task"
            is Event -> "Untitled Event"
            is Window -> "Untitled Window"
        }
        val normalizedTitle = updated.title.trim().ifEmpty { defaultTitle }
        var toSave: Item = when (updated) {
            is Task -> updated.copy(title = normalizedTitle)
            is Event -> updated.copy(title = normalizedTitle)
            is Window -> updated.copy(title = normalizedTitle)
        }

        // Relaxed assistive normalization for tasks: keep structural invariants without blocking saves unnecessarily
        if (toSave is Task) {
            val tasks = _state.value.items.filterIsInstance<Task>().associateBy { it.id }
            val children = TaskTreeRules.childrenMap(tasks.values)
            val tz = _state.value.timeZone

            // Auto-align safeBy if it lands after dueBy instead of refusing to save
            val safe = toSave.safeBy
            val due = toSave.dueBy
            if (safe != null && due != null && safe > due) {
                toSave = toSave.copy(safeBy = due)
                toast("Adjusted 'Safe by' to match 'Due by'.")
            }

            // Still guard graph cycles so the task tree cannot corrupt itself
            when (val res = TaskTreeRules.validateReparent(toSave.id, toSave.parentId, tasks, children)) {
                is ValidationResult.Invalid -> {
                    toast(res.reason)
                    return
                }
                ValidationResult.Valid -> Unit
            }

            // Auto-default start date for repeating tasks instead of blocking
            if (toSave.recurrence != null && toSave.startsAt == null) {
                val defaultStart = _state.value.calendarDate.atTime(9, 0).toInstant(tz)
                toSave = toSave.copy(startsAt = defaultStart)
            }
        }

        // Only block save for custom fields explicitly marked required by the user
        val applicableFields = _state.value.customFields.filter {
            it.workspaceId == toSave.workspaceId && toSave.type in it.appliesTo
        }
        for (def in applicableFields) {
            val value = toSave.fields[def.id]
            if (def.required && InputParsing.isFieldValueMissing(value)) {
                toast("${def.name} is required.")
                return
            }
            if (def.required && value != null) {
                val err = validateFieldValue(def, value)
                if (err != null) {
                    toast("${def.name}: $err")
                    return
                }
            }
        }

        val existing = _state.value.items.firstOrNull { it.id == toSave.id }
        val isRecurringEdit = when (existing) {
            is Task -> existing.recurrence != null && occurrenceDate != null
            is Event -> existing.recurrence != null && occurrenceDate != null
            is Window -> existing.recurrence != null && occurrenceDate != null
            null -> false
        }

        if (isRecurringEdit && occurrenceDate != null) {
            _state.value = _state.value.copy(
                recurrenceScopePrompt = RecurrenceScopePrompt(
                    title = "Edit repeating item",
                    isDelete = false,
                    onConfirm = { scopeChoice -> applyScopedEdit(toSave, occurrenceDate, scopeChoice) },
                ),
            )
            return
        }

        scope.launch {
            itemRepo.upsert(toSave)
            markScheduleOutOfDate()
        }
    }

    private fun applyScopedEdit(updated: Item, originalDate: LocalDate, editScope: EditScope) {
        _state.value = _state.value.copy(recurrenceScopePrompt = null)
        scope.launch {
            when (editScope) {
                EditScope.ALL -> itemRepo.upsert(updated)
                EditScope.THIS_ONE -> {
                    recurrenceRepo.upsertException(
                        RecurrenceException(
                            seriesId = updated.id,
                            originalDate = originalDate,
                            overrideTitle = updated.title,
                            overrideNote = updated.note,
                            overrideTime = when (updated) {
                                is Event -> updated.time
                                is Window -> updated.time
                                is Task -> null
                            },
                            overrideStartsAt = (updated as? Task)?.startsAt,
                            overrideFields = updated.fields,
                        ),
                    )
                }
                EditScope.THIS_AND_FOLLOWING -> {
                    val existing = _state.value.items.firstOrNull { it.id == updated.id } ?: return@launch
                    val prevDay = originalDate.plus(-1, DateTimeUnit.DAY)
                    val endedOld = when (existing) {
                        is Task -> existing.copy(recurrence = existing.recurrence?.copy(end = RecurrenceEnd.Until(prevDay)))
                        is Event -> existing.copy(recurrence = existing.recurrence?.copy(end = RecurrenceEnd.Until(prevDay)))
                        is Window -> existing.copy(recurrence = existing.recurrence?.copy(end = RecurrenceEnd.Until(prevDay)))
                    }
                    val newId = itemRepo.nextId(updated.type.name.lowercase())
                    val newSeries = when (updated) {
                        is Task -> updated.copy(id = newId)
                        is Event -> updated.copy(id = newId)
                        is Window -> updated.copy(id = newId)
                    }
                    itemRepo.upsertAll(listOf(endedOld, newSeries))
                    selectItem(newId)
                }
            }
            markScheduleOutOfDate()
        }
    }

    fun deleteItem(item: Item, occurrenceDate: LocalDate? = null) {
        val isRecurring = when (item) {
            is Task -> item.recurrence != null
            is Event -> item.recurrence != null
            is Window -> item.recurrence != null
        }
        if (isRecurring && occurrenceDate != null) {
            _state.value = _state.value.copy(
                recurrenceScopePrompt = RecurrenceScopePrompt(
                    title = "Delete repeating item",
                    isDelete = true,
                    onConfirm = { editScope -> applyScopedDelete(item, occurrenceDate, editScope) },
                ),
            )
            return
        }
        scope.launch {
            itemRepo.delete(item.id)
            if (_state.value.selectedItemId == item.id) selectItem(null)
            markScheduleOutOfDate()
            toast("Deleted '${item.title}'")
        }
    }

    private fun applyScopedDelete(item: Item, originalDate: LocalDate, editScope: EditScope) {
        _state.value = _state.value.copy(recurrenceScopePrompt = null)
        scope.launch {
            when (editScope) {
                EditScope.ALL -> {
                    itemRepo.delete(item.id)
                    if (_state.value.selectedItemId == item.id) selectItem(null)
                }
                EditScope.THIS_ONE -> recurrenceRepo.upsertException(
                    RecurrenceException(seriesId = item.id, originalDate = originalDate, cancelled = true),
                )
                EditScope.THIS_AND_FOLLOWING -> {
                    val prevDay = originalDate.plus(-1, DateTimeUnit.DAY)
                    val ended = when (item) {
                        is Task -> item.copy(recurrence = item.recurrence?.copy(end = RecurrenceEnd.Until(prevDay)))
                        is Event -> item.copy(recurrence = item.recurrence?.copy(end = RecurrenceEnd.Until(prevDay)))
                        is Window -> item.copy(recurrence = item.recurrence?.copy(end = RecurrenceEnd.Until(prevDay)))
                    }
                    itemRepo.upsert(ended)
                }
            }
            markScheduleOutOfDate()
        }
    }

    fun dismissRecurrencePrompt() {
        _state.value = _state.value.copy(recurrenceScopePrompt = null)
    }

    fun updateTaskStatus(taskId: ItemId, status: Status) {
        val task = _state.value.items.firstOrNull { it.id == taskId } as? Task ?: return
        scope.launch {
            itemRepo.upsert(task.copy(status = status))
            markScheduleOutOfDate()
        }
    }

    fun updateTaskPriority(taskId: ItemId, priority: Priority) {
        val task = _state.value.items.firstOrNull { it.id == taskId } as? Task ?: return
        scope.launch {
            itemRepo.upsert(task.copy(priority = priority))
            markScheduleOutOfDate()
        }
    }

    // --- Dependencies & Deadline Inheritance ---

    fun addDependency(dependentId: ItemId, prerequisiteId: ItemId, releaseOnCancel: Boolean = false) {
        val tasks = _state.value.items.filterIsInstance<Task>().associateBy { it.id }
        val children = TaskTreeRules.childrenMap(tasks.values)
        when (val res = TaskTreeRules.validateAddDependency(dependentId, prerequisiteId, tasks, children)) {
            is ValidationResult.Invalid -> {
                toast(res.reason)
                return
            }
            ValidationResult.Valid -> Unit
        }
        val dependent = tasks[dependentId] ?: return
        if (dependent.dependsOn.any { it.taskId == prerequisiteId }) return

        val suggestion = TaskTreeRules.checkDeadlineInheritance(
            dependentId = dependentId,
            prerequisiteId = prerequisiteId,
            tasksById = tasks,
            defaultEstimate = _state.value.settings.defaultEstimateMinutes.minutes,
        )
        val policy = _state.value.settings.deadlineInheritancePolicy
        val autoInherit = suggestion != null && policy == AutoPolicy.AUTO

        scope.launch {
            val updated = dependent.copy(
                dependsOn = dependent.dependsOn + Dependency(
                    taskId = prerequisiteId,
                    releaseOnCancel = releaseOnCancel,
                    inheritDeadline = autoInherit,
                ),
            )
            itemRepo.upsert(updated)
            if (suggestion != null && policy == AutoPolicy.ASK) {
                _state.value = _state.value.copy(pendingInheritance = suggestion)
            }
            markScheduleOutOfDate()
        }
    }

    fun resolveDeadlineInheritance(inherit: Boolean, dontAskAgain: Boolean) {
        val suggestion = _state.value.pendingInheritance ?: return
        _state.value = _state.value.copy(pendingInheritance = null)
        scope.launch {
            if (dontAskAgain) {
                settingsRepo.updateSettings {
                    it.copy(deadlineInheritancePolicy = if (inherit) AutoPolicy.AUTO else AutoPolicy.MANUAL)
                }
            }
            if (inherit) {
                val dep = _state.value.items.firstOrNull { it.id == suggestion.dependentTaskId } as? Task
                    ?: return@launch
                itemRepo.upsert(
                    dep.copy(
                        dependsOn = dep.dependsOn.map {
                            if (it.taskId == suggestion.predecessorTaskId) it.copy(inheritDeadline = true) else it
                        },
                    ),
                )
                markScheduleOutOfDate()
            }
        }
    }

    fun toggleDependencyReleaseOnCancel(dependentId: ItemId, prerequisiteId: ItemId) {
        val task = _state.value.items.firstOrNull { it.id == dependentId } as? Task ?: return
        scope.launch {
            itemRepo.upsert(
                task.copy(
                    dependsOn = task.dependsOn.map {
                        if (it.taskId == prerequisiteId) it.copy(releaseOnCancel = !it.releaseOnCancel) else it
                    },
                ),
            )
        }
    }

    fun toggleDependencyInheritDeadline(dependentId: ItemId, prerequisiteId: ItemId) {
        val task = _state.value.items.firstOrNull { it.id == dependentId } as? Task ?: return
        scope.launch {
            itemRepo.upsert(
                task.copy(
                    dependsOn = task.dependsOn.map {
                        if (it.taskId == prerequisiteId) it.copy(inheritDeadline = !it.inheritDeadline) else it
                    },
                ),
            )
            markScheduleOutOfDate()
        }
    }

    fun removeDependency(dependentId: ItemId, prerequisiteId: ItemId) {
        val task = _state.value.items.firstOrNull { it.id == dependentId } as? Task ?: return
        scope.launch {
            itemRepo.upsert(task.copy(dependsOn = task.dependsOn.filterNot { it.taskId == prerequisiteId }))
            markScheduleOutOfDate()
        }
    }

    // --- Custom Fields & Attachments ---

    fun createCustomField(
        workspaceId: WorkspaceId,
        name: String,
        type: FieldType,
        appliesTo: Set<ItemType>,
        currency: String = "USD",
        decimals: Int = 2,
        maxRating: Int = 5,
        options: List<FieldOption> = emptyList(),
        required: Boolean = false,
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        scope.launch {
            val id = itemRepo.nextId("field")
            fieldRepo.upsert(
                CustomFieldDefinition(
                    id = id,
                    workspaceId = workspaceId,
                    name = trimmed,
                    type = type,
                    appliesTo = appliesTo.ifEmpty { setOf(ItemType.TASK) },
                    currency = currency.trim().ifEmpty { "USD" }.uppercase(),
                    decimals = when (type) {
                        FieldType.MONEY -> decimals.coerceIn(0, 4)
                        FieldType.NUMBER -> decimals.coerceIn(0, 6)
                        else -> 0
                    },
                    maxRating = maxRating.coerceIn(1, 10),
                    options = options,
                    required = required,
                ),
            )
            toast("Added custom field '$trimmed'")
        }
    }

    fun updateCustomField(field: CustomFieldDefinition) {
        val trimmed = field.name.trim()
        if (trimmed.isEmpty()) {
            toast("Field name cannot be empty.")
            return
        }
        scope.launch {
            runCatching {
                fieldRepo.upsert(field.copy(name = trimmed))
            }.onSuccess {
                toast("Updated field '$trimmed'")
            }.onFailure { err ->
                toast(err.message ?: "Could not update field.")
            }
        }
    }

    fun deleteCustomField(id: FieldId) {
        scope.launch { fieldRepo.delete(id) }
    }

    fun addLinkAttachment(itemId: ItemId, name: String, url: String, fieldId: FieldId? = null) {
        val normalizedUrl = InputParsing.normalizeUrl(url)
        if (normalizedUrl.isEmpty()) return
        val cleanUrl = url.trim()
        scope.launch {
            val id = itemRepo.nextId("att")
            attachmentRepo.add(
                Attachment(
                    id = id,
                    itemId = itemId,
                    fieldId = fieldId,
                    name = name.trim().ifEmpty { cleanUrl },
                    source = AttachmentSource.Link(normalizedUrl),
                    addedAt = Clock.System.now(),
                ),
            )
            if (fieldId != null) {
                appendAttachmentToFilesField(itemId, fieldId, id)
            }
            toast("Link attached")
        }
    }

    fun addStoredFileAttachment(
        itemId: ItemId,
        name: String,
        bytes: ByteArray,
        mime: String,
        fieldId: FieldId? = null,
    ) {
        scope.launch {
            when (val res = fileStore.save(bytes, mime)) {
                is FileSaveResult.Saved -> {
                    val id = itemRepo.nextId("att")
                    attachmentRepo.add(
                        Attachment(
                            id = id,
                            itemId = itemId,
                            fieldId = fieldId,
                            name = name.trim().ifEmpty { "file" },
                            source = AttachmentSource.StoredFile(res.hash, mime, res.size),
                            addedAt = Clock.System.now(),
                        ),
                    )
                    if (fieldId != null) {
                        appendAttachmentToFilesField(itemId, fieldId, id)
                    }
                    toast("Attached '$name'")
                }
                is FileSaveResult.TooLarge -> toast("File exceeds 25 MB limit.")
                is FileSaveResult.QuotaExceeded -> toast(res.message)
                is FileSaveResult.Failed -> toast(res.message)
            }
        }
    }

    private suspend fun appendAttachmentToFilesField(
        itemId: ItemId,
        fieldId: FieldId,
        attachmentId: AttachmentId,
    ) {
        val item = _state.value.items.firstOrNull { it.id == itemId } ?: return
        val existing = (item.fields[fieldId] as? FieldValue.Files)?.attachmentIds.orEmpty()
        val nextFields = item.fields + (fieldId to FieldValue.Files(existing + attachmentId))
        val updated = when (item) {
            is Task -> item.copy(fields = nextFields)
            is Event -> item.copy(fields = nextFields)
            is Window -> item.copy(fields = nextFields)
        }
        itemRepo.upsert(updated)
    }

    fun openStoredAttachment(attachment: Attachment) {
        val file = attachment.source as? AttachmentSource.StoredFile ?: return
        scope.launch {
            fileStore.openExternally(file.hash, attachment.name, file.mime)
                .onFailure { err -> toast(err.message ?: "Could not open attachment.") }
        }
    }

    fun deleteAttachment(id: AttachmentId) {
        scope.launch { attachmentRepo.delete(id) }
    }

    // --- Scheduler, Presets & Blocks ---

    fun upsertPreset(preset: SchedulerPreset) {
        scope.launch {
            presetRepo.upsert(preset)
            markScheduleOutOfDate()
        }
    }

    fun togglePreset(id: PresetId) {
        val preset = _state.value.presets.firstOrNull { it.id == id } ?: return
        upsertPreset(preset.copy(enabled = !preset.enabled))
    }

    fun deletePreset(id: PresetId) {
        scope.launch {
            presetRepo.delete(id)
            markScheduleOutOfDate()
        }
    }

    fun requestSchedulePreview() {
        val output = _state.value.computeScheduleSnapshot()
        _state.value = _state.value.copy(previewSchedule = output, showRescheduleDialog = false)
    }

    fun acceptSchedulePreview() {
        val preview = _state.value.previewSchedule ?: return
        val previous = _state.value.blocks
        _state.value = _state.value.copy(
            previewSchedule = null,
            scheduleOutOfDate = false,
            lastUndoBlocks = previous,
        )
        scope.launch {
            blockRepo.replaceAutoBlocks(preview.proposedBlocks.filterNot { it.pinned })
            toast("Schedule updated (${preview.proposedBlocks.size} blocks)")
        }
    }

    fun discardSchedulePreview() {
        _state.value = _state.value.copy(previewSchedule = null)
    }

    fun undoLastSchedule() {
        val previous = _state.value.lastUndoBlocks ?: return
        _state.value = _state.value.copy(lastUndoBlocks = null, scheduleOutOfDate = true)
        scope.launch {
            blockRepo.restoreBlocks(previous)
            toast("Reverted schedule")
        }
    }

    fun resolveReschedulePrompt(reschedule: Boolean, dontAskAgain: Boolean) {
        _state.value = _state.value.copy(showRescheduleDialog = false)
        scope.launch {
            if (dontAskAgain) {
                settingsRepo.updateSettings {
                    it.copy(reschedulePolicy = if (reschedule) AutoPolicy.AUTO else AutoPolicy.MANUAL)
                }
            }
            if (reschedule) {
                val previous = _state.value.blocks
                val output = _state.value.computeScheduleSnapshot()
                blockRepo.replaceAutoBlocks(output.proposedBlocks.filterNot { it.pinned })
                _state.value = _state.value.copy(scheduleOutOfDate = false, lastUndoBlocks = previous)
                toast("Schedule refreshed")
            }
        }
    }

    fun createPinnedBlock(taskId: ItemId, start: Instant, durationMinutes: Int) {
        scope.launch {
            val id = itemRepo.nextId("blk")
            blockRepo.upsert(
                Block(
                    id = id,
                    taskId = taskId,
                    start = start,
                    end = start + durationMinutes.coerceAtLeast(15).minutes,
                    pinned = true,
                ),
            )
            toast("Pinned block added")
        }
    }

    fun updateBlock(blockId: String, start: Instant, durationMinutes: Int, pinned: Boolean) {
        val blk = _state.value.blocks.firstOrNull { it.id == blockId } ?: return
        scope.launch {
            blockRepo.upsert(
                blk.copy(
                    start = start,
                    end = start + durationMinutes.coerceAtLeast(15).minutes,
                    pinned = pinned,
                ),
            )
            toast("Updated block")
        }
    }

    fun toggleBlockPinned(blockId: String) {
        val blk = _state.value.blocks.firstOrNull { it.id == blockId } ?: return
        scope.launch { blockRepo.upsert(blk.copy(pinned = !blk.pinned)) }
    }

    fun deleteBlock(blockId: String) {
        scope.launch {
            blockRepo.delete(blockId)
            toast("Removed block")
        }
    }

    private fun markScheduleOutOfDate() {
        when (_state.value.settings.reschedulePolicy) {
            AutoPolicy.AUTO -> {
                scope.launch {
                    val previous = _state.value.blocks
                    val output = _state.value.computeScheduleSnapshot()
                    blockRepo.replaceAutoBlocks(output.proposedBlocks.filterNot { it.pinned })
                    _state.value = _state.value.copy(scheduleOutOfDate = false, lastUndoBlocks = previous)
                }
            }
            AutoPolicy.ASK -> {
                _state.value = _state.value.copy(scheduleOutOfDate = true, showRescheduleDialog = true)
            }
            AutoPolicy.MANUAL -> {
                _state.value = _state.value.copy(scheduleOutOfDate = true)
            }
        }
    }

    // --- Feed Actions ---

    fun snoozeItem(itemId: ItemId, durationHours: Int) {
        scope.launch {
            val until = Clock.System.now() + durationHours.hours
            settingsRepo.snooze(SnoozeRecord(itemId = itemId, until = until))
            toast("Snoozed for ${durationHours}h")
        }
    }

    fun startTaskNow(taskId: ItemId) {
        val task = _state.value.items.firstOrNull { it.id == taskId } as? Task ?: return
        scope.launch {
            itemRepo.upsert(task.copy(status = Status.Active))
            val now = Clock.System.now()
            val est = task.effectiveEstimate(_state.value.settings.defaultEstimateMinutes.minutes)
            blockRepo.upsert(
                Block(
                    id = itemRepo.nextId("blk"),
                    taskId = taskId,
                    start = now,
                    end = now + est,
                    pinned = true,
                ),
            )
            toast("Started '${task.title}'")
        }
    }

    // --- Tags & Settings ---

    fun createTag(name: String) {
        scope.launch { tagManager.createTag(name) }
    }

    fun renameTag(oldTag: String, newTag: String) {
        scope.launch { tagManager.renameTag(oldTag, newTag) }
    }

    fun deleteTag(tag: String) {
        scope.launch { tagManager.deleteTag(tag) }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        scope.launch { settingsRepo.updateSettings(transform) }
    }

    private fun roundUpHour(instant: Instant): Instant {
        val ms = instant.toEpochMilliseconds()
        val hour = 3_600_000L
        return Instant.fromEpochMilliseconds(((ms / hour) + 1) * hour)
    }
}

private data class Tuple5<A, B, C, D, E>(
    val a: A,
    val b: B,
    val c: C,
    val d: D,
    val e: E,
)
