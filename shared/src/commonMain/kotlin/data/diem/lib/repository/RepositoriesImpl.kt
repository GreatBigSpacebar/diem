package data.diem.lib.repository

import core.diem.lib.model.AppSettings
import core.diem.lib.model.Attachment
import core.diem.lib.model.AttachmentId
import core.diem.lib.model.AttachmentSource
import core.diem.lib.model.Block
import core.diem.lib.model.BlockId
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.FieldId
import core.diem.lib.model.FileStore
import core.diem.lib.model.Item
import core.diem.lib.model.ItemId
import core.diem.lib.model.OccurrenceState
import core.diem.lib.model.PresetId
import core.diem.lib.model.RecurrenceException
import core.diem.lib.model.SavedView
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.SnoozeRecord
import core.diem.lib.model.Task
import core.diem.lib.model.ViewId
import core.diem.lib.model.Workspace
import core.diem.lib.model.WorkspaceId
import core.diem.lib.repository.AttachmentRepository
import core.diem.lib.repository.BlockRepository
import core.diem.lib.repository.CustomFieldRepository
import core.diem.lib.repository.ItemRepository
import core.diem.lib.repository.PresetRepository
import core.diem.lib.repository.RecurrenceRepository
import core.diem.lib.repository.SettingsRepository
import core.diem.lib.repository.ViewRepository
import core.diem.lib.repository.WorkspaceRepository
import data.diem.lib.storage.DiemStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

class WorkspaceRepositoryImpl(
    private val store: DiemStore,
    private val fileStore: FileStore,
) : WorkspaceRepository {
    override fun observeWorkspaces(): Flow<List<Workspace>> =
        store.state.map { s -> s.workspaces.sortedBy { it.sortOrder } }.distinctUntilChanged()

    override suspend fun upsert(workspace: Workspace) = store.update { s ->
        val exists = s.workspaces.any { it.id == workspace.id }
        val nextWs = if (exists) s.workspaces.map { if (it.id == workspace.id) workspace else it }
        else s.workspaces + workspace
        val nextViews = if (exists) s.views else s.views + store.defaultViewsForWorkspace(workspace.id)
        s.copy(workspaces = nextWs, views = nextViews)
    }

    override suspend fun delete(id: WorkspaceId) {
        val orphanedHashes = mutableListOf<String>()
        store.update { s ->
            val removedItemIds = s.items.filter { it.workspaceId == id }.map { it.id }.toSet()
            val removedAtts = s.attachments.filter { it.itemId in removedItemIds }
            val remainingAtts = s.attachments.filterNot { it.itemId in removedItemIds }
            val activeHashes = remainingAtts.mapNotNull {
                (it.source as? AttachmentSource.StoredFile)?.hash
            }.toSet()
            removedAtts.forEach { att ->
                val h = (att.source as? AttachmentSource.StoredFile)?.hash
                if (h != null && h !in activeHashes) orphanedHashes += h
            }
            s.copy(
                workspaces = s.workspaces.filterNot { it.id == id },
                items = s.items
                    .filterNot { it.workspaceId == id }
                    .map { item ->
                        if (item is Task) {
                            item.copy(
                                parentId = if (item.parentId in removedItemIds) null else item.parentId,
                                dependsOn = item.dependsOn.filterNot { it.taskId in removedItemIds },
                            )
                        } else item
                    },
                blocks = s.blocks.filterNot { it.taskId in removedItemIds },
                customFields = s.customFields.filterNot { it.workspaceId == id },
                attachments = remainingAtts,
                views = s.views.filterNot { it.workspaceId == id },
                recurrenceExceptions = s.recurrenceExceptions.filterNot { it.seriesId in removedItemIds },
                occurrenceStates = s.occurrenceStates.filterNot { it.seriesId in removedItemIds },
                snoozes = s.snoozes.filterNot { it.itemId in removedItemIds },
                presets = s.presets.map { it.copy(windowIds = it.windowIds - removedItemIds) },
            )
        }
        orphanedHashes.distinct().forEach { fileStore.delete(it) }
    }
}

