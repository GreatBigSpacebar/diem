package data.diem.lib.storage

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.tag.CATEGORY_TAG_BASE_NAME
import core.diem.lib.entities.tag.HIGHLIGHT_TAG_BASE_NAME
import core.diem.lib.entities.tag.PRIORITY_TAG_BASE_NAME
import core.diem.lib.entities.tag.STATUS_TAG_BASE_NAME
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.ext.asCategoryTag
import core.diem.lib.entities.tag.ext.asPriorityTag
import core.diem.lib.entities.tag.ext.asStatusTag
import core.diem.lib.entities.tag.ext.asTag
import core.diem.lib.entities.tag.ext.categoryOf
import core.diem.lib.entities.tag.ext.formalTag
import core.diem.lib.entities.tag.ext.isCategoryTag
import core.diem.lib.entities.tag.ext.isHighlightTag
import core.diem.lib.entities.tag.ext.isPriorityTag
import core.diem.lib.entities.tag.ext.isStatusTag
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
    val kind: Int = Tag.Kind.Generic.ordinal,
    val shorthand: String = "",
    val aliases: List<String> = emptyList(),
    val subTagIds: List<String> = emptyList(),
)

@Serializable
data class PlanRecord(
    val id: String,
    val kind: Int = Plan.Kind.Task.ordinal,
    val title: String,
    val note: String = "",
    val tags: List<String> = emptyList(),
    val subPlanIds: List<String> = emptyList(),
)

@Serializable
data class DiemSnapshot(
    val nextId: Long = 1L,
    val tags: List<TagRecord> = emptyList(),
    val plans: List<PlanRecord> = emptyList(),
)

class DiemDatabase(private val store: DiemKeyValueStore) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val mutex = Mutex()

    private val _snapshot = MutableStateFlow(loadInitialSnapshot())
    val snapshot: StateFlow<DiemSnapshot> = _snapshot.asStateFlow()

    private fun loadInitialSnapshot(): DiemSnapshot {
        val raw = store.read()
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<DiemSnapshot>(raw) }.getOrNull()
            if (decoded != null) {
                return ensureBuiltInTags(decoded)
            }
        }
        val seeded = ensureBuiltInTags(DiemSnapshot())
        persist(seeded)
        return seeded
    }

    private fun ensureBuiltInTags(snapshot: DiemSnapshot): DiemSnapshot {
        val existingByName = snapshot.tags.associateBy { it.tag }.toMutableMap()
        var changed = false

        fun addIfMissing(record: TagRecord) {
            if (record.tag !in existingByName) {
                existingByName[record.tag] = record
                changed = true
            }
        }

        Priority.entries.forEach { priority ->
            val tag = priority.asTag()
            addIfMissing(TagRecord(tag = tag.tag, kind = Tag.Kind.Priority.ordinal))
        }
        Status.entries.forEach { status ->
            val tag = status.asTag()
            addIfMissing(TagRecord(tag = tag.tag, kind = Tag.Kind.Status.ordinal))
        }
        addIfMissing(TagRecord(tag = Tag.HighlightTag.tag, kind = Tag.Kind.Highlight.ordinal))

        // Seed default categories only if no categories exist at all.
        if (existingByName.values.none { it.kind == Tag.Kind.Category.ordinal }) {
            listOf("personal", "work", "leisure", "health").forEach { categoryName ->
                val cat = Tag.categoryOf(categoryName.formalTag())
                addIfMissing(TagRecord(tag = cat.tag, kind = Tag.Kind.Category.ordinal))
            }
        }

        return if (changed) snapshot.copy(tags = existingByName.values.toList()) else snapshot
    }

    fun generateId(): String {
        val current = _snapshot.value
        val id = "plan_${current.nextId}"
        val updated = current.copy(nextId = current.nextId + 1L)
        _snapshot.value = updated
        persist(updated)
        return id
    }

    suspend fun <R> transaction(block: (DiemSnapshot) -> Pair<DiemSnapshot, R>): R {
        return mutex.withLock {
            val current = _snapshot.value
            val (next, result) = block(current)
            if (next != current) {
                _snapshot.value = next
                persist(next)
            }
            result
        }
    }

    suspend fun update(transform: (DiemSnapshot) -> DiemSnapshot) {
        mutex.withLock {
            val current = _snapshot.value
            val next = transform(current)
            if (next != current) {
                _snapshot.value = next
                persist(next)
            }
        }
    }

    private fun persist(snapshot: DiemSnapshot) {
        try {
            store.write(json.encodeToString(snapshot))
        } catch (_: Throwable) {
            // Best-effort persistence
        }
    }
}

