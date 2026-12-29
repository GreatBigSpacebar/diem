package core.diem.lib.domain

import core.diem.lib.entities.Status
import core.diem.lib.model.Block
import core.diem.lib.model.Event
import core.diem.lib.model.Item
import core.diem.lib.model.ItemId
import core.diem.lib.model.MergedRuleset
import core.diem.lib.model.OccurrenceState
import core.diem.lib.model.RecurrenceException
import core.diem.lib.model.RecurrenceExpander
import core.diem.lib.model.Strength
import core.diem.lib.model.Task
import core.diem.lib.model.TimeSpan
import core.diem.lib.model.Window
import core.diem.lib.model.toTimedBounds
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

enum class ProblemKind {
    AT_RISK,
    OVERDUE,
    NO_TIME,
    NO_MATCHING_WINDOW,
    BLOCKED,
    WINDOW_VIOLATION,
}

data class ScheduleProblem(
    val itemId: ItemId,
    val title: String,
    val kind: ProblemKind,
    val message: String,
)

data class ExpandedWindowInstance(
    val window: Window,
    val start: Instant,
    val end: Instant,
    val originalDate: LocalDate = LocalDate(1970, 1, 1),
)

data class ExpandedEventInstance(
    val event: Event,
    val originalDate: LocalDate,
    val start: Instant,
    val end: Instant,
    val isAllDay: Boolean,
    val violatesWindow: Boolean = false,
)

data class ScheduleInput(
    val items: List<Item>,
    val ruleset: MergedRuleset,
    val existingBlocks: List<Block>,
    val exceptions: List<RecurrenceException> = emptyList(),
    val occurrenceStates: List<OccurrenceState> = emptyList(),
    val now: Instant,
    val horizonDays: Int = 14,
    val defaultEstimate: Duration = 30.minutes,
    val timeZone: TimeZone = TimeZone.UTC,
)

data class ScheduleOutput(
    val proposedBlocks: List<Block>,
    val problems: List<ScheduleProblem>,
    val atRiskTaskIds: Set<ItemId>,
    val unschedulableTaskIds: Set<ItemId>,
    val eventInstances: List<ExpandedEventInstance>,
    val windowInstances: List<ExpandedWindowInstance>,
)

private data class Interval(val start: Instant, val end: Instant)

/**
 * Pure, deterministic rule-based scheduling engine.
 * Same inputs always produce the exact same blocks and problems.
 */
object SchedulerEngine {

