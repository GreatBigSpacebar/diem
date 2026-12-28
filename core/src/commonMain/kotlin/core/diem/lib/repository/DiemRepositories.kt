package core.diem.lib.repository

import core.diem.lib.model.AppSettings
import core.diem.lib.model.Attachment
import core.diem.lib.model.AttachmentId
import core.diem.lib.model.Block
import core.diem.lib.model.BlockId
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.FieldId
import core.diem.lib.model.Item
import core.diem.lib.model.ItemId
import core.diem.lib.model.OccurrenceState
import core.diem.lib.model.PresetId
import core.diem.lib.model.RecurrenceException
import core.diem.lib.model.SavedView
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.SnoozeRecord
import core.diem.lib.model.ViewId
import core.diem.lib.model.Workspace
import core.diem.lib.model.WorkspaceId
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

interface WorkspaceRepository {
    fun observeWorkspaces(): Flow<List<Workspace>>
    suspend fun upsert(workspace: Workspace)
    suspend fun delete(id: WorkspaceId)
}

interface ItemRepository {
    fun observeItems(): Flow<List<Item>>
    suspend fun upsert(item: Item)
    suspend fun upsertAll(items: List<Item>)
    suspend fun delete(id: ItemId)
    suspend fun nextId(prefix: String = "item"): String
}

interface BlockRepository {
    fun observeBlocks(): Flow<List<Block>>
    suspend fun upsert(block: Block)
    suspend fun replaceAutoBlocks(autoBlocks: List<Block>)
    suspend fun restoreBlocks(blocks: List<Block>)
    suspend fun delete(id: BlockId)
    suspend fun deleteForTask(taskId: ItemId)
}

interface CustomFieldRepository {
    fun observeFields(): Flow<List<CustomFieldDefinition>>
    suspend fun upsert(field: CustomFieldDefinition)
    suspend fun delete(id: FieldId)
}

interface AttachmentRepository {
    fun observeAttachments(): Flow<List<Attachment>>
    suspend fun add(attachment: Attachment)
    suspend fun delete(id: AttachmentId)
    suspend fun deleteForItem(itemId: ItemId)
}

interface PresetRepository {
    fun observePresets(): Flow<List<SchedulerPreset>>
    suspend fun upsert(preset: SchedulerPreset)
    suspend fun delete(id: PresetId)
}

interface ViewRepository {
    fun observeViews(): Flow<List<SavedView>>
    suspend fun upsert(view: SavedView)
    suspend fun delete(id: ViewId)
}

interface RecurrenceRepository {
    fun observeExceptions(): Flow<List<RecurrenceException>>
    fun observeOccurrenceStates(): Flow<List<OccurrenceState>>
    suspend fun upsertException(exception: RecurrenceException)
    suspend fun deleteExceptionsForSeries(seriesId: ItemId)
    suspend fun upsertOccurrenceState(state: OccurrenceState)
    suspend fun deleteOccurrenceState(seriesId: ItemId, originalDate: LocalDate)
}

interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>
    fun observeSnoozes(): Flow<List<SnoozeRecord>>
    fun observeLoadError(): Flow<String?>
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings)
    suspend fun snooze(record: SnoozeRecord)
    suspend fun clearSnooze(itemId: ItemId, originalDate: LocalDate?)
    suspend fun clearLoadError()
}
