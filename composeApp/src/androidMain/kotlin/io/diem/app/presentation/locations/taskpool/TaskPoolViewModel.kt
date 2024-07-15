package io.diem.app.presentation.locations.taskpool

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.priority
import core.diem.lib.entities.plan.request.PlanResultEntry
import core.diem.lib.entities.plan.status
import core.diem.lib.presentation.locus.taskpool.TaskPool
import core.diem.lib.presentation.locus.taskpool.TaskPoolEvent
import core.diem.lib.presentation.locus.taskpool.usecases.TaskPoolUseCases
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

data class TaskPoolState(val list: List<PlanResultEntry<Plan.Task>> = emptyList())

class TaskPoolViewModel(private val usecases: TaskPoolUseCases) : TaskPool, ViewModel() {
    private val _state = mutableStateOf(TaskPoolState())
    val state: State<TaskPoolState>
        get() = _state

    private val _loadTasksJob: MutableState<Job?> = mutableStateOf(null)

    init {
        onEvent(TaskPoolEvent.LoadAllTasks)
    }


    fun requestAbstractKey(key: Any): String {
        return usecases.abstractPlanKey(key)
    }

    override fun onEvent(event: TaskPoolEvent): String {
        return with(event) {
            println(message)
            when (this) {
                TaskPoolEvent.LoadAllTasks -> loadTasks()
                is TaskPoolEvent.SearchAllTasks -> searchAllTasks(searchQuery)
                is TaskPoolEvent.HighlightTask -> highlightTask(key)
                is TaskPoolEvent.DeleteTask -> deleteTask(key)
                is TaskPoolEvent.SetTaskStatus -> setStatus(key, status)
                is TaskPoolEvent.SetTaskPriority -> setPriority(key, priority)
            }
            message
        }
    }

    private fun loadTasks() {
        _loadTasksJob.value?.cancel()
        _loadTasksJob.value =
            usecases
                .getTasks()
                .onEach { taskResults ->
                    _state.value = state.value.copy(
                        list = taskResults
                            .sortedBy { result -> result.plan.title }
                            .sortedBy { result -> result.plan.kind().ordinal }
                            .sortedBy { result -> result.plan.priority }
                            .sortedBy { result -> result.plan.status }
                    )
                }
                .launchIn(viewModelScope)
    }

    private fun searchAllTasks(searchQuery: String) {
        _loadTasksJob.value?.cancel()
        _loadTasksJob.value =
            usecases
                .searchTasks(searchQuery)
                .onEach {
                    _state.value = state.value.copy(list = it)
                }
                .launchIn(viewModelScope)
    }


    private fun deleteTask(key: Any) {
        viewModelScope.launch {
            usecases.deletePlan(key, false)
        }
    }

    private fun highlightTask(key: Any) {
        viewModelScope.launch {
            usecases.highlightPlan(key)
        }
    }

    private fun setStatus(key: Any, status: Status) {
        viewModelScope.launch {
            usecases.setPlanStatus(key, status)
        }
    }

    private fun setPriority(key: Any, priority: Priority) {
        viewModelScope.launch {
            usecases.setPlanPriority(key, priority)
        }
    }
}