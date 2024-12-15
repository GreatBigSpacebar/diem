/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.presentation.locations.planviewer

import android.util.Log
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.Plan.Companion.simpleTitle
import core.diem.lib.entities.plan.category
import core.diem.lib.entities.plan.dsl.NewPlan
import core.diem.lib.entities.plan.genericTags
import core.diem.lib.entities.plan.priority
import core.diem.lib.entities.plan.request.PlanResultEntry
import core.diem.lib.entities.plan.status
import core.diem.lib.entities.tag.Tag
import core.diem.lib.presentation.locus.planviewer.PlanViewerEvent
import core.diem.lib.presentation.locus.planviewer.PlanViewerEventHandler
import core.diem.lib.presentation.locus.planviewer.usecases.PlanViewerUseCases
import io.diem.app.presentation.locations.planviewer.PlanViewerLocationTokens.OptionalParameters.OBJECT_ID_ARGUMENT_KEY
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch


data class PlanViewerState(
    val result: PlanResultEntry<Plan> = PlanResultEntry(0, NewPlan.task()),
    val titleValue: String = result.plan.simpleTitle,
    val noteValue: String = result.plan.note,
    val priority: Priority = result.plan.priority,
    val status: Status = result.plan.status,
    val tags: List<Tag> = result.plan.genericTags,
    val category: Tag.Category? = result.plan.category,
)

class PlanViewerViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val useCases: PlanViewerUseCases,
) : PlanViewerEventHandler, ViewModel() {

    private val _state: MutableState<PlanViewerState> = mutableStateOf(PlanViewerState())
    val state: State<PlanViewerState>
        get() = _state


    private val key
        get() = state.value.result.key
    private val loadPlanJob: MutableState<Job?> = mutableStateOf(null)

    init {
        val abstractKey = savedStateHandle.get<String?>(OBJECT_ID_ARGUMENT_KEY)
        if (abstractKey == null) {
            createPlan(Plan.Kind.Task, "New Task")
        } else {
            val realOid = useCases.restorePlanKey(abstractKey)
            loadPlan(realOid)
        }
    }


    override fun onEvent(event: PlanViewerEvent) {
        Log.d(PlanViewerEventHandler::class.simpleName, "onEvent: ${event.message}")
        fun notDone() = print(">not done\n")
        when (event) {
            is PlanViewerEvent.LoadPlan -> loadPlan(key)
            is PlanViewerEvent.DeletePlan -> {
                viewModelScope.launch {
                    deletePlan(event.recursive)
                }
            }

            is PlanViewerEvent.ConvertPlan -> {
                useCases
                notDone() /*TODO("Not Ready")*/
            }

            is PlanViewerEvent.AddTag -> {
                notDone() /*TODO("Not Ready")*/
            }

            is PlanViewerEvent.RemoveTag -> {
                notDone() /*TODO("Not Ready")*/
            }

            is PlanViewerEvent.ClearTags -> {
                notDone() /*TODO("Not Ready")*/
            }

            is PlanViewerEvent.HighlightPlan -> viewModelScope.launch {
                highlightPlan()
            }

            PlanViewerEvent.RemoveHighlight -> viewModelScope.launch {
                removeHighlight()
            }

            is PlanViewerEvent.SetNote -> viewModelScope.launch { setNote(event.note) }
            is PlanViewerEvent.SetPriority -> viewModelScope.launch {
                setPriority(event.priority)
            }

            is PlanViewerEvent.SetStatus -> viewModelScope.launch { setStatus(event.status) }
            is PlanViewerEvent.SetTitle -> viewModelScope.launch {
                setTitle(event.title)
            }


            is PlanViewerEvent.SetCategory -> {
                notDone() /*TODO("Not Ready")*/
            }

            is PlanViewerEvent.CreatePlan -> {
                createPlan(event.kind, event.title)
            }
        }
    }

    private fun reload() = loadPlan(key)

    private suspend fun setTitle(title: String) {
        useCases.updatePlanTitle(key, title)
        reload()
    }

    private suspend fun setNote(note: String) {
        useCases.updatePlanNote(key, note)
        reload()
    }

    private suspend fun setPriority(priority: Priority) {
        useCases.setPlanPriority(key, priority)
        reload()
    }

    private suspend fun setStatus(status: Status) {
        useCases.setPlanStatus(key, status)
        reload()
    }

    private suspend fun highlightPlan() {
        useCases.highlightPlan(key)
    }

    private suspend fun removeHighlight() = useCases.removeHighlight(key)

    private suspend fun deletePlan(recursive: Boolean) = useCases.deletePlan(key, recursive)

    private fun loadPlan(key: Any) {
        loadPlanJob.value?.cancel()
        loadPlanJob.value =
            useCases
                .watchPlanByKey(key)
                .onEach { result ->
                    result?.let {
                        _state.value = state.value.copy(result = it)
                    }
                }
                .launchIn(viewModelScope)

    }

    private fun createPlan(kind: Plan.Kind, title: String) {
        loadPlanJob.value?.cancel()
        loadPlanJob.value = viewModelScope.launch {
            useCases
                .createPlan(kind, title)
                .let {
                    _state.value = state.value.copy(result = it)
                }
        }

    }

    private fun push(timeOutMillis: Long = 0L, block: suspend CoroutineScope.() -> Unit) {
        viewModelScope.launch {
            block()
        }
    }
}