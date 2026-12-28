package core.diem.lib.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ViewKind {
    TABLE,
    CALENDAR,
    FEED,
}

@Serializable
enum class GroupBy {
    NONE,
    TYPE,
    STATUS,
    PRIORITY,
    WORKSPACE,
}

@Serializable
sealed interface ColumnId {
    @Serializable @SerialName("title") data object Title : ColumnId
    @Serializable @SerialName("type") data object Type : ColumnId
    @Serializable @SerialName("tags") data object Tags : ColumnId
    @Serializable @SerialName("start") data object Start : ColumnId
    @Serializable @SerialName("end") data object End : ColumnId
    @Serializable @SerialName("safe_by") data object SafeBy : ColumnId
    @Serializable @SerialName("due_by") data object DueBy : ColumnId
    @Serializable @SerialName("status") data object Status : ColumnId
    @Serializable @SerialName("priority") data object Priority : ColumnId
    @Serializable @SerialName("progress") data object Progress : ColumnId
    @Serializable @SerialName("blocked_by") data object BlockedBy : ColumnId
    @Serializable @SerialName("rule") data object Rule : ColumnId
    @Serializable @SerialName("custom") data class Custom(val fieldId: FieldId) : ColumnId
}

@Serializable
data class SortSpec(
    val columnId: ColumnId = ColumnId.Title,
    val ascending: Boolean = true,
)

@Serializable
data class SavedView(
    val id: ViewId,
    val workspaceId: WorkspaceId? = null,
    val name: String,
    val kind: ViewKind,
    val includedTypes: Set<ItemType> = setOf(ItemType.TASK, ItemType.EVENT, ItemType.WINDOW),
    val columns: List<ColumnId> = defaultTableColumns(),
    val filter: Filter = Filter.All,
    val sort: SortSpec? = SortSpec(ColumnId.Title, ascending = true),
    val groupBy: GroupBy = GroupBy.NONE,
)

fun defaultTableColumns(): List<ColumnId> = listOf(
    ColumnId.Title,
    ColumnId.Type,
    ColumnId.Tags,
    ColumnId.Status,
    ColumnId.Priority,
    ColumnId.Progress,
    ColumnId.BlockedBy,
    ColumnId.Start,
    ColumnId.End,
    ColumnId.SafeBy,
    ColumnId.DueBy,
    ColumnId.Rule,
)
