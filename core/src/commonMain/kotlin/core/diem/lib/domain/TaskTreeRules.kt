package core.diem.lib.domain

import core.diem.lib.entities.Status
import core.diem.lib.model.Dependency
import core.diem.lib.model.ItemId
import core.diem.lib.model.OccurrenceState
import core.diem.lib.model.Task
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class ProgressFraction(
    val completed: Int,
    val total: Int,
) {
    val ratio: Float get() = if (total == 0) 0f else completed.toFloat() / total.toFloat()
    val label: String get() = "$completed/$total"
}

data class EffectiveDeadlines(
    val safeBy: Instant?,
    val dueBy: Instant?,
) {
    val hasAny: Boolean get() = safeBy != null || dueBy != null
}

data class InheritanceSuggestion(
    val predecessorTaskId: ItemId,
    val dependentTaskId: ItemId,
    val suggestedSafeBy: Instant?,
    val suggestedDueBy: Instant?,
)

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val reason: String) : ValidationResult
}

/**
 * Pure domain rules for Task trees, computed completion/progress, effective deadlines,
 * dependency validation, cycle detection, and deadline inheritance.
 */
object TaskTreeRules {

    fun childrenMap(tasks: Collection<Task>): Map<ItemId, List<Task>> =
        tasks.filter { it.parentId != null }.groupBy { it.parentId!! }

    fun isLeaf(taskId: ItemId, childrenByParent: Map<ItemId, List<Task>>): Boolean =
        childrenByParent[taskId].isNullOrEmpty()

    fun isParent(taskId: ItemId, childrenByParent: Map<ItemId, List<Task>>): Boolean =
        !childrenByParent[taskId].isNullOrEmpty()

    /**
     * Computed status for a task:
     * - Leaf: stored status (unless marked skipped in occurrence state -> Complete).
     * - Parent:
     *   - If all children are Cancelled -> Cancelled.
     *   - Else if all non-cancelled children are Complete -> Complete.
     *   - Else if any child is Active -> Active, else Waiting/OnHold fallback.
     * Never stored on the parent.
     */
    fun effectiveStatus(
        taskId: ItemId,
        tasksById: Map<ItemId, Task>,
        childrenByParent: Map<ItemId, List<Task>>,
        skippedTaskIds: Set<ItemId> = emptySet(),
        visited: Set<ItemId> = emptySet(),
    ): Status {
        val task = tasksById[taskId] ?: return Status.Unassigned
        if (taskId in visited) return task.status
        val children = childrenByParent[taskId]
        if (children.isNullOrEmpty()) {
            return if (taskId in skippedTaskIds) Status.Complete else task.status
        }
        val nextVisited = visited + taskId
        val childStatuses = children.map {
            effectiveStatus(it.id, tasksById, childrenByParent, skippedTaskIds, nextVisited)
        }
        if (childStatuses.all { it == Status.Cancelled }) return Status.Cancelled
        val nonCancelled = childStatuses.filter { it != Status.Cancelled }
        if (nonCancelled.all { it == Status.Complete }) return Status.Complete
        if (nonCancelled.any { it == Status.Active }) return Status.Active
        if (nonCancelled.any { it == Status.OnHold }) return Status.OnHold
        return Status.Waiting
    }

    /**
     * Completed leaf tasks divided by all non-cancelled leaf tasks under a parent.
     * Returns null for leaf tasks (progress is shown only on parents).
     */
    fun progressOf(
        taskId: ItemId,
        tasksById: Map<ItemId, Task>,
        childrenByParent: Map<ItemId, List<Task>>,
        skippedTaskIds: Set<ItemId> = emptySet(),
    ): ProgressFraction? {
        if (!isParent(taskId, childrenByParent)) return null
        val leaves = collectDescendantLeaves(taskId, childrenByParent)
        val nonCancelled = leaves.filter {
            effectiveStatus(it.id, tasksById, childrenByParent, skippedTaskIds) != Status.Cancelled
        }
        val completed = nonCancelled.count {
            effectiveStatus(it.id, tasksById, childrenByParent, skippedTaskIds) == Status.Complete
        }
        return ProgressFraction(completed = completed, total = nonCancelled.size)
    }

