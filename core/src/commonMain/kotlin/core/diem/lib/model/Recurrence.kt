package core.diem.lib.model

import core.diem.lib.entities.Status
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Instant

@Serializable
enum class RecurrenceFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
}

@Serializable
enum class MonthlyMode {
    DAY_OF_MONTH,
    WEEKDAY_POSITION,
}

@Serializable
sealed interface RecurrenceEnd {
    @Serializable
    @SerialName("never")
    data object Never : RecurrenceEnd

    @Serializable
    @SerialName("until")
    data class Until(
        @Serializable(with = LocalDateIsoSerializer::class) val date: LocalDate,
    ) : RecurrenceEnd

    @Serializable
    @SerialName("count")
    data class Count(val count: Int) : RecurrenceEnd
}

@Serializable
enum class DeadlineMode {
    PER_OCCURRENCE,
    WHOLE_SERIES,
}

@Serializable
enum class MissedPolicy {
    SKIP,
    RESCHEDULE,
}

@Serializable
enum class EditScope {
    THIS_ONE,
    THIS_AND_FOLLOWING,
    ALL,
}

@Serializable
enum class RecurrencePreset {
    NONE,
    DAILY,
    WEEKLY,
    MONTHLY_ON_WEEKDAY,
    ANNUALLY,
    EVERY_WEEKDAY,
    CUSTOM,
}

@Serializable
data class Recurrence(
    val frequency: RecurrenceFrequency,
    val interval: Int = 1,
    val byDays: Set<DayOfWeek> = emptySet(),
    val monthlyMode: MonthlyMode = MonthlyMode.DAY_OF_MONTH,
    val end: RecurrenceEnd = RecurrenceEnd.Never,
    val deadlineMode: DeadlineMode = DeadlineMode.PER_OCCURRENCE,
    @Serializable(with = DurationIsoSerializer::class) val safeOffset: Duration? = null,
    @Serializable(with = DurationIsoSerializer::class) val dueOffset: Duration? = null,
    val missedPolicy: MissedPolicy = MissedPolicy.SKIP,
    val timeZoneId: String = "UTC",
) {
    companion object {
        fun fromPreset(
            preset: RecurrencePreset,
            anchorDate: LocalDate,
            timeZoneId: String = "UTC",
        ): Recurrence? = when (preset) {
            RecurrencePreset.NONE -> null
            RecurrencePreset.DAILY -> Recurrence(
                frequency = RecurrenceFrequency.DAILY,
                timeZoneId = timeZoneId,
            )
            RecurrencePreset.WEEKLY -> Recurrence(
                frequency = RecurrenceFrequency.WEEKLY,
                byDays = setOf(anchorDate.dayOfWeek),
                timeZoneId = timeZoneId,
            )
            RecurrencePreset.MONTHLY_ON_WEEKDAY -> Recurrence(
                frequency = RecurrenceFrequency.MONTHLY,
                monthlyMode = MonthlyMode.WEEKDAY_POSITION,
                timeZoneId = timeZoneId,
            )
            RecurrencePreset.ANNUALLY -> Recurrence(
                frequency = RecurrenceFrequency.YEARLY,
                timeZoneId = timeZoneId,
            )
            RecurrencePreset.EVERY_WEEKDAY -> Recurrence(
                frequency = RecurrenceFrequency.WEEKLY,
                byDays = setOf(
                    DayOfWeek.MONDAY,
                    DayOfWeek.TUESDAY,
                    DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY,
                ),
                timeZoneId = timeZoneId,
            )
            RecurrencePreset.CUSTOM -> Recurrence(
                frequency = RecurrenceFrequency.WEEKLY,
                byDays = setOf(anchorDate.dayOfWeek),
                timeZoneId = timeZoneId,
            )
        }
    }

    fun summary(anchorDate: LocalDate? = null): String {
        val every = if (interval == 1) "" else "Every $interval "
        val base = when (frequency) {
            RecurrenceFrequency.DAILY -> if (interval == 1) "Daily" else "${every}days"
            RecurrenceFrequency.WEEKLY -> {
                val weekdays = setOf(
                    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY, DayOfWeek.FRIDAY,
                )
                if (interval == 1 && byDays == weekdays) "Every weekday"
                else {
                    val daysText = byDays.sortedBy { it.ordinal }
                        .joinToString(", ") { it.name.take(3).lowercase().replaceFirstChar { c -> c.uppercase() } }
                    val prefix = if (interval == 1) "Weekly" else "${every}weeks"
                    if (daysText.isEmpty()) prefix else "$prefix on $daysText"
                }
            }
            RecurrenceFrequency.MONTHLY -> {
                val prefix = if (interval == 1) "Monthly" else "${every}months"
                if (monthlyMode == MonthlyMode.WEEKDAY_POSITION && anchorDate != null) {
                    val pos = RecurrenceExpander.weekdayPositionOf(anchorDate)
                    val ord = when (pos) {
                        1 -> "1st"
                        2 -> "2nd"
                        3 -> "3rd"
                        4 -> "4th"
                        else -> "last"
                    }
                    "$prefix on $ord ${anchorDate.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }}"
                } else prefix
            }
            RecurrenceFrequency.YEARLY -> if (interval == 1) "Annually" else "${every}years"
        }
        val endText = when (val e = end) {
            RecurrenceEnd.Never -> ""
            is RecurrenceEnd.Until -> " until ${e.date}"
            is RecurrenceEnd.Count -> ", ${e.count} times"
        }
        return base + endText
    }
}