internal fun resolveTag(
    tagName: String,
    tagsByName: Map<String, TagRecord>,
    visited: Set<String> = emptySet(),
): Tag {
    return when {
        tagName == HIGHLIGHT_TAG_BASE_NAME || tagName.isHighlightTag() -> Tag.HighlightTag
        tagName.startsWith("${PRIORITY_TAG_BASE_NAME}_") || tagName.isPriorityTag() -> {
            val ordinal = tagName.substringAfterLast('_').toIntOrNull() ?: 0
            Tag.PriorityTag(Priority.entries.getOrElse(ordinal) { Priority.Unassigned })
        }
        tagName.startsWith("${STATUS_TAG_BASE_NAME}_") || tagName.isStatusTag() -> {
            val ordinal = tagName.substringAfterLast('_').toIntOrNull() ?: 0
            Tag.StatusTag(Status.entries.getOrElse(ordinal) { Status.Unassigned })
        }
        tagName.startsWith("${CATEGORY_TAG_BASE_NAME}_") || tagName.isCategoryTag() -> {
            Tag.Category(tagName.removePrefix("${CATEGORY_TAG_BASE_NAME}_"))
        }
        else -> {
            val record = tagsByName[tagName]
            if (record == null) {
                Tag.Companion.TagBuilder(tagName).build()
            } else {
                val nextVisited = visited + tagName
                val subTags = if (tagName in visited) {
                    emptySet()
                } else {
                    record.subTagIds
                        .filterNot { it in nextVisited }
                        .map { resolveTag(it, tagsByName, nextVisited) }
                        .toSet()
                }
                Tag.Companion.TagBuilder(record.tag).apply {
                    shorthand = record.shorthand
                    aliases = record.aliases.toMutableSet()
                    this.subTags = subTags.toMutableSet()
                }.build()
            }
        }
    }
}

internal fun resolvePlan(
    record: PlanRecord,
    plansById: Map<String, PlanRecord>,
    tagsByName: Map<String, TagRecord>,
    visited: Set<String> = emptySet(),
): Plan {
    val resolvedTags = record.tags.map { resolveTag(it, tagsByName) }
    val nextVisited = visited + record.id
    val kind = Plan.Kind.ofOrdinal(record.kind)
    val childPlans = if (record.id in visited) {
        emptyList()
    } else {
        record.subPlanIds
            .mapNotNull { plansById[it] }
            .filterNot { it.id in nextVisited }
            .map { resolvePlan(it, plansById, tagsByName, nextVisited) }
    }

    val simpleName = record.title.substringAfter('_', record.title)
    return when (kind) {
        Plan.Kind.Task -> Plan.Task(
            taskName = simpleName,
            note = record.note,
            tags = resolvedTags,
        )
        Plan.Kind.Group -> Plan.Group(
            groupName = simpleName,
            note = record.note,
            tags = resolvedTags,
            subPlans = childPlans.filterIsInstance<Plan.SubGroup>(),
        )
        Plan.Kind.Phase -> Plan.Phase(
            phaseName = simpleName,
            note = record.note,
            subPlans = childPlans.filterIsInstance<Plan.SubPhase>(),
        )
        Plan.Kind.Project -> Plan.Project(
            projectName = simpleName,
            note = record.note,
            tags = resolvedTags,
            phases = childPlans.filterIsInstance<Plan.SubProject>(),
        )
        Plan.Kind.Generic -> Plan.PlanInstance(
            title = record.title,
            note = record.note,
            tags = resolvedTags,
            subPlans = childPlans,
        )
    }
}
