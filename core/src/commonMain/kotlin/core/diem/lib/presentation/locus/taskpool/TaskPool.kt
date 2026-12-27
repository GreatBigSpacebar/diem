package core.diem.lib.presentation.locus.taskpool

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status

interface TaskPool {
    fun onEvent(event: TaskPoolEvent): String
}

sealed class TaskPoolEvent(val message: String = "") {
    data object LoadAllTasks :
        TaskPoolEvent("loading all tasks...")

    data class SearchAllTasks(val searchQuery: String) :
        TaskPoolEvent("searching for: '$searchQuery'")

    data class DeleteTask(val key: Any, val name: String) :
        TaskPoolEvent("deleting task: '$name'")

    data class HighlightTask(val key: Any, val name: String) :
        TaskPoolEvent("'$name' highlighted")

    data class UnhighlightTask(val key: Any, val name: String) :
        TaskPoolEvent("'$name' highlight removed")

    data class SetTaskStatus(val key: Any, val status: Status, val name: String) :
        TaskPoolEvent("'$name' status is now ${status.name}")

    data class SetTaskPriority(val key: Any, val priority: Priority, val name: String) :
        TaskPoolEvent("'$name' priority is now ${priority.name}")
}