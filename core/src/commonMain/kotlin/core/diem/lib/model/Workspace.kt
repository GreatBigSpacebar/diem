package core.diem.lib.model

import kotlinx.serialization.Serializable

@Serializable
data class Workspace(
    val id: WorkspaceId,
    val name: String,
    val colorHex: Long = 0xFF2456D3,
    val iconName: String = "work",
    val sortOrder: Int = 0,
)
