package core.diem.lib

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.model.DeadlineMode
import core.diem.lib.model.FieldValue
import core.diem.lib.model.Filter
import core.diem.lib.model.ItemType
import core.diem.lib.model.MissedPolicy
import core.diem.lib.model.MonthlyMode
import core.diem.lib.model.Recurrence
import core.diem.lib.model.RecurrenceEnd
import core.diem.lib.model.RecurrenceException
import core.diem.lib.model.RecurrenceExpander
import core.diem.lib.model.RecurrenceFrequency
import core.diem.lib.model.Task
import core.diem.lib.model.TimeSpan
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class FilterAndRecurrenceTest {

    @Test
    fun unifiedFilterCombinesAndOrNot() {
        val task = Task(
            id = "t1",
            workspaceId = "work",
            title = "Write Q1 Report",
            tags = setOf("finance", "urgent"),
            fields = mapOf("f_client" to FieldValue.Text("Acme")),
            priority = Priority.Critical,
            status = Status.Active,
            dueBy = Instant.parse("2026-12-31T17:00:00Z"),
        )
        val filter = Filter.And(
            listOf(
                Filter.OfType(ItemType.TASK),
                Filter.InWorkspace("work"),
                Filter.Or(listOf(Filter.HasTag("finance"), Filter.HasTag("ops"))),
                Filter.Not(Filter.HasTag("archived")),
                Filter.HasPriority(Priority.Critical),
                Filter.HasStatus(Status.Active),
                Filter.HasDeadline,
                Filter.SpecificItem("t1"),
                Filter.TextContains("q1 report"),
                Filter.CustomFieldEquals("f_client", FieldValue.Text("Acme")),
            ),
        )
        assertTrue(filter.matches(task))
        assertFalse(Filter.Not(Filter.HasTag("finance")).matches(task))
        assertFalse(Filter.CustomFieldEquals("f_client", FieldValue.Text("Other")).matches(task))
    }

    @Test
    fun monthly31stSkipsShorterMonths() {
        val anchor = LocalDate(2026, Month.JANUARY, 31)
        val rule = Recurrence(
            frequency = RecurrenceFrequency.MONTHLY,
            monthlyMode = MonthlyMode.DAY_OF_MONTH,
            end = RecurrenceEnd.Until(LocalDate(2026, Month.JUNE, 30)),
        )
        val dates = RecurrenceExpander.expandDates(
            anchorDate = anchor,
            rule = rule,
            rangeStart = anchor,
            rangeEndInclusive = LocalDate(2026, Month.JUNE, 30),
        )
        assertEquals(
            listOf(
                LocalDate(2026, Month.JANUARY, 31),
                LocalDate(2026, Month.MARCH, 31),
                LocalDate(2026, Month.MAY, 31),
            ),
            dates,
        )
    }

    @Test
    fun monthlyWeekdayPositionMatchesSecondTuesday() {
        // 2026-01-13 is the 2nd Tuesday of January
        val anchor = LocalDate(2026, Month.JANUARY, 13)
        assertEquals(2, RecurrenceExpander.weekdayPositionOf(anchor))
        val rule = Recurrence(
            frequency = RecurrenceFrequency.MONTHLY,
            monthlyMode = MonthlyMode.WEEKDAY_POSITION,
            end = RecurrenceEnd.Count(3),
        )
        val dates = RecurrenceExpander.expandDates(
            anchorDate = anchor,
            rule = rule,
            rangeStart = anchor,
            rangeEndInclusive = LocalDate(2026, Month.APRIL, 30),
        )
        assertEquals(3, dates.size)
        dates.forEach { d ->
            assertEquals(DayOfWeek.TUESDAY, d.dayOfWeek)
            assertEquals(2, RecurrenceExpander.weekdayPositionOf(d))
        }
    }

    @Test
    fun localTimedRecurrenceKeepsWallClockTimeAndAppliesExceptions() {
        val span = TimeSpan.LocalTimed(
            anchorDate = LocalDate(2026, Month.MARCH, 1),
            startTime = LocalTime(9, 0),
            duration = 1.hours,
            timeZoneId = "UTC",
        )
        val exceptions = mapOf(
            LocalDate(2026, Month.MARCH, 2) to RecurrenceException(
                seriesId = "s1",
                originalDate = LocalDate(2026, Month.MARCH, 2),
                cancelled = true,
            ),
            LocalDate(2026, Month.MARCH, 3) to RecurrenceException(
                seriesId = "s1",
                originalDate = LocalDate(2026, Month.MARCH, 3),
                overrideTitle = "Moved standup",
            ),
        )
        val expanded = RecurrenceExpander.expandTimeSpan(
            time = span,
            rule = Recurrence(frequency = RecurrenceFrequency.DAILY, end = RecurrenceEnd.Count(3)),
            rangeStart = LocalDate(2026, Month.MARCH, 1),
            rangeEndInclusive = LocalDate(2026, Month.MARCH, 10),
            timeZone = TimeZone.UTC,
            exceptions = exceptions,
        )
        assertEquals(2, expanded.size)
        assertEquals(LocalDate(2026, Month.MARCH, 1), expanded[0].originalDate)
        assertEquals(LocalDate(2026, Month.MARCH, 3), expanded[1].originalDate)
        assertEquals("Moved standup", expanded[1].overrideTitle)
        expanded.forEach { ex ->
            val timed = ex.time as TimeSpan.Timed
            assertEquals(LocalTime(9, 0), timed.localStartTime)
            assertEquals(1.hours, timed.duration)
        }
    }

    @Test
    fun missedPolicySkipMarksOccurrenceCompleteAndSkipped() {
        val anchor = LocalDate(2026, Month.JANUARY, 4)
        val rule = Recurrence(
            frequency = RecurrenceFrequency.WEEKLY,
            end = RecurrenceEnd.Count(2),
            deadlineMode = DeadlineMode.PER_OCCURRENCE,
            dueOffset = 2.days,
            missedPolicy = MissedPolicy.SKIP,
            timeZoneId = "UTC",
        )
        val slots = RecurrenceExpander.expandTaskSlots(
            anchorDate = anchor,
            startTime = LocalTime(9, 0),
            rule = rule,
            now = Instant.parse("2026-01-08T09:00:00Z"),
            rangeStart = LocalDate(2026, Month.JANUARY, 1),
            rangeEndInclusive = LocalDate(2026, Month.JANUARY, 31),
            occurrenceStates = emptyMap(),
        )
        assertEquals(2, slots.size)
        assertTrue(slots[0].skipped)
        assertEquals(Status.Complete, slots[0].status)
        assertFalse(slots[1].skipped)
        assertEquals(Status.Active, slots[1].status)
    }

    @Test
    fun missedPolicyRescheduleShiftsWeeklySeriesForwardAndKeepsCount() {
        val anchor = LocalDate(2026, Month.JANUARY, 4)
        val rule = Recurrence(
            frequency = RecurrenceFrequency.WEEKLY,
            end = RecurrenceEnd.Count(4),
            deadlineMode = DeadlineMode.PER_OCCURRENCE,
            dueOffset = 2.days,
            missedPolicy = MissedPolicy.RESCHEDULE,
            timeZoneId = "UTC",
        )
        val slots = RecurrenceExpander.expandTaskSlots(
            anchorDate = anchor,
            startTime = LocalTime(9, 0),
            rule = rule,
            now = Instant.parse("2026-01-08T09:00:00Z"),
            rangeStart = LocalDate(2026, Month.JANUARY, 1),
            rangeEndInclusive = LocalDate(2026, Month.FEBRUARY, 15),
            occurrenceStates = emptyMap(),
        )
        assertEquals(
            listOf(
                LocalDate(2026, Month.JANUARY, 11),
                LocalDate(2026, Month.JANUARY, 18),
                LocalDate(2026, Month.JANUARY, 25),
                LocalDate(2026, Month.FEBRUARY, 1),
            ),
            slots.map { it.originalDate },
        )
    }

    @Test
    fun wholeSeriesMissedWhenNextSlotBeginsOrSeriesDeadlinePasses() {
        val anchor = LocalDate(2026, Month.JANUARY, 4)
        val seriesDeadline = Instant.parse("2026-01-20T17:00:00Z")
        val rule = Recurrence(
            frequency = RecurrenceFrequency.WEEKLY,
            end = RecurrenceEnd.Count(2),
            deadlineMode = DeadlineMode.WHOLE_SERIES,
            missedPolicy = MissedPolicy.SKIP,
            timeZoneId = "UTC",
        )
        val slots = RecurrenceExpander.expandTaskSlots(
            anchorDate = anchor,
            startTime = LocalTime(9, 0),
            rule = rule,
            now = Instant.parse("2026-01-12T09:00:00Z"),
            rangeStart = LocalDate(2026, Month.JANUARY, 1),
            rangeEndInclusive = LocalDate(2026, Month.JANUARY, 31),
            occurrenceStates = emptyMap(),
            seriesDeadline = seriesDeadline,
        )
        assertEquals(2, slots.size)
        assertEquals(seriesDeadline, slots[0].dueBy)
        assertTrue(slots[0].skipped) // Jan 4 missed because Jan 11 slot already started
        assertFalse(slots[1].skipped) // Jan 11 not past seriesDeadline yet
    }
}
