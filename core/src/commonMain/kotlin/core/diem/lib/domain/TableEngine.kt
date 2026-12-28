package core.diem.lib.domain

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.model.Block
import core.diem.lib.model.ColumnId
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.Event
import core.diem.lib.model.FieldValue
import core.diem.lib.model.Filter
import core.diem.lib.model.GroupBy
import core.diem.lib.model.Item
import core.diem.lib.model.ItemId
import core.diem.lib.model.ItemType
import core.diem.lib.model.SavedView
import core.diem.lib.model.SortSpec
import core.diem.lib.model.Task
import core.diem.lib.model.TimeSpan
import core.diem.lib.model.Window
import core.diem.lib.model.WorkspaceId
import core.diem.lib.model.formatFieldValue
import core.diem.lib.model.toTimedBounds
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

sealed interface CellValue : Comparable<CellValue> {
    data class Text(val value: String) : CellValue {
        override fun compareTo(other: CellValue): Int =
            if (other is Text) value.lowercase().compareTo(other.value.lowercase()) else 0
    }

    data class Timestamp(val instant: Instant, val label: String) : CellValue {
        override fun compareTo(other: CellValue): Int =
            if (other is Timestamp) instant.compareTo(other.instant) else 0
    }

    data class Number(val value: Double, val label: String) : CellValue {
        override fun compareTo(other: CellValue): Int =
            if (other is Number) value.compareTo(other.value) else 0
    }

    data class Bool(val value: Boolean) : CellValue {
        override fun compareTo(other: CellValue): Int =
            if (other is Bool) value.compareTo(other.value) else 0
    }

    data class PriorityValue(val priority: Priority) : CellValue {
        override fun compareTo(other: CellValue): Int =
            if (other is PriorityValue) priority.ordinal.compareTo(other.priority.ordinal) else 0
    }

    data class StatusValue(val status: Status) : CellValue {
        override fun compareTo(other: CellValue): Int =
            if (other is StatusValue) status.ordinal.compareTo(other.status.ordinal) else 0
    }
}

data class TableContext(
    val allItems: List<Item>,
    val blocks: List<Block>,
    val customFields: List<CustomFieldDefinition>,
    val workspaceNames: Map<WorkspaceId, String>,
    val timeZone: TimeZone = TimeZone.UTC,
    val now: Instant? = null,
) {
    val tasks: List<Task> = allItems.filterIsInstance<Task>()
    val tasksById: Map<ItemId, Task> = tasks.associateBy { it.id }
    val childrenByParent: Map<ItemId, List<Task>> = TaskTreeRules.childrenMap(tasks)
    val fieldsById = customFields.associateBy { it.id }
    val itemTitles: Map<ItemId, String> = allItems.associate { it.id to it.title }
    private val nextBlockByTask: Map<ItemId, Block> = blocks
        .filter { now == null || it.end >= now }
        .groupBy { it.taskId }
        .mapValues { (_, list) -> list.minBy { it.start } }

    fun nextBlockFor(taskId: ItemId): Block? = nextBlockByTask[taskId]
}

data class TableRow(
    val item: Item,
    val depth: Int = 0,
    val isParent: Boolean = false,
    val isExpanded: Boolean = true,
    val effectiveStatus: Status? = null,
    val progress: ProgressFraction? = null,
    val blockingIds: List<ItemId> = emptyList(),
    val effectiveDeadlines: EffectiveDeadlines? = null,
    val groupHeader: String? = null,
)

/**
 * Pure table engine evaluating columns, filtering, sorting (empty values always last),
 * tree flattening (when ungrouped), and grouping.
 */
object TableEngine {

    fun columnLabel(columnId: ColumnId, customFields: Map<String, CustomFieldDefinition>): String =
        when (columnId) {
            ColumnId.Title -> "Title"
            ColumnId.Type -> "Type"
            ColumnId.Tags -> "Tags"
            ColumnId.Start -> "Start"
            ColumnId.End -> "End"
            ColumnId.SafeBy -> "Safe by"
            ColumnId.DueBy -> "Due by"
            ColumnId.Status -> "Status"
            ColumnId.Priority -> "Priority"
            ColumnId.Progress -> "Progress"
            ColumnId.BlockedBy -> "Blocked by"
            ColumnId.Rule -> "Rule"
            is ColumnId.Custom -> customFields[columnId.fieldId]?.name ?: "Field"
        }

