package data.diem.lib.tag

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.tag.CATEGORY_TAG_BASE_NAME
import core.diem.lib.entities.tag.HIGHLIGHT_TAG_BASE_NAME
import core.diem.lib.entities.tag.PRIORITY_TAG_BASE_NAME
import core.diem.lib.entities.tag.STATUS_TAG_BASE_NAME
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.entities.tag.ext.categoryOf
import core.diem.lib.entities.tag.ext.formalTag
import core.diem.lib.entities.tag.ext.isCategoryTag
import core.diem.lib.entities.tag.ext.isHighlightTag
import core.diem.lib.entities.tag.ext.isPriorityTag
import core.diem.lib.entities.tag.ext.isStatusTag
import core.diem.lib.model.Event
import core.diem.lib.model.Item
import core.diem.lib.model.Task
import core.diem.lib.model.Window
import data.diem.lib.storage.DiemStore
import data.diem.lib.storage.TagRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class TagRepositoryImpl(
    private val store: DiemStore,
) : TagRepository {

    override suspend fun getPrimaryKeyOfTag(tag: String): Any? {
        val formal = tag.trim().formalTag()
        return store.state.value.tags.firstOrNull { it.tag == tag || it.tag == formal }?.tag
    }

    override suspend fun getTagByPrimaryKey(id: Any): Tag? {
        val tagName = id.toString()
        val tagsByName = store.state.value.tags.associateBy { it.tag }
        return if (tagName in tagsByName) resolveTag(tagName, tagsByName) else null
    }

    override fun findParentTags(tag: String): Flow<List<Tag>> {
        val target = tag.trim().formalTag()
        return mapTags { list -> list.filter { target in it.subTagIds || tag in it.subTagIds } }
    }

    override fun findChildrenOf(tag: String): Flow<List<Tag>> {
        val target = tag.trim().formalTag()
        return store.state.map { s ->
            val tagsByName = s.tags.associateBy { it.tag }
            val parent = tagsByName[tag] ?: tagsByName[target] ?: return@map emptyList()
            parent.subTagIds.map { resolveTag(it, tagsByName) }
        }.distinctUntilChanged()
    }

    override fun findWithAllAncestors(tag: String): Flow<List<Tag>> = mapTags { list ->
        val target = tag.trim().formalTag()
        val byName = list.associateBy { it.tag }
        val start = byName[tag]?.tag ?: byName[target]?.tag ?: return@mapTags emptyList()
        val collected = linkedSetOf(start)
        val queue = ArrayDeque<String>().apply { add(start) }
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            list.filter { current in it.subTagIds }.forEach { parent ->
                if (collected.add(parent.tag)) queue.add(parent.tag)
            }
        }
        collected.mapNotNull { byName[it] }
    }

    override fun findWithAllDescendants(tag: String): Flow<List<Tag>> = mapTags { list ->
        val target = tag.trim().formalTag()
        val byName = list.associateBy { it.tag }
        val start = byName[tag]?.tag ?: byName[target]?.tag ?: return@mapTags emptyList()
        val collected = linkedSetOf(start)
        val queue = ArrayDeque<String>().apply { add(start) }
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            byName[current]?.subTagIds.orEmpty().forEach { child ->
                if (collected.add(child)) queue.add(child)
            }
        }
        collected.mapNotNull { byName[it] }
    }

    override fun getAllTags(): Flow<List<Tag>> = mapTags { it }

    override fun getTags(): Flow<List<Tag>> =
        mapTags { list -> list.filter { it.kind == Tag.Kind.Generic.name } }

    override fun matchTags(vararg tags: String): Flow<List<Tag>> {
        val queries = tags.map { it.trim().lowercase() }.filter { it.isNotBlank() }
        return mapTags { list ->
            val generics = list.filter { it.kind == Tag.Kind.Generic.name }
            if (queries.isEmpty()) generics
            else generics.filter { rec ->
                queries.any { q ->
                    rec.tag.lowercase().contains(q) ||
                        rec.shorthand.lowercase().contains(q) ||
                        rec.aliases.any { it.lowercase().contains(q) }
                }
            }
        }
    }

    override fun getCategories(): Flow<List<Tag>> =
        mapTags { list -> list.filter { it.kind == Tag.Kind.Category.name } }

    override fun matchCategories(vararg categories: String): Flow<List<Tag>> {
        val queries = categories.map { it.trim().lowercase() }.filter { it.isNotBlank() }
        return mapTags { list ->
            val cats = list.filter { it.kind == Tag.Kind.Category.name }
            if (queries.isEmpty()) cats
            else cats.filter { rec -> queries.any { q -> rec.tag.lowercase().contains(q) } }
        }
    }

    override suspend fun getHighlightTag(): Tag = Tag.HighlightTag

    override fun getPriorityTags(): Flow<List<Tag>> =
        mapTags { list -> list.filter { it.kind == Tag.Kind.Priority.name } }

    override fun getStatusTags(): Flow<List<Tag>> =
        mapTags { list -> list.filter { it.kind == Tag.Kind.Status.name } }

    override suspend fun deleteTag(tag: String) {
        val normalized = tag.trim().formalTag()
        if (isProtectedSpecialTag(tag) || isProtectedSpecialTag(normalized)) return
        val targets = setOf(tag, normalized)
        store.update { s ->
            s.copy(
                tags = s.tags
                    .filterNot { it.tag in targets }
                    .map { rec -> rec.copy(subTagIds = rec.subTagIds.filterNot { it in targets }) },
                items = s.items.map { item -> item.withTags(item.tags - targets) },
            )
        }
    }

    override suspend fun clearSubTags(tag: String) = modifyTag(tag) { it.copy(subTagIds = emptyList()) }

    override suspend fun renameTag(oldTag: String, newTag: String) {
        val oldFormal = oldTag.trim().formalTag()
        val isCategory = oldTag.startsWith("${CATEGORY_TAG_BASE_NAME}_")
        val newFormal = if (isCategory) {
            Tag.categoryOf(newTag.removePrefix("${CATEGORY_TAG_BASE_NAME}_").formalTag()).tag
        } else newTag.trim().formalTag()
        if (newFormal.isBlank() || isProtectedSpecialTag(oldTag) || isProtectedSpecialTag(oldFormal)) return
        val oldKeys = setOf(oldTag, oldFormal)

        store.update { s ->
            val tags = s.tags.map { rec ->
                val renamed = if (rec.tag in oldKeys) rec.copy(tag = newFormal) else rec
                renamed.copy(subTagIds = renamed.subTagIds.map { if (it in oldKeys) newFormal else it }.distinct())
            }.distinctBy { it.tag }
            val items = s.items.map { item ->
                item.withTags(item.tags.map { if (it in oldKeys) newFormal else it }.toSet())
            }
            s.copy(tags = tags, items = items)
        }
    }

    override suspend fun replaceTagShorthand(tag: String, newShorthand: String) =
        modifyTag(tag) { it.copy(shorthand = newShorthand.trim()) }

    override suspend fun replaceTagAliases(tag: String, vararg aliases: String) =
        modifyTag(tag) { rec ->
            rec.copy(aliases = aliases.map { it.trim().formalTag() }.filter { it.isNotBlank() }.distinct())
        }

    override suspend fun removeTagAlias(tag: String, vararg aliases: String) {
        val removeSet = aliases.map { it.trim().formalTag() }.toSet()
        modifyTag(tag) { rec -> rec.copy(aliases = rec.aliases.filterNot { it in removeSet || it in aliases }) }
    }

    override suspend fun addTagAlias(tag: String, vararg aliases: String) {
        val toAdd = aliases.map { it.trim().formalTag() }.filter { it.isNotBlank() }
        modifyTag(tag) { rec -> rec.copy(aliases = (rec.aliases + toAdd).distinct()) }
    }

    override suspend fun removeSubTag(tag: String, vararg childTags: String) {
        val removeSet = childTags.map { it.trim().formalTag() }.toSet()
        modifyTag(tag) { rec -> rec.copy(subTagIds = rec.subTagIds.filterNot { it in removeSet || it in childTags }) }
    }

    override suspend fun addSubTag(tag: String, vararg childTags: String) {
        val parentFormal = tag.trim().formalTag()
        val children = childTags.map { it.trim().formalTag() }
            .filter { it.isNotBlank() && it != parentFormal && !isProtectedSpecialTag(it) }
        if (children.isEmpty()) return
        store.update { s ->
            val tags = s.tags.toMutableList()
            children.forEach { child ->
                if (tags.none { it.tag == child }) tags += TagRecord(tag = child, kind = Tag.Kind.Generic.name)
            }
            s.copy(
                tags = tags.map { rec ->
                    if (rec.tag == tag || rec.tag == parentFormal) rec.copy(subTagIds = (rec.subTagIds + children).distinct())
                    else rec
                },
            )
        }
    }

    override suspend fun createNewTag(name: String): Tag {
        val formal = name.trim().formalTag()
        if (formal.isBlank()) return Tag.Companion.TagBuilder("new_tag").build()
        return store.transaction { s ->
            val next = if (s.tags.none { it.tag == formal }) {
                s.copy(tags = s.tags + TagRecord(tag = formal, kind = Tag.Kind.Generic.name))
            } else s
            next to resolveTag(formal, next.tags.associateBy { it.tag })
        }
    }

    override suspend fun createNewCategory(name: String): Tag {
        val clean = name.removePrefix("${CATEGORY_TAG_BASE_NAME}_").trim().formalTag()
        val categoryTag = Tag.categoryOf(clean.ifBlank { "general" })
        return store.transaction { s ->
            val next = if (s.tags.none { it.tag == categoryTag.tag }) {
                s.copy(tags = s.tags + TagRecord(tag = categoryTag.tag, kind = Tag.Kind.Category.name))
            } else s
            next to categoryTag
        }
    }

    private suspend fun modifyTag(tag: String, transform: (TagRecord) -> TagRecord) {
        val formal = tag.trim().formalTag()
        store.update { s ->
            s.copy(
                tags = s.tags.map { rec ->
                    if (rec.tag == tag || rec.tag == formal) transform(rec) else rec
                },
            )
        }
    }

    private fun mapTags(selector: (List<TagRecord>) -> List<TagRecord>): Flow<List<Tag>> =
        store.state.map { s ->
            val byName = s.tags.associateBy { it.tag }
            selector(s.tags).map { resolveTag(it.tag, byName) }
        }.distinctUntilChanged()

    private fun isProtectedSpecialTag(tag: String): Boolean =
        tag == HIGHLIGHT_TAG_BASE_NAME ||
            tag.startsWith("${PRIORITY_TAG_BASE_NAME}_") ||
            tag.startsWith("${STATUS_TAG_BASE_NAME}_")
}

private fun Item.withTags(newTags: Set<String>): Item = when (this) {
    is Task -> copy(tags = newTags)
    is Event -> copy(tags = newTags)
    is Window -> copy(tags = newTags)
}

internal fun resolveTag(
    tagName: String,
    tagsByName: Map<String, TagRecord>,
    visited: Set<String> = emptySet(),
): Tag = when {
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
        if (record == null) Tag.Companion.TagBuilder(tagName).build()
        else {
            val nextVisited = visited + tagName
            val subTags = if (tagName in visited) emptySet()
            else record.subTagIds
                .filterNot { it in nextVisited }
                .map { resolveTag(it, tagsByName, nextVisited) }
                .toSet()
            Tag.Companion.TagBuilder(record.tag).apply {
                shorthand = record.shorthand
                aliases = record.aliases.toMutableSet()
                this.subTags = subTags.toMutableSet()
            }.build()
        }
    }
}
