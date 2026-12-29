package core.diem.lib

import core.diem.lib.domain.CalendarProjection
import core.diem.lib.model.Event
import core.diem.lib.model.Filter
import core.diem.lib.model.Recurrence
import core.diem.lib.model.RecurrenceException
import core.diem.lib.model.RecurrenceFrequency
import core.diem.lib.model.RecurrencePreset
import core.diem.lib.model.Strength
import core.diem.lib.model.TimeSpan
import core.diem.lib.model.Window
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

class CalendarProjectionTest {

    private val utc = TimeZone.UTC

    @Test
    fun recurringEventsAndWindowsRenderPastAndFarFuture() {
        val anchor = LocalDate(2026, 12, 1)
        val dailyEvent = Event(
            id = "ev_daily",
            workspaceId = "ws_work",
            title = "Daily Check-in",
            time = TimeSpan.LocalTimed(anchor, LocalTime(9, 0), 1.hours, "UTC"),
            recurrence = Recurrence.fromPreset(RecurrencePreset.DAILY, anchor, "UTC"),
        )
        val weekdayWindow = Window(
            id = "win_work",
            workspaceId = "ws_work",
            title = "Work Hours",
            time = TimeSpan.LocalTimed(anchor, LocalTime(9, 0), 8.hours, "UTC"),
            recurrence = Recurrence.fromPreset(RecurrencePreset.EVERY_WEEKDAY, anchor, "UTC"),
            rule = Filter.InWorkspace("ws_work"),
            strength = Strength.REQUIRED,
        )

        // Far future week (60+ days after anchor, well past the 14-day scheduler horizon)
        val farStart = LocalDate(2027, 2, 1) // Monday
        val farEnd = LocalDate(2027, 2, 7) // Sunday
        val projected = CalendarProjection.project(
            items = listOf(dailyEvent, weekdayWindow),
            exceptions = emptyList(),
            rangeStart = farStart,
            rangeEndInclusive = farEnd,
            timeZone = utc,
        )
        assertEquals(7, projected.events.size)
        assertEquals(5, projected.windows.size) // Mon-Fri
        assertTrue(projected.events.all { it.event.title == "Daily Check-in" })
    }

    @Test
    fun midnightSpanningEventAndWindowClipAcrossBothDays() {
        val startDate = LocalDate(2026, 12, 28)
        val nightShift = Event(
            id = "ev_night",
            workspaceId = "ws_work",
            title = "Night Maintenance",
            time = TimeSpan.LocalTimed(startDate, LocalTime(22, 0), 4.hours, "UTC"), // 22:00 -> 02:00 next day
            recurrence = Recurrence(frequency = RecurrenceFrequency.DAILY, timeZoneId = "UTC"),
        )
        val nightWindow = Window(
            id = "win_night",
            workspaceId = "ws_work",
            title = "Overnight Window",
            time = TimeSpan.LocalTimed(startDate, LocalTime(23, 0), 5.hours, "UTC"), // 23:00 -> 04:00 next day
            recurrence = Recurrence(frequency = RecurrenceFrequency.DAILY, timeZoneId = "UTC"),
            rule = Filter.InWorkspace("ws_personal"), // intentional mismatch
            strength = Strength.REQUIRED,
        )

        // View only the NEXT day (2026-12-29): must still include the overnight tail from 2026-12-28!
        val nextDay = LocalDate(2026, 12, 29)
        val projected = CalendarProjection.project(
            items = listOf(nightShift, nightWindow),
            exceptions = emptyList(),
            rangeStart = nextDay,
            rangeEndInclusive = nextDay,
            timeZone = utc,
        )

        val (dayStart, dayEnd) = CalendarProjection.dayBounds(nextDay, utc)
        assertEquals(2, projected.events.size) // Tail of Dec 28 (00:00-02:00) + start of Dec 29 (22:00-24:00)
        assertEquals(2, projected.windows.size)

        val tailEvent = projected.events.first()
        assertEquals(LocalDate(2026, 12, 28), tailEvent.originalDate)
        assertTrue(tailEvent.violatesWindow) // Overlaps overnight Required window with mismatched rule

        val tailSlice = CalendarProjection.clipToDay(tailEvent.start, tailEvent.end, dayStart, dayEnd)
        assertNotNull(tailSlice)
        assertEquals(0L, tailSlice.startMinutes)
        assertEquals(120L, tailSlice.durationMinutes)
        assertTrue(tailSlice.continuesFromPrevDay)
        assertFalse(tailSlice.continuesToNextDay)

        val headEvent = projected.events.last()
        val headSlice = CalendarProjection.clipToDay(headEvent.start, headEvent.end, dayStart, dayEnd)
        assertNotNull(headSlice)
        assertEquals(22 * 60L, headSlice.startMinutes)
        assertEquals(120L, headSlice.durationMinutes)
        assertFalse(headSlice.continuesFromPrevDay)
        assertTrue(headSlice.continuesToNextDay)
    }

    @Test
    fun recurrenceExceptionsCancelAndOverrideSingleOccurrence() {
        val anchor = LocalDate(2026, 12, 28)
        val standup = Event(
            id = "ev_standup",
            workspaceId = "ws_work",
            title = "Standup",
            time = TimeSpan.LocalTimed(anchor, LocalTime(9, 30), 1.hours, "UTC"),
            recurrence = Recurrence.fromPreset(RecurrencePreset.DAILY, anchor, "UTC"),
        )
        val exceptions = listOf(
            RecurrenceException(seriesId = "ev_standup", originalDate = LocalDate(2026, 12, 29), cancelled = true),
            RecurrenceException(
                seriesId = "ev_standup",
                originalDate = LocalDate(2026, 12, 30),
                overrideTitle = "Retro Standup",
            ),
        )
        val projected = CalendarProjection.project(
            items = listOf(standup),
            exceptions = exceptions,
            rangeStart = anchor,
            rangeEndInclusive = LocalDate(2026, 12, 30),
            timeZone = utc,
        )
        assertEquals(2, projected.events.size)
        assertEquals("Standup", projected.events[0].event.title)
        assertEquals("Retro Standup", projected.events[1].event.title)
    }

    @Test
    fun overlapLanesSeparateSimultaneousItemsAndKeepDisjointFullWidth() {
        val day = LocalDate(2026, 12, 28)
        val (dayStart, dayEnd) = CalendarProjection.dayBounds(day, utc)
        val slices = listOf(
            "A" to CalendarProjection.clipToDay(dayStart + 9.hours, dayStart + 11.hours, dayStart, dayEnd)!!,
            "B" to CalendarProjection.clipToDay(dayStart + 10.hours, dayStart + 12.hours, dayStart, dayEnd)!!,
            "C" to CalendarProjection.clipToDay(dayStart + 14.hours, dayStart + 15.hours, dayStart, dayEnd)!!,
        )
        val laned = CalendarProjection.assignLanes(slices) { it.second }
        val byKey = laned.associateBy { it.item.first }
        assertEquals(2, byKey["A"]!!.totalLanes)
        assertEquals(2, byKey["B"]!!.totalLanes)
        assertTrue(byKey["A"]!!.lane != byKey["B"]!!.lane)
        assertEquals(1, byKey["C"]!!.totalLanes)
        assertEquals(0, byKey["C"]!!.lane)
    }
}