@Serializable
data class RecurrenceException(
    val seriesId: ItemId,
    @Serializable(with = LocalDateIsoSerializer::class) val originalDate: LocalDate,
    val cancelled: Boolean = false,
    val overrideTitle: String? = null,
    val overrideNote: String? = null,
    val overrideTime: TimeSpan? = null,
    @Serializable(with = InstantIsoSerializer::class) val overrideStartsAt: Instant? = null,
    val overrideFields: Map<FieldId, FieldValue>? = null,
)

@Serializable
data class OccurrenceState(
    val seriesId: ItemId,
    @Serializable(with = LocalDateIsoSerializer::class) val originalDate: LocalDate,
    val status: Status = Status.Active,
    val skipped: Boolean = false,
    val completedSubtaskIds: Set<ItemId> = emptySet(),
)

/**
 * Pure RRULE-style occurrence generator keeping local time & time zone intact
 * and skipping shorter months (e.g. 31st skips February/April/etc.).
 */
object RecurrenceExpander {

    fun expandDates(
        anchorDate: LocalDate,
        rule: Recurrence?,
        rangeStart: LocalDate,
        rangeEndInclusive: LocalDate,
        maxSafetyIterations: Int = 2000,
    ): List<LocalDate> {
        if (rangeEndInclusive < rangeStart) return emptyList()
        if (rule == null) {
            return if (anchorDate in rangeStart..rangeEndInclusive) listOf(anchorDate) else emptyList()
        }
        val safeInterval = rule.interval.coerceAtLeast(1)
        val result = mutableListOf<LocalDate>()
        var emittedTotal = 0

        fun withinLimit(date: LocalDate): Boolean = when (val end = rule.end) {
            RecurrenceEnd.Never -> true
            is RecurrenceEnd.Until -> date <= end.date
            is RecurrenceEnd.Count -> emittedTotal < end.count.coerceAtLeast(0)
        }

        when (rule.frequency) {
            RecurrenceFrequency.DAILY -> {
                var current = anchorDate
                var steps = 0
                while (current <= rangeEndInclusive && steps < maxSafetyIterations) {
                    if (!withinLimit(current)) break
                    emittedTotal++
                    if (current >= rangeStart) result.add(current)
                    current = current.plus(safeInterval, DateTimeUnit.DAY)
                    steps++
                }
            }

            RecurrenceFrequency.WEEKLY -> {
                val targetDays = rule.byDays.ifEmpty { setOf(anchorDate.dayOfWeek) }
                // Monday of the anchor week
                val weekStartOffset = anchorDate.dayOfWeek.ordinal
                var weekStart = anchorDate.plus(-weekStartOffset, DateTimeUnit.DAY)
                var steps = 0
                while (weekStart <= rangeEndInclusive && steps < maxSafetyIterations) {
                    for (day in targetDays.sortedBy { it.ordinal }) {
                        val candidate = weekStart.plus(day.ordinal, DateTimeUnit.DAY)
                        if (candidate < anchorDate) continue
                        if (!withinLimit(candidate)) return result
                        emittedTotal++
                        if (candidate in rangeStart..rangeEndInclusive) {
                            result.add(candidate)
                        }
                        if (candidate > rangeEndInclusive && rule.end !is RecurrenceEnd.Count) {
                            // Keep checking only within current week
                        }
                    }
                    weekStart = weekStart.plus(safeInterval * 7, DateTimeUnit.DAY)
                    steps++
                }
            }

            RecurrenceFrequency.MONTHLY -> {
                val targetPos = weekdayPositionOf(anchorDate)
                val targetDow = anchorDate.dayOfWeek
                val targetDay = anchorDate.day
                var monthOffset = 0
                var steps = 0
                while (steps < maxSafetyIterations) {
                    val monthStart = LocalDate(anchorDate.year, anchorDate.month, 1)
                        .plus(DatePeriod(months = monthOffset))
                    if (monthStart > rangeEndInclusive) break
                    val candidate: LocalDate? = when (rule.monthlyMode) {
                        MonthlyMode.DAY_OF_MONTH -> {
                            val daysInMonth = daysInMonth(monthStart.year, monthStart.month)
                            if (targetDay <= daysInMonth) {
                                LocalDate(monthStart.year, monthStart.month, targetDay)
                            } else {
                                null // 31st skips shorter months per iCalendar RRULE
                            }
                        }
                        MonthlyMode.WEEKDAY_POSITION -> nthWeekdayOfMonth(
                            year = monthStart.year,
                            month = monthStart.month,
                            dayOfWeek = targetDow,
                            position = targetPos,
                        )
                    }
                    if (candidate != null && candidate >= anchorDate) {
                        if (!withinLimit(candidate)) break
                        emittedTotal++
                        if (candidate in rangeStart..rangeEndInclusive) {
                            result.add(candidate)
                        }
                    }
                    monthOffset += safeInterval
                    steps++
                }
            }

            RecurrenceFrequency.YEARLY -> {
                var yearOffset = 0
                var steps = 0
                while (steps < maxSafetyIterations) {
                    val targetYear = anchorDate.year + yearOffset
                    val monthStart = LocalDate(targetYear, anchorDate.month, 1)
                    if (monthStart > rangeEndInclusive) break
                    val days = daysInMonth(targetYear, anchorDate.month)
                    if (anchorDate.day <= days) {
                        val candidate = LocalDate(targetYear, anchorDate.month, anchorDate.day)
                        if (!withinLimit(candidate)) break
                        emittedTotal++
                        if (candidate in rangeStart..rangeEndInclusive) {
                            result.add(candidate)
                        }
                    }
                    yearOffset += safeInterval
                    steps++
                }
            }
        }
        return result
    }

