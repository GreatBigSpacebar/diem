package io.diem.app.state

import core.diem.lib.entities.Priority
import core.diem.lib.entities.PriorityGroup
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Breadcrumb
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.isComplete
import core.diem.lib.entities.plan.isHighlighted
import core.diem.lib.entities.plan.priority
import core.diem.lib.entities.plan.request.PlanResultEntry
import core.diem.lib.entities.plan.status
import core.diem.lib.entities.tag.Tag
import core.diem.lib.presentation.TagManager
import core.diem.lib.presentation.locus.library.Library
import core.diem.lib.presentation.locus.library.usecases.LibraryUseCases
import core.diem.lib.presentation.locus.planviewer.PlanViewerEvent
import core.diem.lib.presentation.locus.planviewer.PlanViewerEventHandler
import core.diem.lib.presentation.locus.planviewer.usecases.PlanViewerUseCases
import core.diem.lib.presentation.locus.taskpool.TaskPool
import core.diem.lib.presentation.locus.taskpool.TaskPoolEvent
import core.diem.lib.presentation.locus.taskpool.usecases.TaskPoolUseCases
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

enum class DiemTab(val label: String) {
    TaskPool("Task Pool"),
    Library("Library"),
    Tags("Tags"),
}

enum class TaskFilter(val label: String) {
    All("All"),
    Active("Active"),
    Highlighted("Starred"),
    HighPriority("High Priority"),
    Complete("Done"),
}

enum class TaskSort(val label: String) {
    Priority("Priority"),
    Status("Status"),
    Title("Title"),
}

enum class LibraryFilter(val label: String) {
    All("All"),
    Head("Top-Level"),
    Projects("Projects"),
    Phases("Phases"),
    Groups("Groups"),
    Tasks("Tasks"),
}

data class TaskPoolUiState(
    val allTasks: List<PlanResultEntry<Plan>> = emptyList(),
    val searchQuery: String = "",
    val activeFilter: TaskFilter = TaskFilter.All,
    val sortOrder: TaskSort = TaskSort.Priority,
) {
    val totalCount: Int get() = allTasks.size
    val activeCount: Int get() = allTasks.count { !it.plan.isComplete && it.plan.status != Status.Cancelled }
    val highlightedCount: Int get() = allTasks.count { it.plan.isHighlighted }
    val completeCount: Int get() = allTasks.count { it.plan.isComplete }

    val visibleTasks: List<PlanResultEntry<Plan>>
        get() {
            val filtered = allTasks.filter { entry ->
                val plan = entry.plan
                when (activeFilter) {
                    TaskFilter.All -> true
                    TaskFilter.Active -> !plan.isComplete && plan.status != Status.Cancelled
                    TaskFilter.Highlighted -> plan.isHighlighted
                    TaskFilter.HighPriority -> plan.priority.group == PriorityGroup.High
                    TaskFilter.Complete -> plan.isComplete
                }
            }
            return when (sortOrder) {
                TaskSort.Priority -> filtered
                    .sortedBy { it.plan.title.lowercase() }
                    .sortedBy { prioritySortRank(it.plan.priority) }
                    .sortedBy { if (it.plan.isComplete) 1 else 0 }
                    .sortedBy { if (it.plan.isHighlighted && !it.plan.isComplete) 0 else 1 }
                TaskSort.Status -> filtered
                    .sortedBy { prioritySortRank(it.plan.priority) }
                    .sortedBy { it.plan.status.ordinal }
                TaskSort.Title -> filtered
                    .sortedBy { it.plan.title.substringAfter('_', it.plan.title).lowercase() }
            }
        }
}

private fun prioritySortRank(priority: Priority): Int =
    if (priority == Priority.Unassigned) 99 else priority.ordinal

