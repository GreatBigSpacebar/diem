package core.diem.lib.domain

import core.diem.lib.model.Event
import core.diem.lib.model.Item
import core.diem.lib.model.RecurrenceException
import core.diem.lib.model.RecurrenceExpander
import core.diem.lib.model.Strength
import core.diem.lib.model.TimeSpan
import core.diem.lib.model.Window
import core.diem.lib.model.WorkspaceId
import core.diem.lib.model.toTimedBounds
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Projected events and windows for any arbitrary visible calendar range.
 *
 * Unlike [SchedulerEngine] (which is bounded to now..horizonDays and only includes
 * windows enabled by presets), [CalendarProjection] expands:
 * - ALL events & windows (filtered optionally by [workspaceFilter]) across past, current, or future dates
 * - Starting one day before [rangeStart] so overnight/midnight-spanning items clip accurately onto the first visible day
 * - Applying [RecurrenceException] cancellations and title/note/time overrides
 * - Flagging events that violate any overlapping Required window (even across midnight)
 */
data class CalendarRangeProjection(
    val events: List<ExpandedEventInstance>,
    val windows: List<ExpandedWindowInstance>,
)

object CalendarProjection {

    fun project(
        items: List<Item>,
        exceptions: List<RecurrenceException>,
        rangeStart: LocalDate,
        rangeEndInclusive: LocalDate,
        timeZone: TimeZone,
        workspaceFilter: WorkspaceId? = null,
    ): CalendarRangeProjection {
        val visibleStartInstant = rangeStart.atTime(0, 0).toInstant(timeZone)
        val visibleEndInstant = rangeEndInclusive.plus(1, DateTimeUnit.DAY).atTime(0, 0).toInstant(timeZone)
        // Expand 1 day early so overnight items (e.g. 22:00 -> 02:00) render their post-midnight tail on rangeStart.
        val expandStart = rangeStart.plus(-1, DateTimeUnit.DAY)
        val exceptionsBySeries = exceptions.groupBy { it.seriesId }
            .mapValues { (_, list) -> list.associateBy { it.originalDate } }

        val allWindows = items.filterIsInstance<Window>()
        val allEvents = items.filterIsInstance<Event>()

        // Expand ALL windows (global constraint check needs every Required window regardless of filter)
        val expandedAllWindows = allWindows.flatMap { window ->
            RecurrenceExpander.expandTimeSpan(
                time = window.time,
                rule = window.recurrence,
                rangeStart = expandStart,
                rangeEndInclusive = rangeEndInclusive,
                timeZone = timeZone,
                exceptions = exceptionsBySeries[window.id].orEmpty(),
            ).mapNotNull { span ->
                val (s, e) = span.time.toTimedBounds(timeZone)
                if (e <= visibleStartInstant || s >= visibleEndInstant) return@mapNotNull null
                ExpandedWindowInstance(
                    window = window.copy(
                        title = span.overrideTitle ?: window.title,
                        note = span.overrideNote ?: window.note,
                    ),
                    originalDate = span.originalDate,
                    start = s,
                    end = e,
                )
            }
        }

        val visibleWindows = expandedAllWindows.filter {
            workspaceFilter == null || it.window.workspaceId == workspaceFilter
        }

        val visibleEvents = allEvents
            .filter { workspaceFilter == null || it.workspaceId == workspaceFilter }
            .flatMap { event ->
                RecurrenceExpander.expandTimeSpan(
                    time = event.time,
                    rule = event.recurrence,
                    rangeStart = expandStart,
                    rangeEndInclusive = rangeEndInclusive,
                    timeZone = timeZone,
                    exceptions = exceptionsBySeries[event.id].orEmpty(),
                ).mapNotNull { span ->
                    val (s, e) = span.time.toTimedBounds(timeZone)
                    if (e <= visibleStartInstant || s >= visibleEndInstant) return@mapNotNull null
                    val violates = expandedAllWindows.any { wi ->
                        wi.window.strength == Strength.REQUIRED &&
                            s < wi.end && wi.start < e &&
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

        return CalendarRangeProjection(
            events = visibleEvents.sortedWith(compareBy({ it.start }, { it.event.title })),
            windows = visibleWindows.sortedWith(compareBy({ it.start }, { it.window.title })),
        )
    }

    /**
     * Helper describing how a timed item occupies a single day column [dayStart, dayEnd].
     */
    fun clipToDay(
        itemStart: Instant,
        itemEnd: Instant,
        dayStart: Instant,
        dayEnd: Instant,
        minDurationMinutes: Long = 20L,
    ): ClippedDaySlice? {
        if (itemEnd <= dayStart || itemStart >= dayEnd) return null
        val clampedStart = if (itemStart < dayStart) dayStart else itemStart
        val clampedEnd = if (itemEnd > dayEnd) dayEnd else itemEnd
        val startMin = (clampedStart - dayStart).inWholeMinutes.coerceIn(0, 1440)
        val rawDurMin = (clampedEnd - clampedStart).inWholeMinutes
        val durMin = rawDurMin.coerceAtLeast(minDurationMinutes).coerceAtMost(1440 - startMin).coerceAtLeast(1)
        return ClippedDaySlice(
            startMinutes = startMin,
            durationMinutes = durMin,
            continuesFromPrevDay = itemStart < dayStart,
            continuesToNextDay = itemEnd > dayEnd,
        )
    }

    /**
     * Assigns overlap columns/lanes so simultaneous timed items appear side-by-side instead of fully obscuring one another.
     */
    fun <T> assignLanes(
        items: List<T>,
        sliceOf: (T) -> ClippedDaySlice,
    ): List<LanedItem<T>> {
        if (items.isEmpty()) return emptyList()
        data class Entry<E>(val item: E, val slice: ClippedDaySlice, val lane: Int = 0)
        val sorted = items.map { it to sliceOf(it) }.sortedWith(
            compareBy({ it.second.startMinutes }, { -it.second.durationMinutes }),
        )

        val result = mutableListOf<LanedItem<T>>()
        var cluster = mutableListOf<Entry<T>>()
        var clusterEnd = -1L
        val laneEnds = mutableListOf<Long>()

        fun flushCluster() {
            if (cluster.isEmpty()) return
            val totalLanes = (cluster.maxOf { it.lane } + 1).coerceAtLeast(1)
            cluster.forEach { e ->
                result += LanedItem(
                    item = e.item,
                    slice = e.slice,
                    lane = e.lane,
                    totalLanes = totalLanes,
                )
            }
            cluster = mutableListOf()
            laneEnds.clear()
        }

        for ((item, slice) in sorted) {
            val start = slice.startMinutes
            val end = (slice.startMinutes + slice.durationMinutes).coerceAtMost(1440L)
            if (cluster.isNotEmpty() && start >= clusterEnd) {
                flushCluster()
            }
            var chosenLane = laneEnds.indexOfFirst { it <= start }
            if (chosenLane < 0) {
                chosenLane = laneEnds.size
                laneEnds.add(end)
            } else {
                laneEnds[chosenLane] = end
            }
            cluster.add(Entry(item, slice, chosenLane))
            if (end > clusterEnd || cluster.size == 1) clusterEnd = end
        }
        flushCluster()
        return result
    }

    fun dayBounds(date: LocalDate, timeZone: TimeZone): Pair<Instant, Instant> {
        val start = date.atTime(0, 0).toInstant(timeZone)
        val end = start + 1.days
        return start to end
    }
}

data class ClippedDaySlice(
    val startMinutes: Long,
    val durationMinutes: Long,
    val continuesFromPrevDay: Boolean,
    val continuesToNextDay: Boolean,
)

data class LanedItem<T>(
    val item: T,
    val slice: ClippedDaySlice,
    val lane: Int,
    val totalLanes: Int,
)