    fun schedule(input: ScheduleInput): ScheduleOutput {
        val tz = input.timeZone
        val horizonEnd = input.now + input.horizonDays.coerceAtLeast(1).days
        val rangeStartDate = input.now.toLocalDateTime(tz).date
        val rangeEndDate = horizonEnd.toLocalDateTime(tz).date

        val tasks = input.items.filterIsInstance<Task>()
        val events = input.items.filterIsInstance<Event>()
        val windows = input.items.filterIsInstance<Window>()
        val tasksById = tasks.associateBy { it.id }
        val childrenByParent = TaskTreeRules.childrenMap(tasks)
        val exceptionsBySeries = input.exceptions.groupBy { it.seriesId }
            .mapValues { (_, list) -> list.associateBy { it.originalDate } }
        val skippedIds = TaskTreeRules.skippedIdsFromStates(input.occurrenceStates)

        // 1. Expand recurring windows & events over the horizon
        val activeWindowInstances = input.ruleset.activeWindows.flatMap { window ->
            RecurrenceExpander.expandTimeSpan(
                time = window.time,
                rule = window.recurrence,
                rangeStart = rangeStartDate,
                rangeEndInclusive = rangeEndDate,
                timeZone = tz,
                exceptions = exceptionsBySeries[window.id].orEmpty(),
            ).map { span ->
                val (s, e) = span.time.toTimedBounds(tz)
                ExpandedWindowInstance(window, s, e, span.originalDate)
            }
        }

        val allEventInstances = events.flatMap { event ->
            RecurrenceExpander.expandTimeSpan(
                time = event.time,
                rule = event.recurrence,
                rangeStart = rangeStartDate,
                rangeEndInclusive = rangeEndDate,
                timeZone = tz,
                exceptions = exceptionsBySeries[event.id].orEmpty(),
            ).map { span ->
                val (s, e) = span.time.toTimedBounds(tz)
                val violates = activeWindowInstances.any { wi ->
                    wi.window.strength == Strength.REQUIRED &&
                        overlaps(s, e, wi.start, wi.end) &&
                        !wi.window.rule.matches(event)
                }
                ExpandedEventInstance(
                    event = event.copy(
                        title = span.overrideTitle ?: event.title,
                        note = span.overrideNote ?: event.note,
                    ),
                    originalDate = span.originalDate,
                    start = s,
                    end = e,
                    isAllDay = span.time is TimeSpan.AllDay,
                    violatesWindow = violates,
                )
            }
        }

        val problems = mutableListOf<ScheduleProblem>()
        allEventInstances.filter { it.violatesWindow }.forEach { ei ->
            problems += ScheduleProblem(
                itemId = ei.event.id,
                title = ei.event.title,
                kind = ProblemKind.WINDOW_VIOLATION,
                message = "Event breaks a Required window rule (not moved).",
            )
        }

        // Preserve pinned blocks always
        val pinnedBlocks = input.existingBlocks.filter { it.pinned }
        if (!input.ruleset.enabled) {
            return ScheduleOutput(
                proposedBlocks = pinnedBlocks.sortedBy { it.start },
                problems = problems,
                atRiskTaskIds = emptySet(),
                unschedulableTaskIds = emptySet(),
                eventInstances = allEventInstances,
                windowInstances = activeWindowInstances,
            )
        }

        // 2. Remove time taken by non-free events and pinned blocks
        val buffer = input.ruleset.bufferMinutes.coerceAtLeast(0).minutes
        val busy = mutableListOf<Interval>()
        allEventInstances.filter { !it.event.isFree }.forEach { ei ->
            busy += Interval(ei.start, ei.end + buffer)
        }
        pinnedBlocks.forEach { pb ->
            busy += Interval(pb.start, pb.end + buffer)
        }

        // Track scheduled daily duration against maxDailyHours
        val maxDailyDuration = 60.minutes * input.ruleset.maxDailyHours.coerceAtLeast(1)
        val usedByDay = mutableMapOf<LocalDate, Duration>()
        pinnedBlocks.forEach { pb ->
            val d = pb.start.toLocalDateTime(tz).date
            usedByDay[d] = (usedByDay[d] ?: Duration.ZERO) + pb.duration
        }

        // 3. Collect eligible leaf tasks with an effective deadline (skip Waiting, OnHold, Complete, Cancelled)
        val eligible = tasks.filter { task ->
            if (!TaskTreeRules.isLeaf(task.id, childrenByParent)) return@filter false
            val st = TaskTreeRules.effectiveStatus(task.id, tasksById, childrenByParent, skippedIds)
            if (st != Status.Active && st != Status.Unassigned) return@filter false
            val deadlines = TaskTreeRules.effectiveDeadlines(task.id, tasksById, input.defaultEstimate)
            if (!deadlines.hasAny) return@filter false
            input.ruleset.taskSourceFilter.matches(task, st, effectiveHasDeadline = true)
        }

        // Track already pinned durations for each task
        val pinnedDurationByTask = pinnedBlocks.groupBy { it.taskId }
            .mapValues { (_, list) -> list.fold(Duration.ZERO) { acc, b -> acc + b.duration } }

        // 4. Deterministic ordering: least slack before risk-free deadline, then priority, then creation order
        val ordered = orderWithDependencies(
            candidates = eligible,
            tasksById = tasksById,
            childrenByParent = childrenByParent,
            now = input.now,
            defaultEstimate = input.defaultEstimate,
        )

        val proposed = pinnedBlocks.toMutableList()
        val lastEndByTask = mutableMapOf<ItemId, Instant>()
        pinnedBlocks.forEach { pb ->
            val prev = lastEndByTask[pb.taskId]
            if (prev == null || pb.end > prev) lastEndByTask[pb.taskId] = pb.end
        }

        val atRiskIds = mutableSetOf<ItemId>()
        val unschedulableIds = mutableSetOf<ItemId>()
        var blockSeq = 1

        // 5–7. Place each task in earliest valid slot, splitting down to minBlock
        for (task in ordered) {
            val deadlines = TaskTreeRules.effectiveDeadlines(task.id, tasksById, input.defaultEstimate)
            val totalEst = task.effectiveEstimate(input.defaultEstimate)
            val alreadyPinned = pinnedDurationByTask[task.id] ?: Duration.ZERO
            var remaining = (totalEst - alreadyPinned).coerceAtLeast(Duration.ZERO)
            if (remaining <= Duration.ZERO) continue

            // Blocked check
            val blockers = TaskTreeRules.blockingTaskIds(task.id, tasksById, childrenByParent, skippedIds)
            val hasUnscheduledBlocker = blockers.any { it !in lastEndByTask }
            if (blockers.isNotEmpty() && hasUnscheduledBlocker) {
                unschedulableIds += task.id
                problems += ScheduleProblem(
                    itemId = task.id,
                    title = task.title,
                    kind = ProblemKind.BLOCKED,
                    message = "Blocked by unfinished task(s): ${blockers.joinToString(", ") { tasksById[it]?.title ?: it }}.",
                )
                continue
            }

            // Determine earliest allowable start (respecting now, startsAt, and dependency last block)
            var earliestStart = input.now
            if (task.startsAt != null && task.startsAt > earliestStart) {
                earliestStart = task.startsAt
            }
            for (depId in blockers) {
                val depEnd = lastEndByTask[depId]
                if (depEnd != null && depEnd + buffer > earliestStart) {
                    earliestStart = depEnd + buffer
                }
            }

            // Hard-only -> treated as both targets; safe-only -> soft target that may overrun with warning
            val softTarget = deadlines.safeBy ?: deadlines.dueBy
            val hardTarget = deadlines.dueBy // null means soft-only

            if (hardTarget != null && hardTarget <= input.now) {
                unschedulableIds += task.id
                problems += ScheduleProblem(
                    itemId = task.id,
                    title = task.title,
                    kind = ProblemKind.OVERDUE,
                    message = "Hard deadline has already passed.",
                )
                continue
            }

            val minBlock = task.effectiveMinBlock(input.defaultEstimate)
            val searchEnd = hardTarget?.let { if (it < horizonEnd) it else horizonEnd } ?: horizonEnd

            val placedForTask = mutableListOf<Block>()
            var hitWindowReject = false
            var cursor = roundUpTo15Minutes(earliestStart)

            while (remaining > Duration.ZERO && cursor < searchEnd) {
                val day = cursor.toLocalDateTime(tz).date
                val usedToday = usedByDay[day] ?: Duration.ZERO
                if (usedToday >= maxDailyDuration) {
                    val nextDayStart = day.plus(1, DateTimeUnit.DAY)
                    cursor = roundUpTo15Minutes(
                        TimeSpan.AllDay(nextDayStart).toTimedBounds(tz).first,
                    )
                    continue
                }

                // Skip over any busy interval covering cursor
                val overlappingBusy = busy.firstOrNull { cursor >= it.start && cursor < it.end }
                if (overlappingBusy != null) {
                    cursor = roundUpTo15Minutes(overlappingBusy.end)
                    continue
                }

                // Check Required windows at cursor
                val coveringRequired = activeWindowInstances.filter { wi ->
                    wi.window.strength == Strength.REQUIRED &&
                        cursor >= wi.start && cursor < wi.end
                }
                val requiredOk = coveringRequired.all { it.window.rule.matches(task) }
                if (!requiredOk) {
                    hitWindowReject = true
                    val nextWindowBoundary = coveringRequired
                        .filter { !it.window.rule.matches(task) }
                        .minOf { it.end }
                    cursor = roundUpTo15Minutes(nextWindowBoundary.coerceAtLeast(cursor + 15.minutes))
                    continue
                }

                // Determine continuous free slot length until next busy interval, window boundary, day cap, or searchEnd
                var slotEnd = searchEnd
                busy.filter { it.start > cursor && it.start < slotEnd }
                    .minOfOrNull { it.start }?.let { slotEnd = it }
                coveringRequired.minOfOrNull { it.end }?.takeIf { it < slotEnd }?.let { slotEnd = it }
                val dayRemaining = (maxDailyDuration - usedToday).coerceAtLeast(Duration.ZERO)
                if (cursor + dayRemaining < slotEnd) slotEnd = cursor + dayRemaining

                val slotLen = (slotEnd - cursor).coerceAtLeast(Duration.ZERO)
                val take = remaining.coerceAtMost(slotLen)

                if (take >= minBlock || take == remaining) {
                    val blockEnd = cursor + take
                    val blk = Block(
                        id = "auto_${task.id}_${blockSeq++}",
                        taskId = task.id,
                        start = cursor,
                        end = blockEnd,
                        pinned = false,
                    )
                    placedForTask += blk
                    proposed += blk
                    busy += Interval(cursor, blockEnd + buffer)
                    usedByDay[day] = usedToday + take
                    remaining -= take
                    cursor = roundUpTo15Minutes(blockEnd + buffer)
                } else {
                    cursor = roundUpTo15Minutes(slotEnd.coerceAtLeast(cursor + 15.minutes))
                }
            }

            if (placedForTask.isNotEmpty()) {
                val end = placedForTask.maxOf { it.end }
                val prev = lastEndByTask[task.id]
                if (prev == null || end > prev) lastEndByTask[task.id] = end
            }

            val finishedAt = placedForTask.maxOfOrNull { it.end }
            when {
                remaining > Duration.ZERO -> {
                    unschedulableIds += task.id
                    val reasonKind = if (hitWindowReject && placedForTask.isEmpty()) {
                        ProblemKind.NO_MATCHING_WINDOW
                    } else {
                        ProblemKind.NO_TIME
                    }
                    val msg = if (reasonKind == ProblemKind.NO_MATCHING_WINDOW) {
                        "No matching window available before deadline."
                    } else {
                        "Not enough free time before deadline (${remaining.inWholeMinutes}m unplaced)."
                    }
                    problems += ScheduleProblem(task.id, task.title, reasonKind, msg)
                }
                softTarget != null && finishedAt != null && finishedAt > softTarget -> {
                    atRiskIds += task.id
                    problems += ScheduleProblem(
                        itemId = task.id,
                        title = task.title,
                        kind = ProblemKind.AT_RISK,
                        message = if (hardTarget == null) {
                            "Overruns risk-free target (soft deadline only)."
                        } else {
                            "Finishes after risk-free deadline (before hard deadline)."
                        },
                    )
                }
            }
        }

        return ScheduleOutput(
            proposedBlocks = proposed.sortedWith(compareBy({ it.start }, { it.taskId })),
            problems = problems,
            atRiskTaskIds = atRiskIds,
            unschedulableTaskIds = unschedulableIds,
            eventInstances = allEventInstances,
            windowInstances = activeWindowInstances,
        )
    }

