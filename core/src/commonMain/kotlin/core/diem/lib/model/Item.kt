package core.diem.lib.model

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@Serializable
enum class ItemType {
    TASK,
    EVENT,
    WINDOW,
}

@Serializable
enum class Strength {
    REQUIRED,
    PREFERRED,
}

@Serializable
data class Dependency(
    val taskId: ItemId,
    val releaseOnCancel: Boolean = false,
    val inheritDeadline: Boolean = false,
)

/**
 * Time span for Events and Windows.
 * - Timed: exact Instant start and end (plus optional localTime/timeZone for recurrence DST stability).
 * - AllDay: inclusive calendar date range (startDate..endDateInclusive).
 */
@Serializable
sealed interface TimeSpan {
    @Serializable
    @SerialName("timed")
    data class Timed(
        @Serializable(with = InstantIsoSerializer::class) val start: Instant,
        @Serializable(with = InstantIsoSerializer::class) val end: Instant,
        @Serializable(with = LocalTimeIsoSerializer::class) val localStartTime: LocalTime? = null,
        val timeZoneId: String? = null,
    ) : TimeSpan {
        val duration: Duration
            get() = (end - start).coerceAtLeast(Duration.ZERO)
    }

    @Serializable
    @SerialName("all_day")
    data class AllDay(
        @Serializable(with = LocalDateIsoSerializer::class) val startDate: LocalDate,
        @Serializable(with = LocalDateIsoSerializer::class) val endDateInclusive: LocalDate = startDate,
    ) : TimeSpan

    /**
     * Local wall-clock recurring time span keeping local time & timezone so 09:00 stays 09:00 across DST.
     */
    @Serializable
    @SerialName("local_timed")
    data class LocalTimed(
        @Serializable(with = LocalDateIsoSerializer::class) val anchorDate: LocalDate,
        @Serializable(with = LocalTimeIsoSerializer::class) val startTime: LocalTime,
        @Serializable(with = DurationIsoSerializer::class) val duration: Duration,
        val timeZoneId: String,
    ) : TimeSpan {
        fun toTimedOn(date: LocalDate): Timed {
            val tz = runCatching { TimeZone.of(timeZoneId) }.getOrDefault(TimeZone.UTC)
            val startInstant = date.atTime(startTime).toInstant(tz)
            return Timed(
                start = startInstant,
                end = startInstant + duration,
                localStartTime = startTime,
                timeZoneId = timeZoneId,
            )
        }
    }
}

fun TimeSpan.toTimedBounds(timeZone: TimeZone): Pair<Instant, Instant> = when (this) {
    is TimeSpan.Timed -> start to end
    is TimeSpan.AllDay -> {
        val start = startDate.atTime(0, 0).toInstant(timeZone)
        val end = endDateInclusive.atTime(0, 0).toInstant(timeZone) + 1.days
        start to end
    }
    is TimeSpan.LocalTimed -> {
        val t = toTimedOn(anchorDate)
        t.start to t.end
    }
}

@Serializable
sealed interface Item {
    val id: ItemId
    val workspaceId: WorkspaceId
    val title: String
    val note: String
    val tags: Set<TagId>
    val fields: Map<FieldId, FieldValue>
    val createdAtOrder: Long

    val type: ItemType
        get() = when (this) {
            is Task -> ItemType.TASK
            is Event -> ItemType.EVENT
            is Window -> ItemType.WINDOW
        }
}

@Serializable
@SerialName("task")
data class Task(
    override val id: ItemId,
    override val workspaceId: WorkspaceId,
    override val title: String,
    override val note: String = "",
    override val tags: Set<TagId> = emptySet(),
    override val fields: Map<FieldId, FieldValue> = emptyMap(),
    override val createdAtOrder: Long = 0L,
    val parentId: ItemId? = null,
    val dependsOn: List<Dependency> = emptyList(),
    val status: Status = Status.Active,
    val priority: Priority = Priority.DEFAULT,
    @Serializable(with = InstantIsoSerializer::class) val startsAt: Instant? = null,
    @Serializable(with = DurationIsoSerializer::class) val estimate: Duration? = null,
    @Serializable(with = DurationIsoSerializer::class) val minBlock: Duration? = null,
    @Serializable(with = InstantIsoSerializer::class) val safeBy: Instant? = null,
    @Serializable(with = InstantIsoSerializer::class) val dueBy: Instant? = null,
    val recurrence: Recurrence? = null,
    val timeZoneId: String? = null,
) : Item {
    fun effectiveEstimate(defaultEstimate: Duration = 30.minutes): Duration =
        (estimate ?: defaultEstimate).coerceAtLeast(5.minutes)

    fun effectiveMinBlock(defaultEstimate: Duration = 30.minutes): Duration {
        val est = effectiveEstimate(defaultEstimate)
        return (minBlock ?: est.coerceAtMost(30.minutes)).coerceAtLeast(5.minutes).coerceAtMost(est)
    }
}

@Serializable
@SerialName("event")
data class Event(
    override val id: ItemId,
    override val workspaceId: WorkspaceId,
    override val title: String,
    override val note: String = "",
    override val tags: Set<TagId> = emptySet(),
    override val fields: Map<FieldId, FieldValue> = emptyMap(),
    override val createdAtOrder: Long = 0L,
    val time: TimeSpan,
    val isFree: Boolean = false,
    val recurrence: Recurrence? = null,
) : Item

@Serializable
@SerialName("window")
data class Window(
    override val id: ItemId,
    override val workspaceId: WorkspaceId,
    override val title: String,
    override val note: String = "",
    override val tags: Set<TagId> = emptySet(),
    override val fields: Map<FieldId, FieldValue> = emptyMap(),
    override val createdAtOrder: Long = 0L,
    val time: TimeSpan,
    val recurrence: Recurrence? = null,
    val rule: Filter = Filter.All,
    val strength: Strength = Strength.REQUIRED,
) : Item

/**
 * Scheduled calendar block for a Task (or a specific repeating Task occurrence).
 */
@Serializable
data class Block(
    val id: BlockId,
    val taskId: ItemId,
    @Serializable(with = LocalDateIsoSerializer::class) val occurrenceDate: LocalDate? = null,
    @Serializable(with = InstantIsoSerializer::class) val start: Instant,
    @Serializable(with = InstantIsoSerializer::class) val end: Instant,
    val pinned: Boolean = false,
) {
    val duration: Duration get() = (end - start).coerceAtLeast(Duration.ZERO)
}

@Serializable
data class SnoozeRecord(
    val itemId: ItemId,
    @Serializable(with = LocalDateIsoSerializer::class) val occurrenceDate: LocalDate? = null,
    @Serializable(with = InstantIsoSerializer::class) val until: Instant,
)