    /**
     * Generates all occurrences for a repeating task applying SKIP or RESCHEDULE missed policies.
     * - Count-based rules keep N occurrences when rescheduled.
     * - Until-based rules extend the last slot forward by one slot per missed occurrence.
     */
    fun expandTaskSlots(
        anchorDate: LocalDate,
        startTime: LocalTime,
        rule: Recurrence,
        now: Instant,
        rangeStart: LocalDate,
        rangeEndInclusive: LocalDate,
        occurrenceStates: Map<LocalDate, OccurrenceState>,
        seriesDeadline: Instant? = null,
    ): List<ExpandedTaskSlot> {
        val tz = runCatching { TimeZone.of(rule.timeZoneId) }.getOrDefault(TimeZone.UTC)
        val rawDates = expandDates(anchorDate, rule, anchorDate, rangeEndInclusive.plus(DatePeriod(months = 2)))
        val effectiveDates = if (rule.missedPolicy == MissedPolicy.RESCHEDULE) {
            val unboundedRule = rule.copy(end = RecurrenceEnd.Never)
            val extendedPool = expandDates(
                anchorDate = anchorDate,
                rule = unboundedRule,
                rangeStart = anchorDate,
                rangeEndInclusive = rangeEndInclusive.plus(DatePeriod(years = 1)),
            )
            // Keep completed/skipped occurrences as-is; count unfinished missed occurrences.
            val keptDone = mutableListOf<LocalDate>()
            var missedCount = 0
            for (i in rawDates.indices) {
                val date = rawDates[i]
                val state = occurrenceStates[date]
                val isDone = state?.status == Status.Complete || state?.skipped == true
                if (isDone) {
                    keptDone.add(date)
                } else {
                    val nextSlotStart = rawDates.getOrNull(i + 1)?.atTime(startTime)?.toInstant(tz)
                    if (isOccurrenceMissed(date, startTime, rule, tz, now, seriesDeadline, nextSlotStart)) {
                        missedCount++
                    }
                }
            }
            if (missedCount == 0) {
                rawDates
            } else {
                // Shift every unfinished slot forward by missedCount slots on the unbounded pool,
                // keeping N total occurrences for Count rules and extending the last slot for Until rules.
                val firstUnfinishedRawIndex = rawDates.indexOfFirst { d ->
                    val st = occurrenceStates[d]
                    val isDone = st?.status == Status.Complete || st?.skipped == true
                    !isDone
                }
                if (firstUnfinishedRawIndex < 0) {
                    rawDates
                } else {
                    val plannedTotal = when (val end = rule.end) {
                        is RecurrenceEnd.Count -> end.count.coerceAtLeast(0)
                        else -> rawDates.size
                    }
                    val remainingNeeded = (plannedTotal - keptDone.size).coerceAtLeast(0)
                    val startPoolIdx = (firstUnfinishedRawIndex + missedCount).coerceAtMost(extendedPool.size)
                    val shifted = extendedPool.drop(startPoolIdx).take(remainingNeeded)
                    (keptDone + shifted).distinct().sorted()
                }
            }
        } else {
            rawDates
        }

        return effectiveDates.mapIndexedNotNull { idx, date ->
            if (date !in rangeStart..rangeEndInclusive) return@mapIndexedNotNull null
            val slotStart = date.atTime(startTime).toInstant(tz)
            val nextSlotStart = effectiveDates.getOrNull(idx + 1)?.atTime(startTime)?.toInstant(tz)
            val state = occurrenceStates[date]
            val missed = isOccurrenceMissed(date, startTime, rule, tz, now, seriesDeadline, nextSlotStart)
            val effectiveSkipped = state?.skipped == true ||
                (rule.missedPolicy == MissedPolicy.SKIP && missed && state?.status != Status.Complete)
            val effectiveStatus = when {
                effectiveSkipped -> Status.Complete
                state != null -> state.status
                else -> Status.Active
            }
            val safeBy = when (rule.deadlineMode) {
                DeadlineMode.PER_OCCURRENCE -> rule.safeOffset?.let { slotStart + it }
                DeadlineMode.WHOLE_SERIES -> null
            }
            val dueBy = when (rule.deadlineMode) {
                DeadlineMode.PER_OCCURRENCE -> rule.dueOffset?.let { slotStart + it }
                DeadlineMode.WHOLE_SERIES -> seriesDeadline
            }
            ExpandedTaskSlot(
                originalDate = date,
                slotStart = slotStart,
                safeBy = safeBy,
                dueBy = dueBy,
                status = effectiveStatus,
                skipped = effectiveSkipped,
                missed = missed && effectiveStatus != Status.Complete,
            )
        }
    }