    private fun orderWithDependencies(
        candidates: List<Task>,
        tasksById: Map<ItemId, Task>,
        childrenByParent: Map<ItemId, List<Task>>,
        now: Instant,
        defaultEstimate: Duration,
    ): List<Task> {
        val slackById = candidates.associate { task ->
            val deadlines = TaskTreeRules.effectiveDeadlines(task.id, tasksById, defaultEstimate)
            val target = deadlines.safeBy ?: deadlines.dueBy ?: (now + 365.days)
            task.id to (target - now - task.effectiveEstimate(defaultEstimate))
        }
        val baseComparator = compareBy<Task>(
            { slackById[it.id] ?: Duration.INFINITE },
            { it.priority.ordinal },
            { it.createdAtOrder },
            { it.id },
        )
        val remaining = candidates.sortedWith(baseComparator).toMutableList()
        val remainingIds = remaining.map { it.id }.toMutableSet()
        val ordered = mutableListOf<Task>()

        while (remaining.isNotEmpty()) {
            val readyIndex = remaining.indexOfFirst { task ->
                val deps = TaskTreeRules.effectiveDependencies(task.id, tasksById, childrenByParent)
                deps.none { it.taskId in remainingIds }
            }
            val next = if (readyIndex >= 0) remaining.removeAt(readyIndex) else remaining.removeAt(0)
            remainingIds.remove(next.id)
            ordered += next
        }
        return ordered
    }

    private fun overlaps(aStart: Instant, aEnd: Instant, bStart: Instant, bEnd: Instant): Boolean =
        aStart < bEnd && bStart < aEnd

    private fun roundUpTo15Minutes(instant: Instant): Instant {
        val millis = instant.toEpochMilliseconds()
        val step = 15L * 60L * 1000L
        val rem = millis % step
        return if (rem == 0L) instant else Instant.fromEpochMilliseconds(millis + (step - rem))
    }
}
