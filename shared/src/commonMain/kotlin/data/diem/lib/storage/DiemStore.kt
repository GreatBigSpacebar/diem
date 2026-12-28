package data.diem.lib.storage

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.ext.asTag
import core.diem.lib.model.AppSettings
import core.diem.lib.model.Attachment
import core.diem.lib.model.Block
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.Filter
import core.diem.lib.model.Item
import core.diem.lib.model.ItemType
import core.diem.lib.model.OccurrenceState
import core.diem.lib.model.RecurrenceException
import core.diem.lib.model.SavedView
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.SnoozeRecord
import core.diem.lib.model.ViewKind
import core.diem.lib.model.Workspace
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class TagRecord(
    val tag: String,
    val kind: String = Tag.Kind.Generic.name, // Stored as stable enum name, never ordinal
    val shorthand: String = "",
    val aliases: List<String> = emptyList(),
    val subTagIds: List<String> = emptyList(),
)

@Serializable
data class MetaRecord(
    val nextId: Long = 1L,
    val schemaVersion: Int = 2,
)

data class DiemState(
    val meta: MetaRecord = MetaRecord(),
    val workspaces: List<Workspace> = emptyList(),
    val items: List<Item> = emptyList(),
    val blocks: List<Block> = emptyList(),
    val tags: List<TagRecord> = emptyList(),
    val customFields: List<CustomFieldDefinition> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val presets: List<SchedulerPreset> = emptyList(),
    val views: List<SavedView> = emptyList(),
    val recurrenceExceptions: List<RecurrenceException> = emptyList(),
    val occurrenceStates: List<OccurrenceState> = emptyList(),
    val snoozes: List<SnoozeRecord> = emptyList(),
    val settings: AppSettings = AppSettings(),
)

/**
 * Normalized per-table reactive store.
 * - Enums are stored as stable names, never ordinals.
 * - Exact moments stored as ISO-8601 Instants; recurring times store local time + timezone.
 * - A failed read backs up the corrupt table and surfaces an error rather than silently overwriting data.
 */