    private fun isOccurrenceMissed(
        date: LocalDate,
        startTime: LocalTime,
        rule: Recurrence,
        tz: TimeZone,
        now: Instant,
        seriesDeadline: Instant? = null,
        nextSlotStart: Instant? = null,
    ): Boolean {
        val slotStart = date.atTime(startTime).toInstant(tz)
        return when (rule.deadlineMode) {
            DeadlineMode.PER_OCCURRENCE -> {
                val deadline = rule.dueOffset?.let { slotStart + it }
                    ?: rule.safeOffset?.let { slotStart + it }
                deadline != null && now > deadline
            }
            DeadlineMode.WHOLE_SERIES -> {
                val passedNextSlot = nextSlotStart != null && now >= nextSlotStart
                val passedSeriesDeadline = seriesDeadline != null && now > seriesDeadline
                passedNextSlot || passedSeriesDeadline
            }
        }
    }

    fun expandTimeSpan(
        time: TimeSpan,
        rule: Recurrence?,
        rangeStart: LocalDate,
        rangeEndInclusive: LocalDate,
        timeZone: TimeZone = TimeZone.UTC,
        exceptions: Map<LocalDate, RecurrenceException> = emptyMap(),
    ): List<ExpandedSpan> {
        val anchorDate = when (time) {
            is TimeSpan.Timed -> time.start.toLocalDateTime(timeZone).date
            is TimeSpan.AllDay -> time.startDate
            is TimeSpan.LocalTimed -> time.anchorDate
        }
        val dates = expandDates(anchorDate, rule, rangeStart, rangeEndInclusive)
        val spanLengthDays = when (time) {
            is TimeSpan.AllDay -> {
                var d = time.startDate
                var count = 0
                while (d < time.endDateInclusive && count < 366) {
                    d = d.plus(1, DateTimeUnit.DAY)
                    count++
                }
                count
            }
            else -> 0
        }
        return dates.mapNotNull { originalDate ->
            val ex = exceptions[originalDate]
            if (ex?.cancelled == true) return@mapNotNull null
            val effectiveTime = ex?.overrideTime ?: when (time) {
                is TimeSpan.Timed -> {
                    val tz = time.timeZoneId?.let { runCatching { TimeZone.of(it) }.getOrNull() } ?: timeZone
                    val localStart = time.localStartTime ?: time.start.toLocalDateTime(tz).time
                    val startInstant = originalDate.atTime(localStart).toInstant(tz)
                    TimeSpan.Timed(
                        start = startInstant,
                        end = startInstant + time.duration,
                        localStartTime = localStart,
                        timeZoneId = tz.id,
                    )
                }
                is TimeSpan.AllDay -> TimeSpan.AllDay(
                    startDate = originalDate,
                    endDateInclusive = originalDate.plus(spanLengthDays, DateTimeUnit.DAY),
                )
                is TimeSpan.LocalTimed -> time.toTimedOn(originalDate)
            }
            ExpandedSpan(
                originalDate = originalDate,
                time = effectiveTime,
                overrideTitle = ex?.overrideTitle,
                overrideNote = ex?.overrideNote,
            )
        }
    }