    fun extractCell(item: Item, columnId: ColumnId, ctx: TableContext): CellValue? = when (columnId) {
        ColumnId.Title -> CellValue.Text(item.title)
        ColumnId.Type -> CellValue.Text(item.type.name.lowercase().replaceFirstChar { it.uppercase() })
        ColumnId.Tags -> if (item.tags.isEmpty()) null else CellValue.Text(item.tags.sorted().joinToString(", ") { "#$it" })
        ColumnId.Start -> when (item) {
            is Task -> ctx.nextBlockFor(item.id)?.let { CellValue.Timestamp(it.start, formatInstantShort(it.start, ctx.timeZone)) }
            is Event -> formatTimeStart(item.time, ctx.timeZone)
            is Window -> formatTimeStart(item.time, ctx.timeZone)
        }
        ColumnId.End -> when (item) {
            is Task -> ctx.nextBlockFor(item.id)?.let { CellValue.Timestamp(it.end, formatInstantShort(it.end, ctx.timeZone)) }
            is Event -> formatTimeEnd(item.time, ctx.timeZone)
            is Window -> formatTimeEnd(item.time, ctx.timeZone)
        }
        ColumnId.SafeBy -> if (item is Task) {
            TaskTreeRules.effectiveDeadlines(item.id, ctx.tasksById).safeBy?.let {
                CellValue.Timestamp(it, formatInstantShort(it, ctx.timeZone))
            }
        } else null
        ColumnId.DueBy -> if (item is Task) {
            TaskTreeRules.effectiveDeadlines(item.id, ctx.tasksById).dueBy?.let {
                CellValue.Timestamp(it, formatInstantShort(it, ctx.timeZone))
            }
        } else null
        ColumnId.Status -> if (item is Task) {
            CellValue.StatusValue(TaskTreeRules.effectiveStatus(item.id, ctx.tasksById, ctx.childrenByParent))
        } else null
        ColumnId.Priority -> if (item is Task) CellValue.PriorityValue(item.priority) else null
        ColumnId.Progress -> if (item is Task) {
            TaskTreeRules.progressOf(item.id, ctx.tasksById, ctx.childrenByParent)?.let {
                CellValue.Number(it.ratio.toDouble(), it.label)
            }
        } else null
        ColumnId.BlockedBy -> if (item is Task) {
            val blockers = TaskTreeRules.blockingTaskIds(item.id, ctx.tasksById, ctx.childrenByParent)
            if (blockers.isEmpty()) null else CellValue.Text(blockers.joinToString(", ") { ctx.itemTitles[it] ?: it })
        } else null
        ColumnId.Rule -> if (item is Window) {
            CellValue.Text(item.rule.summary(ctx.workspaceNames, ctx.itemTitles))
        } else null
        is ColumnId.Custom -> {
            val def = ctx.fieldsById[columnId.fieldId] ?: return null
            if (item.type !in def.appliesTo || item.workspaceId != def.workspaceId) return null
            val raw = item.fields[columnId.fieldId] ?: return null
            when (raw) {
                is FieldValue.Number -> CellValue.Number(raw.scaledValue.toDouble(), formatFieldValue(def, raw))
                is FieldValue.Bool -> CellValue.Bool(raw.value)
                else -> CellValue.Text(formatFieldValue(def, raw))
            }
        }
    }

    fun buildRows(
        view: SavedView,
        ctx: TableContext,
        expandedTaskIds: Set<ItemId>,
        extraSearch: String = "",
    ): List<TableRow> {
        val searchFilter = if (extraSearch.isBlank()) Filter.All else Filter.TextContains(extraSearch)
        val filtered = ctx.allItems.filter { item ->
            if (view.workspaceId != null && item.workspaceId != view.workspaceId) return@filter false
            if (item.type !in view.includedTypes) return@filter false
            val effStatus = if (item is Task) {
                TaskTreeRules.effectiveStatus(item.id, ctx.tasksById, ctx.childrenByParent)
            } else null
            val effHasDeadline = if (item is Task) {
                TaskTreeRules.effectiveDeadlines(item.id, ctx.tasksById).hasAny
            } else null
            view.filter.matches(item, effStatus, effHasDeadline) &&
                searchFilter.matches(item, effStatus, effHasDeadline)
        }

        val comparator = buildComparator(view.sort, ctx)
        val filteredIds = filtered.map { it.id }.toSet()

        if (view.groupBy != GroupBy.NONE) {
            val grouped = filtered.groupBy { item -> groupKey(item, view.groupBy, ctx) }
            val result = mutableListOf<TableRow>()
            grouped.entries.sortedBy { it.key }.forEach { (groupName, groupItems) ->
                val sorted = groupItems.sortedWith(comparator)
                sorted.forEachIndexed { idx, item ->
                    result += makeRow(
                        item = item,
                        ctx = ctx,
                        depth = 0,
                        isExpanded = true,
                        groupHeader = if (idx == 0) groupName else null,
                    )
                }
            }
            return result
        }

        // Ungrouped: render Tasks as expandable tree, with Events/Windows as top-level rows.
        val topLevel = filtered.filter { item ->
            item !is Task || item.parentId == null || item.parentId !in filteredIds
        }.sortedWith(comparator)

        val rows = mutableListOf<TableRow>()
        fun appendItem(item: Item, depth: Int) {
            val isExpanded = item.id in expandedTaskIds
            rows += makeRow(item, ctx, depth, isExpanded, groupHeader = null)
            if (item is Task && isExpanded) {
                val children = ctx.childrenByParent[item.id]
                    .orEmpty()
                    .filter { it.id in filteredIds }
                    .sortedWith(comparator)
                children.forEach { appendItem(it, depth + 1) }
            }
        }
        topLevel.forEach { appendItem(it, 0) }
        return rows
    }

