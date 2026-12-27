/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.entities.plan.request

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.tag.Tag

data class PlanRequest(
    val strictMode: Boolean,
    val caseSensitiveText: Boolean,
    val title: Set<String>,
    val note: Set<String>,
    val includedTags: Set<String>,
    val excludedTags: Set<String>,
)

data class PlanResultEntry<T : Plan>(val key: Any, val plan: T)


interface PlanFilterState {
    val strictMode: Boolean
    val enableCaseSensitiveText: Boolean
    val highlighted: Boolean
    val searchValue: String
    val titleFilterField: String
    val noteFilterField: String
    val tagSearchField: String
    val categorySearchField: String
    val includedTags: Set<String>
    val excludedTags: Set<String>
    val includedCategories: Set<String>
    val excludedCategories: Set<String>
    val includedStatuses: Set<Status>
    val excludedStatuses: Set<Status>
    val includedPriorities: Set<Priority>
    val excludedPriorities: Set<Priority>
}

private data class PlanFilterStateInstance(
    override val strictMode: Boolean = false,
    override val enableCaseSensitiveText: Boolean = false,
    override val highlighted: Boolean = false,
    override val searchValue: String = "",
    override val titleFilterField: String = "",
    override val noteFilterField: String = "",
    override val tagSearchField: String = "",
    override val categorySearchField: String = "",
    override val includedTags: Set<String> = emptySet(),
    override val excludedTags: Set<String> = emptySet(),
    override val includedCategories: Set<String> = emptySet(),
    override val excludedCategories: Set<String> = emptySet(),
    override val includedStatuses: Set<Status> = emptySet(),
    override val excludedStatuses: Set<Status> = emptySet(),
    override val includedPriorities: Set<Priority> = emptySet(),
    override val excludedPriorities: Set<Priority> = emptySet(),
) : PlanFilterState

class PlanFilter {
    private var _state = PlanFilterStateInstance()
    val state: PlanFilterState
        get() = _state

    private var textFilter: String = ""
    private var titleFilter: String = ""
    private var noteFilter: String = ""
    private var tagFilter = emptyList<Tag.GenericTag>()
        .sortedBy {
            it.tag
        }
        .sortedBy {
            it.kind()
        }
        .associateWith { TernaryInclusion.Ignore }
        .toMutableMap()
}

enum class TernaryInclusion {
    Ignore,
    Include,
    Exclude;

    fun next() = when (this) {
        Ignore -> Include
        Include -> Exclude
        Exclude -> Ignore
    }
}