class ItemRepositoryImpl(
    private val store: DiemStore,
    private val fileStore: FileStore,
) : ItemRepository {
    override fun observeItems(): Flow<List<Item>> =
        store.state.map { it.items }.distinctUntilChanged()

    override suspend fun upsert(item: Item) = store.update { s ->
        val exists = s.items.any { it.id == item.id }
        val next = if (exists) s.items.map { if (it.id == item.id) item else it }
        else s.items + item
        s.copy(items = next)
    }

    override suspend fun upsertAll(items: List<Item>) = store.update { s ->
        val map = s.items.associateBy { it.id }.toMutableMap()
        items.forEach { map[it.id] = it }
        s.copy(items = map.values.toList())
    }

    override suspend fun delete(id: ItemId) {
        val orphanedHashes = mutableListOf<String>()
        store.update { s ->
            val removedIds = setOf(id)
            val removedAtts = s.attachments.filter { it.itemId in removedIds }
            val remainingAtts = s.attachments.filterNot { it.itemId in removedIds }
            val stillReferencedHashes = remainingAtts.mapNotNull {
                (it.source as? AttachmentSource.StoredFile)?.hash
            }.toSet()
            removedAtts.forEach { att ->
                val h = (att.source as? AttachmentSource.StoredFile)?.hash
                if (h != null && h !in stillReferencedHashes) orphanedHashes += h
            }
            s.copy(
                items = s.items
                    .filterNot { it.id in removedIds }
                    .map { item ->
                        if (item is Task) {
                            item.copy(
                                parentId = if (item.parentId in removedIds) null else item.parentId,
                                dependsOn = item.dependsOn.filterNot { it.taskId in removedIds },
                            )
                        } else item
                    },
                blocks = s.blocks.filterNot { it.taskId in removedIds },
                attachments = remainingAtts,
                recurrenceExceptions = s.recurrenceExceptions.filterNot { it.seriesId in removedIds },
                occurrenceStates = s.occurrenceStates.filterNot { it.seriesId in removedIds },
                snoozes = s.snoozes.filterNot { it.itemId in removedIds },
                presets = s.presets.map { it.copy(windowIds = it.windowIds - removedIds) },
            )
        }
        // Ref-counted file garbage collection outside lock
        orphanedHashes.distinct().forEach { fileStore.delete(it) }
    }

    override suspend fun nextId(prefix: String): String = store.nextId(prefix)
}

class BlockRepositoryImpl(private val store: DiemStore) : BlockRepository {
    override fun observeBlocks(): Flow<List<Block>> =
        store.state.map { it.blocks }.distinctUntilChanged()

    override suspend fun upsert(block: Block) = store.update { s ->
        val exists = s.blocks.any { it.id == block.id }
        val next = if (exists) s.blocks.map { if (it.id == block.id) block else it }
        else s.blocks + block
        s.copy(blocks = next)
    }

    override suspend fun replaceAutoBlocks(autoBlocks: List<Block>) = store.update { s ->
        val pinned = s.blocks.filter { it.pinned }
        val newAuto = autoBlocks.filterNot { it.pinned }
        s.copy(blocks = pinned + newAuto)
    }

    override suspend fun restoreBlocks(blocks: List<Block>) = store.update { s ->
        s.copy(blocks = blocks)
    }

    override suspend fun delete(id: BlockId) = store.update { s ->
        s.copy(blocks = s.blocks.filterNot { it.id == id })
    }

    override suspend fun deleteForTask(taskId: ItemId) = store.update { s ->
        s.copy(blocks = s.blocks.filterNot { it.taskId == taskId })
    }
}

class CustomFieldRepositoryImpl(private val store: DiemStore) : CustomFieldRepository {
    override fun observeFields(): Flow<List<CustomFieldDefinition>> =
        store.state.map { it.customFields }.distinctUntilChanged()

    override suspend fun upsert(field: CustomFieldDefinition) = store.update { s ->
        val existing = s.customFields.firstOrNull { it.id == field.id }
        if (existing != null && existing.type != field.type) {
            throw IllegalArgumentException("Custom field '${existing.name}' type cannot be changed from ${existing.type} to ${field.type}.")
        }
        val next = if (existing != null) s.customFields.map { if (it.id == field.id) field else it }
        else s.customFields + field
        s.copy(customFields = next)
    }

    override suspend fun delete(id: FieldId) = store.update { s ->
        s.copy(
            customFields = s.customFields.filterNot { it.id == id },
            views = s.views.map { v ->
                v.copy(columns = v.columns.filterNot {
                    it is core.diem.lib.model.ColumnId.Custom && it.fieldId == id
                })
            },
        )
    }
}

class AttachmentRepositoryImpl(
    private val store: DiemStore,
    private val fileStore: FileStore,
) : AttachmentRepository {
    override fun observeAttachments(): Flow<List<Attachment>> =
        store.state.map { it.attachments }.distinctUntilChanged()

    override suspend fun add(attachment: Attachment) = store.update { s ->
        s.copy(attachments = s.attachments + attachment)
    }

    override suspend fun delete(id: AttachmentId) {
        var orphanHash: String? = null
        store.update { s ->
            val target = s.attachments.firstOrNull { it.id == id }
            val remaining = s.attachments.filterNot { it.id == id }
            val h = (target?.source as? AttachmentSource.StoredFile)?.hash
            if (h != null && remaining.none { (it.source as? AttachmentSource.StoredFile)?.hash == h }) {
                orphanHash = h
            }
            val cleanedItems = stripAttachmentIdsFromItems(s.items, setOf(id))
            s.copy(items = cleanedItems, attachments = remaining)
        }
        orphanHash?.let { fileStore.delete(it) }
    }

    override suspend fun deleteForItem(itemId: ItemId) {
        val orphans = mutableListOf<String>()
        store.update { s ->
            val removed = s.attachments.filter { it.itemId == itemId }
            val removedIds = removed.map { it.id }.toSet()
            val remaining = s.attachments.filterNot { it.itemId == itemId }
            val activeHashes = remaining.mapNotNull { (it.source as? AttachmentSource.StoredFile)?.hash }.toSet()
            removed.forEach { att ->
                val h = (att.source as? AttachmentSource.StoredFile)?.hash
                if (h != null && h !in activeHashes) orphans += h
            }
            val cleanedItems = stripAttachmentIdsFromItems(s.items, removedIds)
            s.copy(items = cleanedItems, attachments = remaining)
        }
        orphans.distinct().forEach { fileStore.delete(it) }
    }

    private fun stripAttachmentIdsFromItems(items: List<Item>, removedIds: Set<AttachmentId>): List<Item> {
        if (removedIds.isEmpty()) return items
        return items.map { item ->
            val updatedFields = item.fields.mapValues { (_, v) ->
                if (v is core.diem.lib.model.FieldValue.Files) {
                    v.copy(attachmentIds = v.attachmentIds.filterNot { it in removedIds })
                } else v
            }
            if (updatedFields == item.fields) item
            else when (item) {
                is Task -> item.copy(fields = updatedFields)
                is core.diem.lib.model.Event -> item.copy(fields = updatedFields)
                is core.diem.lib.model.Window -> item.copy(fields = updatedFields)
            }
        }
    }
}