    fun weekdayPositionOf(date: LocalDate): Int = ((date.day - 1) / 7) + 1

    fun daysInMonth(year: Int, month: Month): Int = when (month) {
        Month.JANUARY, Month.MARCH, Month.MAY, Month.JULY, Month.AUGUST, Month.OCTOBER, Month.DECEMBER -> 31
        Month.APRIL, Month.JUNE, Month.SEPTEMBER, Month.NOVEMBER -> 30
        Month.FEBRUARY -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
    }

    fun nthWeekdayOfMonth(year: Int, month: Month, dayOfWeek: DayOfWeek, position: Int): LocalDate? {
        val total = daysInMonth(year, month)
        if (position < 0) {
            for (d in total downTo 1) {
                val date = LocalDate(year, month, d)
                if (date.dayOfWeek == dayOfWeek) return date
            }
            return null
        }
        var seen = 0
        for (d in 1..total) {
            val date = LocalDate(year, month, d)
            if (date.dayOfWeek == dayOfWeek) {
                seen++
                if (seen == position) return date
            }
        }
        return null
    }
}

data class ExpandedSpan(
    val originalDate: LocalDate,
    val time: TimeSpan,
    val overrideTitle: String? = null,
    val overrideNote: String? = null,
)

data class ExpandedTaskSlot(
    val originalDate: LocalDate,
    val slotStart: Instant,
    val safeBy: Instant?,
    val dueBy: Instant?,
    val status: Status,
    val skipped: Boolean,
    val missed: Boolean,
)