class DiemStore(
    private val store: DiemKeyValueStore,
    private val seedSampleData: Boolean = false,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "kind"
    }
    private val mutex = Mutex()
    private val _loadError = MutableStateFlow<String?>(null)
    val loadError: StateFlow<String?> = _loadError.asStateFlow()

    private val _state = MutableStateFlow(loadAll())
    val state: StateFlow<DiemState> = _state.asStateFlow()

    private inline fun <reified T> readTableSafe(name: String, default: T): Pair<T, Boolean> {
        val raw = store.readTable(name) ?: return default to false
        if (raw.isBlank()) return default to false
        return try {
            json.decodeFromString<T>(raw) to true
        } catch (t: Throwable) {
            store.backupCorruptTable(name, raw)
            val prev = _loadError.value
            val msg = "Table '$name' could not be read and was backed up."
            _loadError.value = if (prev == null) msg else "$prev $msg"
            default to false
        }
    }

    private fun loadAll(): DiemState {
        val (meta, hasMeta) = readTableSafe("meta", MetaRecord())
        val (workspaces, hasWs) = readTableSafe<List<Workspace>>("workspaces", emptyList())
        val (items, hasItems) = readTableSafe<List<Item>>("items", emptyList())
        val (blocks, hasBlocks) = readTableSafe<List<Block>>("blocks", emptyList())
        val (tags, hasTags) = readTableSafe<List<TagRecord>>("tags", emptyList())
        val (fields, hasFields) = readTableSafe<List<CustomFieldDefinition>>("custom_fields", emptyList())
        val (attachments, hasAttachments) = readTableSafe<List<Attachment>>("attachments", emptyList())
        val (presets, hasPresets) = readTableSafe<List<SchedulerPreset>>("presets", emptyList())
        val (views, hasViews) = readTableSafe<List<SavedView>>("views", emptyList())
        val (exceptions, _) = readTableSafe<List<RecurrenceException>>("recurrence_exceptions", emptyList())
        val (occStates, _) = readTableSafe<List<OccurrenceState>>("occurrence_states", emptyList())
        val (snoozes, _) = readTableSafe<List<SnoozeRecord>>("snoozes", emptyList())
        val (settings, _) = readTableSafe("settings", AppSettings())

        val sampleBundle = if (seedSampleData && !hasItems && _loadError.value?.contains("'items'") != true) {
            DefaultSampleData.build()
        } else null

        val seededWorkspaces = if (!hasWs && workspaces.isEmpty()) {
            listOf(
                Workspace(id = "ws_personal", name = "Personal", colorHex = 0xFF0E8FA3, iconName = "home", sortOrder = 0),
                Workspace(id = "ws_work", name = "Work", colorHex = 0xFF2456D3, iconName = "work", sortOrder = 1),
            )
        } else workspaces

        val seededMeta = if (sampleBundle != null && !hasMeta) {
            meta.copy(nextId = maxOf(meta.nextId, sampleBundle.nextId))
        } else meta

        val seededItems = sampleBundle?.items ?: items
        val seededBlocks = if (sampleBundle != null && !hasBlocks) sampleBundle.blocks else blocks
        val seededFields = if (sampleBundle != null && !hasFields) sampleBundle.customFields else fields
        val seededAttachments = if (sampleBundle != null && !hasAttachments) sampleBundle.attachments else attachments
        val seededTags = ensureBuiltInTags(if (sampleBundle != null) tags + sampleBundle.tags else tags)

        val seededPresets = if (!hasPresets && presets.isEmpty()) {
            sampleBundle?.presets ?: listOf(
                SchedulerPreset(
                    id = "preset_default",
                    name = "Default Schedule",
                    colorHex = 0xFF2456D3,
                    enabled = true,
                    windowIds = emptySet(),
                    taskSourceFilter = Filter.OfType(ItemType.TASK),
                    bufferMinutes = 5,
                    maxDailyHours = 8,
                ),
            )
        } else presets

        val seededViews = if (!hasViews && views.isEmpty()) {
            seededWorkspaces.flatMap { ws -> defaultViewsForWorkspace(ws.id) }
        } else views

        val initial = DiemState(
            meta = seededMeta,
            workspaces = seededWorkspaces,
            items = seededItems,
            blocks = seededBlocks,
            tags = seededTags,
            customFields = seededFields,
            attachments = seededAttachments,
            presets = seededPresets,
            views = seededViews,
            recurrenceExceptions = exceptions,
            occurrenceStates = occStates,
            snoozes = snoozes,
            settings = settings,
        )

        // Write only newly seeded tables (never overwrite a corrupt table that failed to load)
        if (!hasWs && _loadError.value?.contains("'workspaces'") != true) persistTable("workspaces", seededWorkspaces)
        if (!hasTags && _loadError.value?.contains("'tags'") != true) persistTable("tags", seededTags)
        if (!hasPresets && _loadError.value?.contains("'presets'") != true) persistTable("presets", seededPresets)
        if (!hasViews && _loadError.value?.contains("'views'") != true) persistTable("views", seededViews)
        if (sampleBundle != null) {
            if (!hasMeta) persistTable("meta", seededMeta)
            persistTable("items", seededItems)
            if (!hasBlocks) persistTable("blocks", seededBlocks)
            if (!hasFields) persistTable("custom_fields", seededFields)
            if (!hasAttachments) persistTable("attachments", seededAttachments)
            if (hasTags) persistTable("tags", seededTags)
        }
        return initial
    }

    private fun ensureBuiltInTags(existing: List<TagRecord>): List<TagRecord> {
        val map = existing.associateBy { it.tag }.toMutableMap()
        Priority.entries.forEach { p ->
            val t = p.asTag()
            if (t.tag !in map) map[t.tag] = TagRecord(tag = t.tag, kind = Tag.Kind.Priority.name)
        }
        Status.entries.forEach { s ->
            val t = s.asTag()
            if (t.tag !in map) map[t.tag] = TagRecord(tag = t.tag, kind = Tag.Kind.Status.name)
        }
        if (Tag.HighlightTag.tag !in map) {
            map[Tag.HighlightTag.tag] = TagRecord(tag = Tag.HighlightTag.tag, kind = Tag.Kind.Highlight.name)
        }
        return map.values.toList()
    }

    fun defaultViewsForWorkspace(workspaceId: String): List<SavedView> = listOf(
        SavedView(id = "view_${workspaceId}_table", workspaceId = workspaceId, name = "Table", kind = ViewKind.TABLE),
        SavedView(id = "view_${workspaceId}_calendar", workspaceId = workspaceId, name = "Calendar", kind = ViewKind.CALENDAR),
        SavedView(id = "view_${workspaceId}_feed", workspaceId = workspaceId, name = "Feed", kind = ViewKind.FEED),
    )

    suspend fun nextId(prefix: String): String = mutex.withLock {
        val current = _state.value
        val id = "${prefix}_${current.meta.nextId}"
        val updatedMeta = current.meta.copy(nextId = current.meta.nextId + 1L)
        _state.value = current.copy(meta = updatedMeta)
        persistTable("meta", updatedMeta)
        id
    }

    suspend fun update(transform: (DiemState) -> DiemState) {
        mutex.withLock {
            val prev = _state.value
            val next = transform(prev)
            if (next == prev) return
            _state.value = next
            if (next.meta != prev.meta) persistTable("meta", next.meta)
            if (next.workspaces != prev.workspaces) persistTable("workspaces", next.workspaces)
            if (next.items != prev.items) persistTable("items", next.items)
            if (next.blocks != prev.blocks) persistTable("blocks", next.blocks)
            if (next.tags != prev.tags) persistTable("tags", next.tags)
            if (next.customFields != prev.customFields) persistTable("custom_fields", next.customFields)
            if (next.attachments != prev.attachments) persistTable("attachments", next.attachments)
            if (next.presets != prev.presets) persistTable("presets", next.presets)
            if (next.views != prev.views) persistTable("views", next.views)
            if (next.recurrenceExceptions != prev.recurrenceExceptions) persistTable("recurrence_exceptions", next.recurrenceExceptions)
            if (next.occurrenceStates != prev.occurrenceStates) persistTable("occurrence_states", next.occurrenceStates)
            if (next.snoozes != prev.snoozes) persistTable("snoozes", next.snoozes)
            if (next.settings != prev.settings) persistTable("settings", next.settings)
        }
    }

    suspend fun <R> transaction(block: (DiemState) -> Pair<DiemState, R>): R {
        return mutex.withLock {
            val prev = _state.value
            val (next, result) = block(prev)
            if (next != prev) {
                _state.value = next
                if (next.meta != prev.meta) persistTable("meta", next.meta)
                if (next.workspaces != prev.workspaces) persistTable("workspaces", next.workspaces)
                if (next.items != prev.items) persistTable("items", next.items)
                if (next.blocks != prev.blocks) persistTable("blocks", next.blocks)
                if (next.tags != prev.tags) persistTable("tags", next.tags)
                if (next.customFields != prev.customFields) persistTable("custom_fields", next.customFields)
                if (next.attachments != prev.attachments) persistTable("attachments", next.attachments)
                if (next.presets != prev.presets) persistTable("presets", next.presets)
                if (next.views != prev.views) persistTable("views", next.views)
                if (next.recurrenceExceptions != prev.recurrenceExceptions) persistTable("recurrence_exceptions", next.recurrenceExceptions)
                if (next.occurrenceStates != prev.occurrenceStates) persistTable("occurrence_states", next.occurrenceStates)
                if (next.snoozes != prev.snoozes) persistTable("snoozes", next.snoozes)
                if (next.settings != prev.settings) persistTable("settings", next.settings)
            }
            result
        }
    }

    fun clearLoadError() {
        _loadError.value = null
    }

    private inline fun <reified T> persistTable(name: String, data: T) {
        try {
            store.writeTable(name, json.encodeToString(data))
        } catch (t: Throwable) {
            _loadError.value = "Failed to save '$name': ${t.message ?: "storage error"}"
        }
    }
}