    private fun makeRow(
        item: Item,
        ctx: TableContext,
        depth: Int,
        isExpanded: Boolean,
        groupHeader: String?,
    ): TableRow {
        return if (item is Task) {
            TableRow(
                item = item,
                depth = depth,
                isParent = TaskTreeRules.isParent(item.id, ctx.childrenByParent),
                isExpanded = isExpanded,
                effectiveStatus = TaskTreeRules.effectiveStatus(item.id, ctx.tasksById, ctx.childrenByParent),
                progress = TaskTreeRules.progressOf(item.id, ctx.tasksById, ctx.childrenByParent),
                blockingIds = TaskTreeRules.blockingTaskIds(item.id, ctx.tasksById, ctx.childrenByParent),
                effectiveDeadlines = TaskTreeRules.effectiveDeadlines(item.id, ctx.tasksById),
                groupHeader = groupHeader,
            )
        } else {
            TableRow(item = item, depth = 0, groupHeader = groupHeader)
        }
    }

    private fun buildComparator(sort: SortSpec?, ctx: TableContext): Comparator<Item> {
        if (sort == null) return compareBy { it.createdAtOrder }
        return Comparator { a, b ->
            val va = extractCell(a, sort.columnId, ctx)
            val vb = extractCell(b, sort.columnId, ctx)
            // Empty values always sort last, regardless of ascending/descending.
            when {
                va == null && vb == null -> a.createdAtOrder.compareTo(b.createdAtOrder)
                va == null -> 1
                vb == null -> -1
                else -> {
                    val cmp = va.compareTo(vb)
                    if (cmp != 0) {
                        if (sort.ascending) cmp else -cmp
                    } else {
                        a.createdAtOrder.compareTo(b.createdAtOrder)
                    }
                }
            }
        }
    }

    private fun groupKey(item: Item, groupBy: GroupBy, ctx: TableContext): String = when (groupBy) {
        GroupBy.NONE -> ""
        GroupBy.TYPE -> item.type.name.lowercase().replaceFirstChar { it.uppercase() }
        GroupBy.STATUS -> if (item is Task) {
            TaskTreeRules.effectiveStatus(item.id, ctx.tasksById, ctx.childrenByParent).name
        } else "No status"
        GroupBy.PRIORITY -> if (item is Task) item.priority.name else "No priority"
        GroupBy.WORKSPACE -> ctx.workspaceNames[item.workspaceId] ?: item.workspaceId
    }

    private fun formatTimeStart(time: TimeSpan, tz: TimeZone): CellValue = when (time) {
        is TimeSpan.AllDay -> CellValue.Text(time.startDate.toString())
        else -> {
            val (s, _) = time.toTimedBounds(tz)
            CellValue.Timestamp(s, formatInstantShort(s, tz))
        }
    }

    private fun formatTimeEnd(time: TimeSpan, tz: TimeZone): CellValue = when (time) {
        is TimeSpan.AllDay -> CellValue.Text(time.endDateInclusive.toString())
        else -> {
            val (_, e) = time.toTimedBounds(tz)
            CellValue.Timestamp(e, formatInstantShort(e, tz))
        }
    }
}

fun formatInstantShort(instant: Instant, timeZone: TimeZone): String {
    val ldt = instant.toLocalDateTime(timeZone)
    val hh = ldt.hour.toString().padStart(2, '0')
    val mm = ldt.minute.toString().padStart(2, '0')
    val mon = ldt.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
    return "$mon ${ldt.day} $hh:$mm"
}
