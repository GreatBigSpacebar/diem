package core.diem.lib

import core.diem.lib.domain.CellValue
import core.diem.lib.domain.TableContext
import core.diem.lib.domain.TableEngine
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.model.Block
import core.diem.lib.model.ColumnId
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.Dependency
import core.diem.lib.model.Event
import core.diem.lib.model.FieldOption
import core.diem.lib.model.FieldType
import core.diem.lib.model.FieldValue
import core.diem.lib.model.Filter
import core.diem.lib.model.GroupBy
import core.diem.lib.model.ItemType
import core.diem.lib.model.SavedView
import core.diem.lib.model.SortSpec
import core.diem.lib.model.Strength
import core.diem.lib.model.Task
import core.diem.lib.model.TimeSpan
import core.diem.lib.model.ViewKind
import core.diem.lib.model.Window
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class TableEngineTest {

    private val t0 = Instant.parse("2026-12-28T09:00:00Z")

    private val parentTask = Task(
        id = "t_parent",
        workspaceId = "ws_work",
        title = "Launch",
        status = Status.Active,
        priority = Priority.Major,
        createdAtOrder = 1L,
    )
    private val childDone = Task(
        id = "t_child_1",
        workspaceId = "ws_work",
        title = "Specs",
        parentId = "t_parent",
        status = Status.Complete,
        priority = Priority.Minor,
        dueBy = t0 + 24.hours,
        createdAtOrder = 2L,
    )
    private val childBlocked = Task(
        id = "t_child_2",
        workspaceId = "ws_work",
        title = "Release",
        parentId = "t_parent",
        dependsOn = listOf(Dependency("t_dep")),
        status = Status.Active,
        priority = Priority.Critical,
        dueBy = t0 + 48.hours,
        tags = setOf("shipping"),
        createdAtOrder = 3L,
    )
    private val depTask = Task(
        id = "t_dep",
        workspaceId = "ws_work",
        title = "QA",
        status = Status.Active,
        priority = Priority.Important,
        createdAtOrder = 4L,
    )
    private val event = Event(
        id = "ev_1",
        workspaceId = "ws_work",
        title = "Standup",
        time = TimeSpan.Timed(t0, t0 + 1.hours, timeZoneId = "UTC"),
        createdAtOrder = 5L,
    )
    private val window = Window(
        id = "win_1",
        workspaceId = "ws_work",
        title = "Deep Work",
        time = TimeSpan.AllDay(LocalDate(2026, 12, 28), LocalDate(2026, 12, 28)),
        rule = Filter.HasTag("shipping"),
        strength = Strength.REQUIRED,
        createdAtOrder = 6L,
    )
    private val otherWsTask = Task(
        id = "t_home",
        workspaceId = "ws_home",
        title = "Groceries",
        status = Status.Active,
        priority = Priority.Minor,
        createdAtOrder = 7L,
    )

    private val stageField = CustomFieldDefinition(
        id = "f_stage",
        workspaceId = "ws_work",
        name = "Stage",
        type = FieldType.DROPDOWN,
        appliesTo = setOf(ItemType.TASK),
        options = listOf(FieldOption("opt_a", "Draft"), FieldOption("opt_b", "Final")),
    )

    private val ctx = TableContext(
        allItems = listOf(
            parentTask,
            childDone,
            childBlocked.copy(fields = mapOf("f_stage" to FieldValue.SingleOption("opt_b"))),
            depTask,
            event,
            window,
            otherWsTask.copy(fields = mapOf("f_stage" to FieldValue.SingleOption("opt_a"))),
        ),
        blocks = listOf(Block(id = "b1", taskId = "t_child_2", start = t0 + 2.hours, end = t0 + 4.hours, pinned = false)),
        customFields = listOf(stageField),
        workspaceNames = mapOf("ws_work" to "Work", "ws_home" to "Home"),
        timeZone = TimeZone.UTC,
        now = t0,
    )

    @Test
    fun columnsOnlyExposeApplicableValuesPerItemType() {
        // Task: has status, priority, next block start, blocked-by; no rule.
        assertNotNull(TableEngine.extractCell(childBlocked, ColumnId.Status, ctx))
        assertNotNull(TableEngine.extractCell(childBlocked, ColumnId.Priority, ctx))
        assertNotNull(TableEngine.extractCell(childBlocked, ColumnId.Start, ctx))
        assertEquals(CellValue.Text("QA"), TableEngine.extractCell(childBlocked, ColumnId.BlockedBy, ctx))
        assertNull(TableEngine.extractCell(childBlocked, ColumnId.Rule, ctx))
        assertNull(TableEngine.extractCell(childBlocked, ColumnId.Progress, ctx))

        // Parent task exposes computed progress (1/2)
        val prog = TableEngine.extractCell(parentTask, ColumnId.Progress, ctx) as CellValue.Number
        assertEquals("1/2", prog.label)

        // Event: has time bounds, no status/priority/progress/deadlines/rule
        assertNotNull(TableEngine.extractCell(event, ColumnId.Start, ctx))
        assertNotNull(TableEngine.extractCell(event, ColumnId.End, ctx))
        assertNull(TableEngine.extractCell(event, ColumnId.Status, ctx))
        assertNull(TableEngine.extractCell(event, ColumnId.Priority, ctx))
        assertNull(TableEngine.extractCell(event, ColumnId.DueBy, ctx))
        assertNull(TableEngine.extractCell(event, ColumnId.Rule, ctx))

        // Window: has time bounds + rule, no status/priority/deadlines
        assertNotNull(TableEngine.extractCell(window, ColumnId.Rule, ctx))
        assertNull(TableEngine.extractCell(window, ColumnId.Status, ctx))
        assertNull(TableEngine.extractCell(window, ColumnId.DueBy, ctx))
    }

    @Test
    fun emptyValuesAlwaysSortLastInBothDirections() {
        val viewAsc = SavedView(
            id = "v1",
            workspaceId = "ws_work",
            name = "By due",
            kind = ViewKind.TABLE,
            includedTypes = setOf(ItemType.TASK, ItemType.EVENT, ItemType.WINDOW),
            sort = SortSpec(ColumnId.DueBy, ascending = true),
            groupBy = GroupBy.TYPE, // flatten so order is purely sort-based within Task group
        )
        val tasksAsc = TableEngine.buildRows(viewAsc, ctx, emptySet())
            .filter { it.item.type == ItemType.TASK }
            .map { it.item.id }
        // Only t_child_1 (+24h) and t_child_2 (+48h) have dueBy; others must trail
        assertEquals(listOf("t_child_1", "t_child_2"), tasksAsc.take(2))

        val tasksDesc = TableEngine.buildRows(
            viewAsc.copy(sort = SortSpec(ColumnId.DueBy, ascending = false)),
            ctx,
            emptySet(),
        ).filter { it.item.type == ItemType.TASK }.map { it.item.id }
        assertEquals(listOf("t_child_2", "t_child_1"), tasksDesc.take(2))
    }

    @Test
    fun ungroupedTreeRespectsExpandCollapseAndGroupingFlattensWithHeaders() {
        val view = SavedView(
            id = "v_tree",
            workspaceId = "ws_work",
            name = "Tree",
            kind = ViewKind.TABLE,
            sort = null,
            groupBy = GroupBy.NONE,
        )
        val collapsed = TableEngine.buildRows(view, ctx, expandedTaskIds = emptySet())
        assertTrue(collapsed.none { it.item.id == "t_child_1" || it.item.id == "t_child_2" })
        assertTrue(collapsed.first { it.item.id == "t_parent" }.isParent)

        val expanded = TableEngine.buildRows(view, ctx, expandedTaskIds = setOf("t_parent"))
        assertEquals(1, expanded.first { it.item.id == "t_child_1" }.depth)
        assertEquals(1, expanded.first { it.item.id == "t_child_2" }.depth)

        val grouped = TableEngine.buildRows(view.copy(groupBy = GroupBy.TYPE), ctx, expandedTaskIds = emptySet())
        assertTrue(grouped.all { it.depth == 0 })
        val headers = grouped.mapNotNull { it.groupHeader }
        assertEquals(listOf("Event", "Task", "Window"), headers)
    }

    @Test
    fun customColumnRespectsWorkspaceAndAppliesToScope() {
        val workTaskVal = TableEngine.extractCell(
            ctx.allItems.first { it.id == "t_child_2" },
            ColumnId.Custom("f_stage"),
            ctx,
        )
        assertEquals(CellValue.Text("Final"), workTaskVal)

        // Wrong workspace returns null
        val otherWsVal = TableEngine.extractCell(
            ctx.allItems.first { it.id == "t_home" },
            ColumnId.Custom("f_stage"),
            ctx,
        )
        assertNull(otherWsVal)

        // Event is not in appliesTo -> null
        val eventVal = TableEngine.extractCell(event, ColumnId.Custom("f_stage"), ctx)
        assertNull(eventVal)
    }

    @Test
    fun filterAndSearchComposeCleanly() {
        val view = SavedView(
            id = "v_filt",
            workspaceId = "ws_work",
            name = "Shipping Active",
            kind = ViewKind.TABLE,
            filter = Filter.And(listOf(Filter.OfType(ItemType.TASK), Filter.HasTag("shipping"))),
        )
        val rows = TableEngine.buildRows(view, ctx, emptySet(), extraSearch = "release")
        assertEquals(listOf("t_child_2"), rows.map { it.item.id })
    }
}
