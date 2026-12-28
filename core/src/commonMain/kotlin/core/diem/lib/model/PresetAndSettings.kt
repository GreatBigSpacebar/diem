package core.diem.lib.model

import kotlinx.serialization.Serializable

@Serializable
data class SchedulerPreset(
    val id: PresetId,
    val name: String,
    val colorHex: Long = 0xFF2456D3,
    val enabled: Boolean = true,
    val windowIds: Set<ItemId> = emptySet(),
    val taskSourceFilter: Filter = Filter.OfType(ItemType.TASK),
    val bufferMinutes: Int = 5,
    val maxDailyHours: Int = 8,
)

@Serializable
enum class AutoPolicy {
    ASK,
    AUTO,
    MANUAL,
}

@Serializable
data class AppSettings(
    val reschedulePolicy: AutoPolicy = AutoPolicy.ASK,
    val deadlineInheritancePolicy: AutoPolicy = AutoPolicy.ASK,
    val defaultEstimateMinutes: Int = 30,
    val horizonDays: Int = 14,
    val timeZoneId: String = "UTC",
)

data class MergedRuleset(
    val enabled: Boolean,
    val activeWindows: List<Window>,
    val taskSourceFilter: Filter,
    val bufferMinutes: Int,
    val maxDailyHours: Int,
)

/**
 * Merges enabled presets into a single scheduling ruleset.
 * - With no preset enabled, nothing is auto-scheduled (enabled = false).
 * - Conflicting limits take the stricter value: longest buffer, lowest daily cap.
 * - Task sources are OR-combined so a task is eligible if any enabled preset includes it.
 */
fun mergePresets(presets: List<SchedulerPreset>, allWindows: List<Window>): MergedRuleset {
    val active = presets.filter { it.enabled }
    if (active.isEmpty()) {
        return MergedRuleset(
            enabled = false,
            activeWindows = emptyList(),
            taskSourceFilter = Filter.None,
            bufferMinutes = 0,
            maxDailyHours = 0,
        )
    }
    val windowsById = allWindows.associateBy { it.id }
    val selectedWindowIds = active.flatMap { it.windowIds }.toSet()
    val mergedWindows = selectedWindowIds.mapNotNull { windowsById[it] }
    val mergedSource = if (active.size == 1) {
        active.first().taskSourceFilter
    } else {
        Filter.Or(active.map { it.taskSourceFilter })
    }
    return MergedRuleset(
        enabled = true,
        activeWindows = mergedWindows,
        taskSourceFilter = mergedSource,
        bufferMinutes = active.maxOf { it.bufferMinutes.coerceAtLeast(0) },
        maxDailyHours = active.minOf { it.maxDailyHours.coerceAtLeast(1) },
    )
}