class TaskPoolController(
    private val useCases: TaskPoolUseCases,
    private val scope: CoroutineScope,
) : TaskPool {

    private val _state = MutableStateFlow(TaskPoolUiState())
    val state: StateFlow<TaskPoolUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        onEvent(TaskPoolEvent.LoadAllTasks)
    }

    fun requestAbstractKey(key: Any): String = useCases.abstractPlanKey(key)

    fun setFilter(filter: TaskFilter) {
        _state.value = _state.value.copy(activeFilter = filter)
    }

    fun setSort(sort: TaskSort) {
        _state.value = _state.value.copy(sortOrder = sort)
    }

    fun createTask(title: String, onCreated: (String) -> Unit) {
        scope.launch {
            val created = useCases.createPlan(Plan.Kind.Task, title.ifBlank { "New Task" })
            onCreated(useCases.abstractPlanKey(created.key))
        }
    }

    override fun onEvent(event: TaskPoolEvent): String {
        when (event) {
            TaskPoolEvent.LoadAllTasks -> loadTasks()
            is TaskPoolEvent.SearchAllTasks -> searchTasks(event.searchQuery)
            is TaskPoolEvent.DeleteTask -> scope.launch { useCases.deletePlan(event.key, false) }
            is TaskPoolEvent.HighlightTask -> scope.launch { useCases.highlightPlan(event.key) }
            is TaskPoolEvent.UnhighlightTask -> scope.launch { useCases.removeHighlight(event.key) }
            is TaskPoolEvent.SetTaskStatus -> scope.launch { useCases.setPlanStatus(event.key, event.status) }
            is TaskPoolEvent.SetTaskPriority -> scope.launch { useCases.setPlanPriority(event.key, event.priority) }
        }
        return event.message
    }

    private fun loadTasks() {
        loadJob?.cancel()
        _state.value = _state.value.copy(searchQuery = "")
        loadJob = useCases.getTasks()
            .onEach { tasks -> _state.value = _state.value.copy(allTasks = tasks) }
            .launchIn(scope)
    }

    private fun searchTasks(query: String) {
        loadJob?.cancel()
        _state.value = _state.value.copy(searchQuery = query)
        loadJob = useCases.searchTasks(query)
            .onEach { tasks -> _state.value = _state.value.copy(allTasks = tasks) }
            .launchIn(scope)
    }
}

data class LibraryUiState(
    val filter: LibraryFilter = LibraryFilter.All,
    val plans: List<PlanResultEntry<Plan>> = emptyList(),
)

class LibraryController(
    private val useCases: LibraryUseCases,
    private val scope: CoroutineScope,
) : Library {

    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        setFilter(LibraryFilter.All)
    }

    fun requestAbstractKey(key: Any): String = useCases.abstractPlanKey(key)

    fun setFilter(filter: LibraryFilter) {
        loadJob?.cancel()
        _state.value = _state.value.copy(filter = filter)
        val flow = when (filter) {
            LibraryFilter.All -> useCases.getAllPlans()
            LibraryFilter.Head -> useCases.getHeadPlans()
            LibraryFilter.Projects -> useCases.getProjects()
            LibraryFilter.Tasks -> useCases.getTasks()
            LibraryFilter.Phases -> useCases.getAllPlans()
            LibraryFilter.Groups -> useCases.getAllPlans()
        }
        loadJob = flow
            .onEach { items ->
                val refined = when (filter) {
                    LibraryFilter.Phases -> items.filter { it.plan.kind() == Plan.Kind.Phase }
                    LibraryFilter.Groups -> items.filter { it.plan.kind() == Plan.Kind.Group }
                    else -> items
                }.sortedBy { it.plan.kind().ordinal }
                _state.value = _state.value.copy(plans = refined)
            }
            .launchIn(scope)
    }

    fun createPlan(kind: Plan.Kind, title: String, onCreated: (String) -> Unit) {
        scope.launch {
            val defaultName = when (kind) {
                Plan.Kind.Project -> "New Project"
                Plan.Kind.Phase -> "New Phase"
                Plan.Kind.Group -> "New Group"
                Plan.Kind.Task, Plan.Kind.Generic -> "New Task"
            }
            val created = useCases.createPlan(kind, title.ifBlank { defaultName })
            onCreated(useCases.abstractPlanKey(created.key))
        }
    }

    fun deletePlan(key: Any) = scope.launch { useCases.deletePlan(key, false) }
    fun toggleHighlight(key: Any, highlighted: Boolean) = scope.launch {
        if (highlighted) useCases.removeHighlight(key) else useCases.highlightPlan(key)
    }
    fun setStatus(key: Any, status: Status) = scope.launch { useCases.setPlanStatus(key, status) }
    fun setPriority(key: Any, priority: Priority) = scope.launch { useCases.setPlanPriority(key, priority) }
}

data class TagsUiState(
    val tags: List<Tag> = emptyList(),
    val categories: List<Tag> = emptyList(),
    val searchQuery: String = "",
)

class TagsController(
    private val tagManager: TagManager,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(TagsUiState())
    val state: StateFlow<TagsUiState> = _state.asStateFlow()

    init {
        tagManager.tags
            .onEach { list -> _state.value = _state.value.copy(tags = list.sortedBy { it.simpleName }) }
            .launchIn(scope)
        tagManager.categories
            .onEach { list -> _state.value = _state.value.copy(categories = list.sortedBy { it.simpleName }) }
            .launchIn(scope)
    }

    fun setSearch(query: String) {
        _state.value = _state.value.copy(searchQuery = query)
    }

    fun createTag(name: String) {
        if (name.isBlank()) return
        scope.launch { tagManager.createTag(name) }
    }

    fun createCategory(name: String) {
        if (name.isBlank()) return
        scope.launch { tagManager.createCategory(name) }
    }

    fun renameTag(oldTag: String, newName: String) {
        if (newName.isBlank()) return
        scope.launch { tagManager.renameTag(oldTag, newName) }
    }

    fun deleteTag(tag: String) {
        scope.launch { tagManager.deleteTag(tag) }
    }
}