    fun collectDescendantLeaves(
        taskId: ItemId,
        childrenByParent: Map<ItemId, List<Task>>,
        visited: Set<ItemId> = emptySet(),
    ): List<Task> {
        if (taskId in visited) return emptyList()
        val children = childrenByParent[taskId].orEmpty()
        if (children.isEmpty()) return emptyList()
        val nextVisited = visited + taskId
        return children.flatMap { child ->
            if (isLeaf(child.id, childrenByParent)) listOf(child)
            else collectDescendantLeaves(child.id, childrenByParent, nextVisited)
        }
    }

    fun collectAncestors(taskId: ItemId, tasksById: Map<ItemId, Task>): List<Task> {
        val result = mutableListOf<Task>()
        val visited = mutableSetOf(taskId)
        var current = tasksById[taskId]?.parentId
        while (current != null && visited.add(current)) {
            val parent = tasksById[current] ?: break
            result.add(parent)
            current = parent.parentId
        }
        return result
    }

    fun collectDescendants(
        taskId: ItemId,
        childrenByParent: Map<ItemId, List<Task>>,
    ): Set<ItemId> {
        val result = mutableSetOf<ItemId>()
        val queue = ArrayDeque<ItemId>()
        queue.add(taskId)
        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            for (child in childrenByParent[curr].orEmpty()) {
                if (result.add(child.id)) queue.add(child.id)
            }
        }
        return result
    }

    /**
     * Effective deadline of a task: earliest of its own and its ancestors',
     * plus automatic/inherited deadlines from dependent tasks (when inheritDeadline = true).
     */
    fun effectiveDeadlines(
        taskId: ItemId,
        tasksById: Map<ItemId, Task>,
        defaultEstimate: Duration = 30.minutes,
        visited: Set<ItemId> = emptySet(),
    ): EffectiveDeadlines {
        val task = tasksById[taskId] ?: return EffectiveDeadlines(null, null)
        if (taskId in visited) return EffectiveDeadlines(task.safeBy, task.dueBy)
        val nextVisited = visited + taskId

        var safe = task.safeBy
        var due = task.dueBy

        // Ancestor deadlines tighten child deadlines
        for (ancestor in collectAncestors(taskId, tasksById)) {
            safe = minInstant(safe, ancestor.safeBy)
            due = minInstant(due, ancestor.dueBy)
        }

        // Inherited deadlines from downstream tasks that depend on this task (directly or via parent)
        val childrenByParent = childrenMap(tasksById.values)
        for (candidate in tasksById.values) {
            if (candidate.id == taskId) continue
            val dep = effectiveDependencies(candidate.id, tasksById, childrenByParent)
                .firstOrNull { it.taskId == taskId && it.inheritDeadline }
                ?: continue
            val downstream = effectiveDeadlines(candidate.id, tasksById, defaultEstimate, nextVisited)
            val downstreamEstimate = candidate.effectiveEstimate(defaultEstimate)
            if (downstream.safeBy != null) {
                safe = minInstant(safe, downstream.safeBy - downstreamEstimate)
            }
            if (downstream.dueBy != null) {
                due = minInstant(due, downstream.dueBy - downstreamEstimate)
            }
        }

        // Keep safe <= due if both exist
        if (safe != null && due != null && safe > due) {
            safe = due
        }
        return EffectiveDeadlines(safeBy = safe, dueBy = due)
    }

    /**
     * Expands effective dependencies for a task:
     * - Parent dependencies apply to all its subtasks.
     * - Depending on a parent means depending on all its leaf subtasks.
     */
    fun effectiveDependencies(
        taskId: ItemId,
        tasksById: Map<ItemId, Task>,
        childrenByParent: Map<ItemId, List<Task>>,
    ): List<Dependency> {
        val task = tasksById[taskId] ?: return emptyList()
        val rawDeps = buildList {
            addAll(task.dependsOn)
            collectAncestors(taskId, tasksById).forEach { addAll(it.dependsOn) }
        }
        val expanded = linkedMapOf<ItemId, Dependency>()
        for (dep in rawDeps) {
            val leaves = collectDescendantLeaves(dep.taskId, childrenByParent)
            if (leaves.isEmpty()) {
                expanded[dep.taskId] = dep
            } else {
                for (leaf in leaves) {
                    if (leaf.id != taskId) {
                        expanded[leaf.id] = dep.copy(taskId = leaf.id)
                    }
                }
            }
        }
        return expanded.values.toList()
    }

    /**
     * True while any dependency is unfinished.
     * - Skipped occurrence counts as finished.
     * - Cancelled releases only if dep.releaseOnCancel == true.
     */
    fun isBlocked(
        taskId: ItemId,
        tasksById: Map<ItemId, Task>,
        childrenByParent: Map<ItemId, List<Task>>,
        skippedTaskIds: Set<ItemId> = emptySet(),
    ): Boolean = blockingTaskIds(taskId, tasksById, childrenByParent, skippedTaskIds).isNotEmpty()

    fun blockingTaskIds(
        taskId: ItemId,
        tasksById: Map<ItemId, Task>,
        childrenByParent: Map<ItemId, List<Task>>,
        skippedTaskIds: Set<ItemId> = emptySet(),
    ): List<ItemId> {
        val deps = effectiveDependencies(taskId, tasksById, childrenByParent)
        return deps.mapNotNull { dep ->
            val st = effectiveStatus(dep.taskId, tasksById, childrenByParent, skippedTaskIds)
            val satisfied = when {
                dep.taskId in skippedTaskIds -> true
                st == Status.Complete -> true
                st == Status.Cancelled && dep.releaseOnCancel -> true
                else -> false
            }
            if (satisfied) null else dep.taskId
        }
    }

    fun validateTaskDeadlines(safeBy: Instant?, dueBy: Instant?): ValidationResult {
        if (safeBy != null && dueBy != null && safeBy > dueBy) {
            return ValidationResult.Invalid("Risk-free deadline cannot be later than hard deadline.")
        }
        return ValidationResult.Valid
    }

    fun validateTask(
        task: Task,
        tasksById: Map<ItemId, Task>,
    ): ValidationResult {
        val deadlineCheck = validateTaskDeadlines(task.safeBy, task.dueBy)
        if (deadlineCheck is ValidationResult.Invalid) return deadlineCheck
        if (task.recurrence != null) {
            if (task.startsAt == null) {
                return ValidationResult.Invalid("A repeating task requires a start date.")
            }
            val repeatingAncestor = collectAncestors(task.id, tasksById).firstOrNull { it.recurrence != null }
            if (repeatingAncestor != null) {
                return ValidationResult.Invalid("Subtasks of a repeating task cannot have their own repetition rule.")
            }
        }
        return ValidationResult.Valid
    }

    fun validateReparent(
        taskId: ItemId,
        newParentId: ItemId?,
        tasksById: Map<ItemId, Task>,
        childrenByParent: Map<ItemId, List<Task>>,
    ): ValidationResult {
        if (newParentId == null) return ValidationResult.Valid
        if (newParentId == taskId) {
            return ValidationResult.Invalid("A task cannot be its own parent.")
        }
        val descendants = collectDescendants(taskId, childrenByParent)
        if (newParentId in descendants) {
            return ValidationResult.Invalid("Cannot move a task under one of its own descendants.")
        }
        if (newParentId !in tasksById) {
            return ValidationResult.Invalid("Selected parent task does not exist.")
        }
        val task = tasksById[taskId]
        val parentHasRecurrence = tasksById[newParentId]?.recurrence != null ||
            collectAncestors(newParentId, tasksById).any { it.recurrence != null }
        if (task?.recurrence != null && parentHasRecurrence) {
            return ValidationResult.Invalid("A repeating task cannot be moved under another repeating task.")
        }
        return ValidationResult.Valid
    }

    fun validateAddDependency(
        dependentId: ItemId,
        prerequisiteId: ItemId,
        tasksById: Map<ItemId, Task>,
        childrenByParent: Map<ItemId, List<Task>>,
    ): ValidationResult {
        if (dependentId == prerequisiteId) {
            return ValidationResult.Invalid("A task cannot depend on itself.")
        }
        val dependent = tasksById[dependentId]
            ?: return ValidationResult.Invalid("Task not found.")
        val prerequisite = tasksById[prerequisiteId]
            ?: return ValidationResult.Invalid("Prerequisite task not found.")

        // Reject parent-child dependencies in either direction
        val depAncestors = collectAncestors(dependentId, tasksById).map { it.id }.toSet()
        val depDescendants = collectDescendants(dependentId, childrenByParent)
        if (prerequisiteId in depAncestors || prerequisiteId in depDescendants) {
            return ValidationResult.Invalid("A task cannot depend on its own parent or subtask.")
        }

        // Repeating series isolation rule:
        // Repeating series (or subtasks of one) cannot depend on outside tasks, and vice versa.
        val depSeriesRoot = seriesRootOf(dependent, tasksById)
        val preSeriesRoot = seriesRootOf(prerequisite, tasksById)
        if ((depSeriesRoot != null || preSeriesRoot != null) && depSeriesRoot != preSeriesRoot) {
            return ValidationResult.Invalid("Repeating series tasks can only depend on tasks within the same series.")
        }

        // Reject cycles: prerequisite must not (transitively) depend on dependent
        if (wouldCreateDependencyCycle(dependentId, prerequisiteId, tasksById, childrenByParent)) {
            return ValidationResult.Invalid("This dependency would create a cycle.")
        }

        return ValidationResult.Valid
    }

    private fun seriesRootOf(task: Task, tasksById: Map<ItemId, Task>): ItemId? {
        if (task.recurrence != null) return task.id
        return collectAncestors(task.id, tasksById).firstOrNull { it.recurrence != null }?.id
    }

    fun wouldCreateDependencyCycle(
        dependentId: ItemId,
        prerequisiteId: ItemId,
        tasksById: Map<ItemId, Task>,
        childrenByParent: Map<ItemId, List<Task>>,
    ): Boolean {
        val visited = mutableSetOf<ItemId>()
        val queue = ArrayDeque<ItemId>()
        queue.add(prerequisiteId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current == dependentId) return true
            if (!visited.add(current)) continue
            val deps = effectiveDependencies(current, tasksById, childrenByParent)
            deps.forEach { queue.add(it.taskId) }
        }
        return false
    }

    /**
     * Checks if adding a dependency from dependentId -> prerequisiteId warrants a deadline-inheritance prompt.
     */
    fun checkDeadlineInheritance(
        dependentId: ItemId,
        prerequisiteId: ItemId,
        tasksById: Map<ItemId, Task>,
        defaultEstimate: Duration = 30.minutes,
    ): InheritanceSuggestion? {
        val dependent = tasksById[dependentId] ?: return null
        val depDeadlines = effectiveDeadlines(dependentId, tasksById, defaultEstimate)
        if (!depDeadlines.hasAny) return null
        val preDeadlines = effectiveDeadlines(prerequisiteId, tasksById, defaultEstimate)
        val est = dependent.effectiveEstimate(defaultEstimate)
        val requiredSafe = depDeadlines.safeBy?.minus(est)
        val requiredDue = depDeadlines.dueBy?.minus(est)

        val safeNeedsUpdate = requiredSafe != null && (preDeadlines.safeBy == null || preDeadlines.safeBy > requiredSafe)
        val dueNeedsUpdate = requiredDue != null && (preDeadlines.dueBy == null || preDeadlines.dueBy > requiredDue)
        if (!safeNeedsUpdate && !dueNeedsUpdate) return null
        return InheritanceSuggestion(
            predecessorTaskId = prerequisiteId,
            dependentTaskId = dependentId,
            suggestedSafeBy = if (safeNeedsUpdate) requiredSafe else preDeadlines.safeBy,
            suggestedDueBy = if (dueNeedsUpdate) requiredDue else preDeadlines.dueBy,
        )
    }

    fun skippedIdsFromStates(states: Collection<OccurrenceState>): Set<ItemId> =
        states.filter { it.skipped }.map { it.seriesId }.toSet()

    private fun minInstant(a: Instant?, b: Instant?): Instant? = when {
        a == null -> b
        b == null -> a
        a <= b -> a
        else -> b
    }
}
