package data.diem.lib.storage

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.model.Attachment
import core.diem.lib.model.AttachmentSource
import core.diem.lib.model.Block
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.Dependency
import core.diem.lib.model.Event
import core.diem.lib.model.FieldOption
import core.diem.lib.model.FieldType
import core.diem.lib.model.FieldValue
import core.diem.lib.model.Filter
import core.diem.lib.model.Item
import core.diem.lib.model.ItemType
import core.diem.lib.model.Recurrence
import core.diem.lib.model.RecurrencePreset
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.Strength
import core.diem.lib.model.Task
import core.diem.lib.model.TimeSpan
import core.diem.lib.model.Window
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class SampleSeedBundle(
    val items: List<Item>,
    val blocks: List<Block>,
    val customFields: List<CustomFieldDefinition>,
    val attachments: List<Attachment>,
    val presets: List<SchedulerPreset>,
    val tags: List<TagRecord>,
    val nextId: Long,
)

/**
 * Generates realistic, relative-to-today sample data for testing Table, Calendar,
 * Feed, Recurrence, Dependencies, Custom Fields, Windows, and Attachments on first launch.
 */
object DefaultSampleData {
    fun build(
        now: Instant = Clock.System.now(),
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): SampleSeedBundle {
        val today = now.toLocalDateTime(timeZone).date
        val tomorrow = today.plus(1, DateTimeUnit.DAY)
        val inTwoDays = today.plus(2, DateTimeUnit.DAY)
        val inFourDays = today.plus(4, DateTimeUnit.DAY)
        val tzId = timeZone.id

        val tags = listOf(
            TagRecord(tag = "deep-work"),
            TagRecord(tag = "launch"),
            TagRecord(tag = "meeting"),
            TagRecord(tag = "admin"),
            TagRecord(tag = "health"),
            TagRecord(tag = "reading"),
        )

        val customFields = listOf(
            CustomFieldDefinition(
                id = "field_stage",
                workspaceId = "ws_work",
                name = "Stage",
                type = FieldType.DROPDOWN,
                appliesTo = setOf(ItemType.TASK),
                options = listOf(
                    FieldOption("opt_plan", "Planning", 0xFF0E8FA3),
                    FieldOption("opt_build", "In Build", 0xFF2456D3),
                    FieldOption("opt_review", "Review", 0xFFE5A524),
                    FieldOption("opt_done", "Shipped", 0xFF159B56),
                ),
            ),
            CustomFieldDefinition(
                id = "field_labels",
                workspaceId = "ws_work",
                name = "Area",
                type = FieldType.LABELS,
                appliesTo = setOf(ItemType.TASK, ItemType.EVENT),
                options = listOf(
                    FieldOption("opt_design", "Design"),
                    FieldOption("opt_eng", "Engineering"),
                    FieldOption("opt_ops", "Ops"),
                ),
            ),
            CustomFieldDefinition(
                id = "field_budget",
                workspaceId = "ws_work",
                name = "Budget",
                type = FieldType.MONEY,
                appliesTo = setOf(ItemType.TASK),
                decimals = 2,
                currency = "USD",
            ),
            CustomFieldDefinition(
                id = "field_contact",
                workspaceId = "ws_work",
                name = "Owner Email",
                type = FieldType.EMAIL,
                appliesTo = setOf(ItemType.TASK, ItemType.EVENT),
            ),
            CustomFieldDefinition(
                id = "field_rating",
                workspaceId = "ws_personal",
                name = "Energy",
                type = FieldType.RATING,
                appliesTo = setOf(ItemType.TASK),
                maxRating = 5,
            ),
            CustomFieldDefinition(
                id = "field_docs",
                workspaceId = "ws_work",
                name = "Reference Files",
                type = FieldType.FILES,
                appliesTo = setOf(ItemType.TASK, ItemType.EVENT),
            ),
        )

        val winWork = Window(
            id = "win_work_hours",
            workspaceId = "ws_work",
            title = "Work Hours",
            note = "Core weekday block for Work workspace tasks.",
            tags = setOf("deep-work"),
            time = TimeSpan.LocalTimed(today, LocalTime(9, 0), 8.hours, tzId),
            recurrence = Recurrence.fromPreset(RecurrencePreset.EVERY_WEEKDAY, today, tzId),
            rule = Filter.InWorkspace("ws_work"),
            strength = Strength.REQUIRED,
            createdAtOrder = 1L,
        )
        val winFocus = Window(
            id = "win_morning_focus",
            workspaceId = "ws_work",
            title = "Morning Deep Work",
            note = "Preferred window for deep-work tagged tasks.",
            tags = setOf("deep-work"),
            time = TimeSpan.LocalTimed(today, LocalTime(9, 0), 3.hours, tzId),
            recurrence = Recurrence.fromPreset(RecurrencePreset.EVERY_WEEKDAY, today, tzId),
            rule = Filter.HasTag("deep-work"),
            strength = Strength.PREFERRED,
            createdAtOrder = 2L,
        )
        val winPersonal = Window(
            id = "win_evening_personal",
            workspaceId = "ws_personal",
            title = "Evening Personal",
            note = "Personal errands, workouts, and reading.",
            tags = setOf("health"),
            time = TimeSpan.LocalTimed(today, LocalTime(18, 0), 3.hours, tzId),
            recurrence = Recurrence.fromPreset(RecurrencePreset.DAILY, today, tzId),
            rule = Filter.InWorkspace("ws_personal"),
            strength = Strength.PREFERRED,
            createdAtOrder = 3L,
        )

        val evStandup = Event(
            id = "ev_standup",
            workspaceId = "ws_work",
            title = "Team Standup",
            note = "Quick daily sync covering blockers and launches.",
            tags = setOf("meeting"),
            fields = mapOf("field_labels" to FieldValue.MultiOption(setOf("opt_eng"))),
            time = TimeSpan.LocalTimed(today, LocalTime(10, 0), 30.minutes, tzId),
            isFree = false,
            recurrence = Recurrence.fromPreset(RecurrencePreset.EVERY_WEEKDAY, today, tzId),
            createdAtOrder = 4L,
        )
        val evDesignReview = Event(
            id = "ev_design_review",
            workspaceId = "ws_work",
            title = "Design Critique",
            note = "Walk through the new calendar modal layout.",
            tags = setOf("meeting", "launch"),
            fields = mapOf("field_labels" to FieldValue.MultiOption(setOf("opt_design"))),
            time = TimeSpan.LocalTimed(tomorrow, LocalTime(14, 0), 1.hours, tzId),
            isFree = false,
            createdAtOrder = 5L,
        )
        val evLunchHold = Event(
            id = "ev_lunch_free",
            workspaceId = "ws_personal",
            title = "Optional Lunch Walk",
            note = "Marked free so urgent tasks can overlap if needed.",
            tags = setOf("health"),
            time = TimeSpan.LocalTimed(today, LocalTime(12, 30), 1.hours, tzId),
            isFree = true,
            createdAtOrder = 6L,
        )
        val evOffsite = Event(
            id = "ev_sprint_banner",
            workspaceId = "ws_work",
            title = "Launch Prep Week",
            note = "All-day milestone marker.",
            tags = setOf("launch"),
            time = TimeSpan.AllDay(today, inTwoDays),
            isFree = true,
            createdAtOrder = 7L,
        )

        val tLaunch = Task(
            id = "task_launch",
            workspaceId = "ws_work",
            title = "Ship v1.0 Beta",
            note = "Parent launch tracker — progress rolls up automatically from subtasks.",
            tags = setOf("launch"),
            fields = mapOf(
                "field_stage" to FieldValue.SingleOption("opt_build"),
                "field_budget" to FieldValue.Number(150000L),
                "field_contact" to FieldValue.Text("team@diem.app"),
            ),
            status = Status.Active,
            priority = Priority.Critical,
            dueBy = inFourDays.atTime(18, 0).toInstant(timeZone),
            safeBy = inTwoDays.atTime(17, 0).toInstant(timeZone),
            createdAtOrder = 8L,
        )
        val tSpecs = Task(
            id = "task_specs",
            workspaceId = "ws_work",
            title = "Finalize release checklist",
            note = "Confirm QA matrix and platform smoke tests.",
            tags = setOf("launch", "deep-work"),
            parentId = "task_launch",
            fields = mapOf(
                "field_stage" to FieldValue.SingleOption("opt_done"),
                "field_labels" to FieldValue.MultiOption(setOf("opt_ops")),
            ),
            status = Status.Complete,
            priority = Priority.Major,
            estimate = 45.minutes,
            dueBy = tomorrow.atTime(12, 0).toInstant(timeZone),
            createdAtOrder = 9L,
        )
        val tDocs = Task(
            id = "task_docs",
            workspaceId = "ws_work",
            title = "Write onboarding guide",
            note = "Keep first-run instructions concise and visual.",
            tags = setOf("launch", "deep-work"),
            parentId = "task_launch",
            fields = mapOf(
                "field_stage" to FieldValue.SingleOption("opt_build"),
                "field_labels" to FieldValue.MultiOption(setOf("opt_design")),
            ),
            status = Status.Active,
            priority = Priority.Important,
            estimate = 90.minutes,
            minBlock = 30.minutes,
            safeBy = tomorrow.atTime(16, 0).toInstant(timeZone),
            dueBy = inTwoDays.atTime(17, 0).toInstant(timeZone),
            createdAtOrder = 10L,
        )
        val tDeploy = Task(
            id = "task_deploy",
            workspaceId = "ws_work",
            title = "Tag & publish beta build",
            note = "Blocked until the onboarding guide is finished.",
            tags = setOf("launch"),
            parentId = "task_launch",
            dependsOn = listOf(Dependency(taskId = "task_docs", releaseOnCancel = false, inheritDeadline = false)),
            fields = mapOf(
                "field_stage" to FieldValue.SingleOption("opt_plan"),
                "field_labels" to FieldValue.MultiOption(setOf("opt_eng", "opt_ops")),
            ),
            status = Status.Active,
            priority = Priority.Critical,
            estimate = 60.minutes,
            dueBy = inFourDays.atTime(17, 0).toInstant(timeZone),
            createdAtOrder = 11L,
        )
        val tInbox = Task(
            id = "task_inbox_zero",
            workspaceId = "ws_work",
            title = "Weekly inbox triage",
            note = "Recurring admin task every weekday.",
            tags = setOf("admin"),
            status = Status.Active,
            priority = Priority.Minor,
            startsAt = today.atTime(9, 0).toInstant(timeZone),
            estimate = 30.minutes,
            dueBy = today.atTime(17, 0).toInstant(timeZone),
            recurrence = Recurrence.fromPreset(RecurrencePreset.WEEKLY, today, tzId),
            createdAtOrder = 12L,
        )
        val tRun = Task(
            id = "task_evening_run",
            workspaceId = "ws_personal",
            title = "5K neighborhood run",
            note = "Easy pace outside after work.",
            tags = setOf("health"),
            fields = mapOf("field_rating" to FieldValue.Number(4L)),
            status = Status.Active,
            priority = Priority.Important,
            estimate = 45.minutes,
            dueBy = today.atTime(20, 0).toInstant(timeZone),
            createdAtOrder = 13L,
        )
        val tRead = Task(
            id = "task_reading",
            workspaceId = "ws_personal",
            title = "Read Designing Data-Intensive Apps",
            note = "Undated suggestion — shows up in the Feed inside matching windows.",
            tags = setOf("reading"),
            fields = mapOf("field_rating" to FieldValue.Number(3L)),
            status = Status.Active,
            priority = Priority.Minor,
            estimate = 30.minutes,
            createdAtOrder = 14L,
        )
        val tGroceries = Task(
            id = "task_groceries",
            workspaceId = "ws_personal",
            title = "Pick up groceries",
            note = "Oats, coffee beans, greens, olive oil.",
            tags = setOf("admin"),
            status = Status.Active,
            priority = Priority.Important,
            estimate = 40.minutes,
            dueBy = tomorrow.atTime(21, 0).toInstant(timeZone),
            createdAtOrder = 15L,
        )

        val blocks = listOf(
            Block(
                id = "blk_docs_1",
                taskId = "task_docs",
                start = today.atTime(11, 0).toInstant(timeZone),
                end = today.atTime(12, 0).toInstant(timeZone),
                pinned = true,
            ),
            Block(
                id = "blk_run_1",
                taskId = "task_evening_run",
                start = today.atTime(18, 30).toInstant(timeZone),
                end = today.atTime(19, 15).toInstant(timeZone),
                pinned = false,
            ),
            Block(
                id = "blk_triage_1",
                taskId = "task_inbox_zero",
                start = today.atTime(15, 0).toInstant(timeZone),
                end = today.atTime(15, 30).toInstant(timeZone),
                pinned = false,
            ),
        )

        val attachments = listOf(
            Attachment(
                id = "att_checklist_link",
                itemId = "task_launch",
                fieldId = null,
                name = "Release Checklist Doc",
                source = AttachmentSource.Link("https://diem.app/docs/release-checklist"),
                addedAt = now,
            ),
            Attachment(
                id = "att_design_spec",
                itemId = "task_docs",
                fieldId = "field_docs",
                name = "Modal Layout Spec",
                source = AttachmentSource.Link("https://diem.app/docs/modal-pattern"),
                addedAt = now,
            ),
        )

        val presets = listOf(
            SchedulerPreset(
                id = "preset_default",
                name = "Default Workday",
                colorHex = 0xFF2456D3,
                enabled = true,
                windowIds = setOf("win_work_hours", "win_morning_focus"),
                taskSourceFilter = Filter.OfType(ItemType.TASK),
                bufferMinutes = 10,
                maxDailyHours = 8,
            ),
            SchedulerPreset(
                id = "preset_personal",
                name = "Personal Evenings",
                colorHex = 0xFF0E8FA3,
                enabled = true,
                windowIds = setOf("win_evening_personal"),
                taskSourceFilter = Filter.InWorkspace("ws_personal"),
                bufferMinutes = 5,
                maxDailyHours = 3,
            ),
        )

        return SampleSeedBundle(
            items = listOf(
                winWork, winFocus, winPersonal,
                evStandup, evDesignReview, evLunchHold, evOffsite,
                tLaunch, tSpecs, tDocs, tDeploy, tInbox, tRun, tRead, tGroceries,
            ),
            blocks = blocks,
            customFields = customFields,
            attachments = attachments,
            presets = presets,
            tags = tags,
            nextId = 100L,
        )
    }
}
