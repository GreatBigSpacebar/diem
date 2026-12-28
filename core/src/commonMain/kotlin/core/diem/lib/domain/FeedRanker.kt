package core.diem.lib.domain

import core.diem.lib.entities.Status
import core.diem.lib.model.Block
import core.diem.lib.model.Item
import core.diem.lib.model.ItemId
import core.diem.lib.model.SnoozeRecord
import core.diem.lib.model.Task
import core.diem.lib.model.WorkspaceId
import kotlin.time.Instant

enum class FeedGroup {
    NOW,
    AT_RISK,
    UPCOMING,
    SUGGESTED,
}

data class FeedCard(
    val id: String,
    val itemId: ItemId,
    val title: String,
    val subtitle: String,
    val group: FeedGroup,
    val block: Block? = null,
    val task: Task? = null,
    val isAtRisk: Boolean = false,
)

/**
 * Ranks what to do now:
 * 1. Current block
 * 2. At-risk tasks
 * 3. Upcoming blocks and events
 * 4. Undated tasks that match the current active window(s)
 * Blocked tasks and actively snoozed items are excluded.
 */
object FeedRanker {

    fun buildFeed(
        items: List<Item>,
        schedule: ScheduleOutput,
        snoozes: List<SnoozeRecord>,
        now: Instant,
        workspaceFilter: WorkspaceId? = null,
    ): List<FeedCard> {
        val tasks = items.filterIsInstance<Task>()
        val tasksById = tasks.associateBy { it.id }
        val childrenByParent = TaskTreeRules.childrenMap(tasks)
        val activeSnoozedIds = snoozes.filter { it.until > now }.map { it.itemId }.toSet()

        fun visible(item: Item?): Boolean =
            item != null &&
                item.id !in activeSnoozedIds &&
                (workspaceFilter == null || item.workspaceId == workspaceFilter)

        val cards = mutableListOf<FeedCard>()
        val addedTaskIds = mutableSetOf<ItemId>()

        // 1. Current block
        schedule.proposedBlocks
            .filter { now >= it.start && now < it.end }
            .sortedBy { it.start }
            .forEach { block ->
                val task = tasksById[block.taskId] ?: return@forEach
                if (!visible(task)) return@forEach
                if (TaskTreeRules.effectiveStatus(task.id, tasksById, childrenByParent) == Status.Complete) return@forEach
                if (TaskTreeRules.isBlocked(task.id, tasksById, childrenByParent)) return@forEach
                addedTaskIds += task.id
                cards += FeedCard(
                    id = "now_${block.id}",
                    itemId = task.id,
                    title = task.title,
                    subtitle = "Current block • ${task.priority.name}",
                    group = FeedGroup.NOW,
                    block = block,
                    task = task,
                    isAtRisk = task.id in schedule.atRiskTaskIds,
                )
            }

        // 2. At-risk tasks (and unschedulable non-blocked tasks)
        (schedule.atRiskTaskIds + schedule.unschedulableTaskIds).forEach { taskId ->
            if (taskId in addedTaskIds) return@forEach
            val task = tasksById[taskId] ?: return@forEach
            if (!visible(task)) return@forEach
            if (TaskTreeRules.effectiveStatus(task.id, tasksById, childrenByParent) == Status.Complete) return@forEach
            if (TaskTreeRules.isBlocked(task.id, tasksById, childrenByParent)) return@forEach
            addedTaskIds += task.id
            val reason = schedule.problems.firstOrNull { it.itemId == taskId }?.message ?: "Needs attention"
            cards += FeedCard(
                id = "risk_$taskId",
                itemId = taskId,
                title = task.title,
                subtitle = reason,
                group = FeedGroup.AT_RISK,
                task = task,
                isAtRisk = true,
            )
        }

        // 3. Upcoming blocks & events
        val upcomingBlocks = schedule.proposedBlocks
            .filter { it.start > now }
            .mapNotNull { block ->
                val task = tasksById[block.taskId] ?: return@mapNotNull null
                if (!visible(task)) return@mapNotNull null
                if (TaskTreeRules.effectiveStatus(task.id, tasksById, childrenByParent) == Status.Complete) return@mapNotNull null
                if (TaskTreeRules.isBlocked(task.id, tasksById, childrenByParent)) return@mapNotNull null
                block.start to FeedCard(
                    id = "up_blk_${block.id}",
                    itemId = task.id,
                    title = task.title,
                    subtitle = "Scheduled block • ${task.priority.name}",
                    group = FeedGroup.UPCOMING,
                    block = block,
                    task = task,
                )
            }

        val upcomingEvents = schedule.eventInstances
            .filter { it.end > now }
            .mapNotNull { ei ->
                if (!visible(ei.event)) return@mapNotNull null
                ei.start to FeedCard(
                    id = "up_evt_${ei.event.id}_${ei.originalDate}",
                    itemId = ei.event.id,
                    title = ei.event.title,
                    subtitle = if (ei.event.isFree) "Free event" else "Busy event",
                    group = FeedGroup.UPCOMING,
                )
            }

        (upcomingBlocks + upcomingEvents)
            .sortedBy { it.first }
            .forEach { cards += it.second }

        // 4. Undated leaf tasks matching the current active window(s)
        val currentWindows = schedule.windowInstances.filter { now >= it.start && now < it.end }
        tasks.filter { task ->
            task.id !in addedTaskIds &&
                visible(task) &&
                TaskTreeRules.isLeaf(task.id, childrenByParent) &&
                TaskTreeRules.effectiveStatus(task.id, tasksById, childrenByParent) == Status.Active &&
                !TaskTreeRules.isBlocked(task.id, tasksById, childrenByParent) &&
                !TaskTreeRules.effectiveDeadlines(task.id, tasksById).hasAny &&
                (currentWindows.isEmpty() || currentWindows.all { wi ->
                    wi.window.strength == core.diem.lib.model.Strength.PREFERRED || wi.window.rule.matches(task)
                })
        }.sortedWith(compareBy({ it.priority.ordinal }, { it.createdAtOrder }))
            .forEach { task ->
                cards += FeedCard(
                    id = "sug_${task.id}",
                    itemId = task.id,
                    title = task.title,
                    subtitle = "Undated suggestion • ${task.priority.name}",
                    group = FeedGroup.SUGGESTED,
                    task = task,
                )
            }

        return cards
    }
}
