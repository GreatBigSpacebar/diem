package core.diem.lib.model

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Single unified filter model shared by Window rules, Saved views, and Scheduler preset sources.
 */
@Serializable
sealed interface Filter {
    @Serializable
    @SerialName("all")
    data object All : Filter

    @Serializable
    @SerialName("none")
    data object None : Filter

    @Serializable
    @SerialName("and")
    data class And(val filters: List<Filter>) : Filter

    @Serializable
    @SerialName("or")
    data class Or(val filters: List<Filter>) : Filter

    @Serializable
    @SerialName("not")
    data class Not(val filter: Filter) : Filter

    @Serializable
    @SerialName("type")
    data class OfType(val type: ItemType) : Filter

    @Serializable
    @SerialName("tag")
    data class HasTag(val tagId: TagId) : Filter

    @Serializable
    @SerialName("priority")
    data class HasPriority(val priority: Priority) : Filter

    @Serializable
    @SerialName("status")
    data class HasStatus(val status: Status) : Filter

    @Serializable
    @SerialName("workspace")
    data class InWorkspace(val workspaceId: WorkspaceId) : Filter

    @Serializable
    @SerialName("item")
    data class SpecificItem(val itemId: ItemId) : Filter

    @Serializable
    @SerialName("text")
    data class TextContains(val query: String) : Filter

    @Serializable
    @SerialName("has_deadline")
    data object HasDeadline : Filter

    @Serializable
    @SerialName("custom_field")
    data class CustomFieldEquals(
        val fieldId: FieldId,
        val expected: FieldValue,
    ) : Filter

    fun matches(item: Item, effectiveStatus: Status? = null, effectiveHasDeadline: Boolean? = null): Boolean =
        when (this) {
            All -> true
            None -> false
            is And -> filters.all { it.matches(item, effectiveStatus, effectiveHasDeadline) }
            is Or -> filters.any { it.matches(item, effectiveStatus, effectiveHasDeadline) }
            is Not -> !filter.matches(item, effectiveStatus, effectiveHasDeadline)
            is OfType -> item.type == type
            is HasTag -> tagId in item.tags
            is HasPriority -> item is Task && item.priority == priority
            is HasStatus -> item is Task && (effectiveStatus ?: item.status) == status
            is InWorkspace -> item.workspaceId == workspaceId
            is SpecificItem -> item.id == itemId
            is TextContains -> {
                val q = query.trim().lowercase()
                q.isEmpty() || item.title.lowercase().contains(q) || item.note.lowercase().contains(q)
            }
            HasDeadline -> item is Task && (effectiveHasDeadline ?: (item.dueBy != null || item.safeBy != null))
            is CustomFieldEquals -> item.fields[fieldId] == expected
        }

    fun summary(
        workspaceNames: Map<WorkspaceId, String> = emptyMap(),
        itemTitles: Map<ItemId, String> = emptyMap(),
    ): String = when (this) {
        All -> "All items"
        None -> "No items"
        is And -> if (filters.isEmpty()) "All items" else filters.joinToString(" AND ") {
            it.summary(workspaceNames, itemTitles)
        }
        is Or -> if (filters.isEmpty()) "No items" else filters.joinToString(" OR ") {
            it.summary(workspaceNames, itemTitles)
        }
        is Not -> "NOT (${filter.summary(workspaceNames, itemTitles)})"
        is OfType -> type.name.lowercase().replaceFirstChar { it.uppercase() }
        is HasTag -> "#$tagId"
        is HasPriority -> "Priority: ${priority.name}"
        is HasStatus -> "Status: ${status.name}"
        is InWorkspace -> "WS: ${workspaceNames[workspaceId] ?: workspaceId}"
        is SpecificItem -> "Item: ${itemTitles[itemId] ?: itemId}"
        is TextContains -> "\"$query\""
        HasDeadline -> "Has deadline"
        is CustomFieldEquals -> "Field $fieldId"
    }
}