data class PlanViewerUiState(
    val entry: PlanResultEntry<Plan>? = null,
    val breadcrumbs: List<Breadcrumb> = emptyList(),
    val availableTags: List<Tag> = emptyList(),
    val availableCategories: List<Tag> = emptyList(),
    val isMissing: Boolean = false,
)

class PlanViewerController(
    private val useCases: PlanViewerUseCases,
    private val tagManager: TagManager,
    private val scope: CoroutineScope,
) : PlanViewerEventHandler {

    private val _state = MutableStateFlow(PlanViewerUiState())
    val state: StateFlow<PlanViewerUiState> = _state.asStateFlow()

    private var watchJob: Job? = null
    private var activeKey: Any? = null

    init {
        tagManager.tags
            .onEach { tags -> _state.value = _state.value.copy(availableTags = tags.sortedBy { it.simpleName }) }
            .launchIn(scope)
        tagManager.categories
            .onEach { cats -> _state.value = _state.value.copy(availableCategories = cats.sortedBy { it.simpleName }) }
            .launchIn(scope)
    }

    fun openPlan(abstractKey: String?) {
        watchJob?.cancel()
        if (abstractKey == null) {
            activeKey = null
            _state.value = _state.value.copy(entry = null, breadcrumbs = emptyList(), isMissing = false)
            return
        }
        val key = useCases.restorePlanKey(abstractKey)
        activeKey = key
        watchJob = useCases.watchPlanByKey(key)
            .onEach { result ->
                if (result == null) {
                    _state.value = _state.value.copy(entry = null, breadcrumbs = emptyList(), isMissing = true)
                } else {
                    val trail = useCases.getBreadcrumbTrailOf(result.key).getAll()
                    _state.value = _state.value.copy(entry = result, breadcrumbs = trail, isMissing = false)
                }
            }
            .launchIn(scope)
    }

    fun createAndAddTag(name: String) {
        val key = activeKey ?: return
        val clean = name.trim()
        if (clean.isEmpty()) return
        scope.launch {
            val created = tagManager.createTag(clean)
            useCases.addTagsToPlan(key, created.tag)
        }
    }

    fun createAndSetCategory(name: String) {
        val key = activeKey ?: return
        val clean = name.trim()
        if (clean.isEmpty()) return
        scope.launch {
            tagManager.createCategory(clean)
            useCases.updatePlanCategory(key, clean)
        }
    }

    override fun onEvent(event: PlanViewerEvent) {
        val key = activeKey
        when (event) {
            PlanViewerEvent.LoadPlan -> key?.let { openPlan(useCases.abstractPlanKey(it)) }
            PlanViewerEvent.HighlightPlan -> key?.let { scope.launch { useCases.highlightPlan(it) } }
            PlanViewerEvent.RemoveHighlight -> key?.let { scope.launch { useCases.removeHighlight(it) } }
            PlanViewerEvent.ClearTags -> key?.let { scope.launch { useCases.clearPlanTags(it) } }
            is PlanViewerEvent.ConvertPlan -> key?.let { scope.launch { useCases.convertPlan(it, event.kind, false) } }
            is PlanViewerEvent.CreatePlan -> scope.launch {
                val created = useCases.createPlan(event.kind, event.title)
                openPlan(useCases.abstractPlanKey(created.key))
            }
            is PlanViewerEvent.DeletePlan -> key?.let { scope.launch { useCases.deletePlan(it, event.recursive) } }
            is PlanViewerEvent.AddTag -> key?.let { scope.launch { useCases.addTagsToPlan(it, event.tag) } }
            is PlanViewerEvent.RemoveTag -> key?.let { scope.launch { useCases.removeTagsFromPlan(it, event.tag) } }
            is PlanViewerEvent.SetTitle -> key?.let { scope.launch { useCases.updatePlanTitle(it, event.title) } }
            is PlanViewerEvent.SetNote -> key?.let { scope.launch { useCases.updatePlanNote(it, event.note) } }
            is PlanViewerEvent.SetPriority -> key?.let { scope.launch { useCases.setPlanPriority(it, event.priority) } }
            is PlanViewerEvent.SetStatus -> key?.let { scope.launch { useCases.setPlanStatus(it, event.status) } }
            is PlanViewerEvent.SetCategory -> key?.let { scope.launch { useCases.updatePlanCategory(it, event.category) } }
        }
    }
}
