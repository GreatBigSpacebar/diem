package core.diem.lib

import core.diem.lib.domain.TaskTreeRules
import core.diem.lib.domain.ValidationResult
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.model.Dependency
import core.diem.lib.model.Recurrence
import core.diem.lib.model.RecurrenceFrequency
import core.diem.lib.model.Task
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class TaskTreeAndDependencyTest {

    private val t0 = Instant.parse("2026-12-28T09:00:00Z")

    private fun task(
        id: String,
        parentId: String? = null,
        status: Status = Status.Active,
        dependsOn: List<Dependency> = emptyList(),
        safeHoursFromNow: Long? = null,
        dueHoursFromNow: Long? = null,
        estimateMinutes: Long? = 60,
        recurrence: Recurrence? = null,
    ) = Task(
        id = id,
        workspaceId = "ws_1",
        title = id,
        parentId = parentId,
        status = status,
        priority = Priority.Major,
        dependsOn = dependsOn,
        safeBy = safeHoursFromNow?.let { t0 + it.hours },
        dueBy = dueHoursFromNow?.let { t0 + it.hours },
        estimate = estimateMinutes?.minutes,
        recurrence = recurrence,
    )

    @Test
    fun parentCompletionAndCancellationAreComputedFromChildren() {
        val parent = task("p")
        val c1 = task("c1", parentId = "p", status = Status.Complete)
        val c2 = task("c2", parentId = "p", status = Status.Cancelled)
        val map = listOf(parent, c1, c2).associateBy { it.id }
        val children = TaskTreeRules.childrenMap(map.values)

        assertEquals(Status.Complete, TaskTreeRules.effectiveStatus("p", map, children))
        val progress = TaskTreeRules.progressOf("p", map, children)
        assertEquals(1, progress?.completed)
        assertEquals(1, progress?.total)
        assertNull(TaskTreeRules.progressOf("c1", map, children))

        val allCancelled = listOf(
            parent,
            c1.copy(status = Status.Cancelled),
            c2,
        ).associateBy { it.id }
        val cancelledChildren = TaskTreeRules.childrenMap(allCancelled.values)
        assertEquals(Status.Cancelled, TaskTreeRules.effectiveStatus("p", allCancelled, cancelledChildren))
    }

    @Test
    fun childInheritsEarliestAncestorDeadline() {
        val parent = task("p", safeHoursFromNow = 5, dueHoursFromNow = 8)
        val child = task("c", parentId = "p", safeHoursFromNow = 10, dueHoursFromNow = 12)
        val map = listOf(parent, child).associateBy { it.id }

        val effective = TaskTreeRules.effectiveDeadlines("c", map)
        assertEquals(t0 + 5.hours, effective.safeBy)
        assertEquals(t0 + 8.hours, effective.dueBy)
    }

    @Test
    fun safeDeadlineAfterDueDeadlineIsRejected() {
        assertIs<ValidationResult.Invalid>(
            TaskTreeRules.validateTaskDeadlines(t0 + 5.hours, t0 + 2.hours),
        )
        assertIs<ValidationResult.Valid>(
            TaskTreeRules.validateTaskDeadlines(t0 + 2.hours, t0 + 5.hours),
        )
    }

    @Test
    fun movingTaskUnderDescendantIsRejected() {
        val a = task("a")
        val b = task("b", parentId = "a")
        val c = task("c", parentId = "b")
        val map = listOf(a, b, c).associateBy { it.id }
        val children = TaskTreeRules.childrenMap(map.values)

        assertIs<ValidationResult.Invalid>(TaskTreeRules.validateReparent("a", "c", map, children))
        assertIs<ValidationResult.Invalid>(TaskTreeRules.validateReparent("a", "a", map, children))
        assertIs<ValidationResult.Valid>(TaskTreeRules.validateReparent("c", "a", map, children))
    }

    @Test
    fun dependencyReleaseOnCancelAndParentExpansion() {
        val a1 = task("a1", status = Status.Cancelled)
        val bDefault = task("b", dependsOn = listOf(Dependency("a1", releaseOnCancel = false)))
        val bRelease = task("b2", dependsOn = listOf(Dependency("a1", releaseOnCancel = true)))
        val map = listOf(a1, bDefault, bRelease).associateBy { it.id }
        val children = TaskTreeRules.childrenMap(map.values)

        assertTrue(TaskTreeRules.isBlocked("b", map, children))
        assertFalse(TaskTreeRules.isBlocked("b2", map, children))
    }

    @Test
    fun dependencyCyclesParentChildAndSeriesIsolationRejected() {
        val a = task("a", dependsOn = listOf(Dependency("b")))
        val b = task("b")
        val childOfA = task("ca", parentId = "a")
        val seriesRoot = task("s", recurrence = Recurrence(RecurrenceFrequency.DAILY))
        val seriesChild = task("sc", parentId = "s")
        val outside = task("out")
        val map = listOf(a, b, childOfA, seriesRoot, seriesChild, outside).associateBy { it.id }
        val children = TaskTreeRules.childrenMap(map.values)

        assertIs<ValidationResult.Invalid>(TaskTreeRules.validateAddDependency("b", "a", map, children))
        assertIs<ValidationResult.Invalid>(TaskTreeRules.validateAddDependency("a", "ca", map, children))
        assertIs<ValidationResult.Invalid>(TaskTreeRules.validateAddDependency("ca", "a", map, children))
        assertIs<ValidationResult.Invalid>(TaskTreeRules.validateAddDependency("sc", "out", map, children))
        assertIs<ValidationResult.Invalid>(TaskTreeRules.validateAddDependency("out", "s", map, children))
    }

    @Test
    fun inheritedDeadlineSubtractsDownstreamEstimate() {
        val a = task("a", estimateMinutes = 60)
        val b = task(
            "b",
            dependsOn = listOf(Dependency("a", inheritDeadline = true)),
            safeHoursFromNow = 4,
            dueHoursFromNow = 6,
            estimateMinutes = 60,
        )
        val map = listOf(a, b).associateBy { it.id }
        val effA = TaskTreeRules.effectiveDeadlines("a", map)
        assertEquals(t0 + 3.hours, effA.safeBy)
        assertEquals(t0 + 5.hours, effA.dueBy)
    }

    @Test
    fun repeatingTaskRequiresStartDateAndSubtasksCannotHaveOwnRecurrence() {
        val missingStart = task("s_no_start", recurrence = Recurrence(RecurrenceFrequency.DAILY))
        assertIs<ValidationResult.Invalid>(TaskTreeRules.validateTask(missingStart, mapOf("s_no_start" to missingStart)))

        val parent = task("p_rep", recurrence = Recurrence(RecurrenceFrequency.WEEKLY)).copy(startsAt = t0)
        val badChild = task("c_rep", parentId = "p_rep", recurrence = Recurrence(RecurrenceFrequency.DAILY)).copy(startsAt = t0)
        val map = mapOf(parent.id to parent, badChild.id to badChild)
        val children = TaskTreeRules.childrenMap(map.values)

        assertIs<ValidationResult.Invalid>(TaskTreeRules.validateTask(badChild, map))
        val otherChild = task("other_rep", recurrence = Recurrence(RecurrenceFrequency.DAILY)).copy(startsAt = t0)
        val map2 = map + (otherChild.id to otherChild)
        assertIs<ValidationResult.Invalid>(
            TaskTreeRules.validateReparent(otherChild.id, parent.id, map2, TaskTreeRules.childrenMap(map2.values)),
        )
        assertIs<ValidationResult.Valid>(TaskTreeRules.validateTask(parent, map))
        assertTrue(children[parent.id]?.size == 1)
    }

    @Test
    fun deadlineInheritanceExpandsThroughParentDependencies() {
        val parent = task("p")
        val leaf = task("leaf", parentId = "p", estimateMinutes = 30)
        val downstream = task(
            "b",
            dependsOn = listOf(Dependency("p", inheritDeadline = true)),
            safeHoursFromNow = 5,
            dueHoursFromNow = 7,
            estimateMinutes = 60,
        )
        val map = listOf(parent, leaf, downstream).associateBy { it.id }
        val effLeaf = TaskTreeRules.effectiveDeadlines("leaf", map)
        assertEquals(t0 + 4.hours, effLeaf.safeBy)
        assertEquals(t0 + 6.hours, effLeaf.dueBy)
    }
}