class PresetRepositoryImpl(private val store: DiemStore) : PresetRepository {
    override fun observePresets(): Flow<List<SchedulerPreset>> =
        store.state.map { it.presets }.distinctUntilChanged()

    override suspend fun upsert(preset: SchedulerPreset) = store.update { s ->
        val exists = s.presets.any { it.id == preset.id }
        val next = if (exists) s.presets.map { if (it.id == preset.id) preset else it }
        else s.presets + preset
        s.copy(presets = next)
    }

    override suspend fun delete(id: PresetId) = store.update { s ->
        s.copy(presets = s.presets.filterNot { it.id == id })
    }
}

class ViewRepositoryImpl(private val store: DiemStore) : ViewRepository {
    override fun observeViews(): Flow<List<SavedView>> =
        store.state.map { it.views }.distinctUntilChanged()

    override suspend fun upsert(view: SavedView) = store.update { s ->
        val exists = s.views.any { it.id == view.id }
        val next = if (exists) s.views.map { if (it.id == view.id) view else it }
        else s.views + view
        s.copy(views = next)
    }

    override suspend fun delete(id: ViewId) = store.update { s ->
        s.copy(views = s.views.filterNot { it.id == id })
    }
}

class RecurrenceRepositoryImpl(private val store: DiemStore) : RecurrenceRepository {
    override fun observeExceptions(): Flow<List<RecurrenceException>> =
        store.state.map { it.recurrenceExceptions }.distinctUntilChanged()

    override fun observeOccurrenceStates(): Flow<List<OccurrenceState>> =
        store.state.map { it.occurrenceStates }.distinctUntilChanged()

    override suspend fun upsertException(exception: RecurrenceException) = store.update { s ->
        val filtered = s.recurrenceExceptions.filterNot {
            it.seriesId == exception.seriesId && it.originalDate == exception.originalDate
        }
        s.copy(recurrenceExceptions = filtered + exception)
    }

    override suspend fun deleteExceptionsForSeries(seriesId: ItemId) = store.update { s ->
        s.copy(recurrenceExceptions = s.recurrenceExceptions.filterNot { it.seriesId == seriesId })
    }

    override suspend fun upsertOccurrenceState(state: OccurrenceState) = store.update { s ->
        val filtered = s.occurrenceStates.filterNot {
            it.seriesId == state.seriesId && it.originalDate == state.originalDate
        }
        s.copy(occurrenceStates = filtered + state)
    }

    override suspend fun deleteOccurrenceState(seriesId: ItemId, originalDate: LocalDate) = store.update { s ->
        s.copy(
            occurrenceStates = s.occurrenceStates.filterNot {
                it.seriesId == seriesId && it.originalDate == originalDate
            },
        )
    }
}

class SettingsRepositoryImpl(private val store: DiemStore) : SettingsRepository {
    override fun observeSettings(): Flow<AppSettings> =
        store.state.map { it.settings }.distinctUntilChanged()

    override fun observeSnoozes(): Flow<List<SnoozeRecord>> =
        store.state.map { it.snoozes }.distinctUntilChanged()

    override fun observeLoadError(): Flow<String?> = store.loadError

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) = store.update { s ->
        s.copy(settings = transform(s.settings))
    }

    override suspend fun snooze(record: SnoozeRecord) = store.update { s ->
        val filtered = s.snoozes.filterNot {
            it.itemId == record.itemId && it.occurrenceDate == record.occurrenceDate
        }
        s.copy(snoozes = filtered + record)
    }

    override suspend fun clearSnooze(itemId: ItemId, originalDate: LocalDate?) = store.update { s ->
        s.copy(
            snoozes = s.snoozes.filterNot {
                it.itemId == itemId && it.occurrenceDate == originalDate
            },
        )
    }

    override suspend fun clearLoadError() {
        store.clearLoadError()
    }
}
