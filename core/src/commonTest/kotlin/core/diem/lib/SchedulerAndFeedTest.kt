package core.diem.lib

import core.diem.lib.domain.FeedGroup
import core.diem.lib.domain.FeedRanker
import core.diem.lib.domain.ProblemKind
import core.diem.lib.domain.ScheduleInput
import core.diem.lib.domain.SchedulerEngine
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.model.Block
import core.diem.lib.model.Dependency
import core.diem.lib.model.Event
import core.diem.lib.model.Filter
import core.diem.lib.model.ItemType
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.Strength
import core.diem.lib.model.Task
import core.diem.lib.model.TimeSpan
import core.diem.lib.model.Window
import core.diem.lib.model.mergePresets
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class SchedulerAndFeedTest {

    private val now = Instant.parse("2026-12-28T09:00:00Z")

    @Test
    fun mergePresetsUsesStricterLimitsAndDisabledReturnsEmpty() {
        val p1 = SchedulerPreset(id = "p1", name = "A", enabled = true, bufferMinutes = 5, maxDailyHours = 8)
        val p2 = SchedulerPreset(id = "p2", name = "B", enabled = true, bufferMinutes = 15, maxDailyHours = 4)
        val merged = mergePresets(listOf(p1, p2), emptyList())
        assertTrue(merged.enabled)
        assertEquals(15, merged.bufferMinutes)
        assertEquals(4, merged.maxDailyHours)

        val disabled = mergePresets(listOf(p1.copy(enabled = false)), emptyList())
        assertFalse(disabled.enabled)
    }

    @Test
    fun deterministicScheduleHonorsFreeEventsPinnedBlocksAndDependencies() {
        val freeEvent = Event(
            id = "e_free",
            workspaceId = "ws",
            title = "All-hands optional",
            time = TimeSpan.Timed(now, now + 1.hours),
            isFree = true,
        )
        val busyEvent = Event(
            id = "e_busy",
            workspaceId = "ws",
            title = "Standup",
            time = TimeSpan.Timed(now + 1.hours, now + 2.hours),
            isFree = false,
        )
        val taskA = Task(
            id = "a",
            workspaceId = "ws",
            title = "Task A",
            status = Status.Active,
            priority = Priority.Critical,
            estimate = 60.minutes,
            safeBy = now + 5.hours,
            dueBy = now + 8.hours,
        )
        val taskB = Task(
            id = "b",
            workspaceId = "ws",
            title = "Task B",
            status = Status.Active,
            priority = Priority.Major,
            dependsOn = listOf(Dependency("a")),
            estimate = 60.minutes,
            safeBy = now + 6.hours,
            dueBy = now + 10.hours,
        )
        val pinned = Block(
            id = "pin_1",
            taskId = "pinned_t",
            start = now + 2.hours,
            end = now + 3.hours,
            pinned = true,
        )
        val preset = SchedulerPreset(
            id = "p",
            name = "Default",
            enabled = true,
            bufferMinutes = 0,
            maxDailyHours = 8,
        )
        val input = ScheduleInput(
            items = listOf(freeEvent, busyEvent, taskA, taskB),
            ruleset = mergePresets(listOf(preset), emptyList()),
            existingBlocks = listOf(pinned),
            now = now,
            timeZone = TimeZone.UTC,
        )
        val out1 = SchedulerEngine.schedule(input)
        val out2 = SchedulerEngine.schedule(input)

        // Determinism check
        assertEquals(out1.proposedBlocks, out2.proposedBlocks)
        assertEquals(out1.problems, out2.problems)

        // Pinned block never moves
        assertTrue(out1.proposedBlocks.any { it.id == "pin_1" && it.start == pinned.start })

        // Free event allowed Task A right at now
        val blockA = out1.proposedBlocks.first { it.taskId == "a" }
        assertEquals(now, blockA.start)

        // Task B starts after Task A (and after busy event/pinned block)
        val blockB = out1.proposedBlocks.first { it.taskId == "b" }
        assertTrue(blockB.start >= blockA.end)
    }

    @Test
    fun requiredWindowBlocksNonMatchingTaskAndFeedExcludesBlocked() {
        val workOnlyWindow = Window(
            id = "w1",
            workspaceId = "ws",
            title = "Work hours",
            time = TimeSpan.Timed(now, now + 4.hours),
            rule = Filter.HasTag("work"),
            strength = Strength.REQUIRED,
        )
        val personalTask = Task(
            id = "personal",
            workspaceId = "ws",
            title = "Personal errand",
            tags = setOf("home"),
            status = Status.Active,
            estimate = 60.minutes,
            dueBy = now + 3.hours,
        )
        val blockedTask = Task(
            id = "blocked",
            workspaceId = "ws",
            title = "Blocked task",
            status = Status.Active,
            dependsOn = listOf(Dependency("personal")),
        )
        val undatedSuggested = Task(
            id = "sug",
            workspaceId = "ws",
            title = "Undated work item",
            tags = setOf("work"),
            status = Status.Active,
        )
        val preset = SchedulerPreset(
            id = "p",
            name = "Work",
            enabled = true,
            windowIds = setOf("w1"),
            taskSourceFilter = Filter.OfType(ItemType.TASK),
            bufferMinutes = 0,
            maxDailyHours = 8,
        )
        val output = SchedulerEngine.schedule(
            ScheduleInput(
                items = listOf(workOnlyWindow, personalTask, blockedTask, undatedSuggested),
                ruleset = mergePresets(listOf(preset), listOf(workOnlyWindow)),
                existingBlocks = emptyList(),
                now = now,
                timeZone = TimeZone.UTC,
            ),
        )
        assertTrue(output.problems.any { it.itemId == "personal" && it.kind == ProblemKind.NO_MATCHING_WINDOW })

        val feed = FeedRanker.buildFeed(
            items = listOf(workOnlyWindow, personalTask, blockedTask, undatedSuggested),
            schedule = output,
            snoozes = emptyList(),
            now = now,
        )
        assertFalse(feed.any { it.itemId == "blocked" })
        assertTrue(feed.any { it.itemId == "sug" && it.group == FeedGroup.SUGGESTED })
    }
}
