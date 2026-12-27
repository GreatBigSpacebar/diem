package data.diem.lib.tag

import core.diem.lib.entities.tag.CATEGORY_TAG_BASE_NAME
import core.diem.lib.entities.tag.HIGHLIGHT_TAG_BASE_NAME
import core.diem.lib.entities.tag.PRIORITY_TAG_BASE_NAME
import core.diem.lib.entities.tag.STATUS_TAG_BASE_NAME
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.entities.tag.ext.categoryOf
import core.diem.lib.entities.tag.ext.formalTag
import data.diem.lib.storage.DiemDatabase
import data.diem.lib.storage.TagRecord
import data.diem.lib.storage.resolveTag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class TagRepositoryImpl(
    private val database: DiemDatabase,
) : TagRepository {

    override suspend fun getPrimaryKeyOfTag(tag: String): Any? {
        val formal = tag.trim().formalTag()
        return database.snapshot.value.tags.firstOrNull { it.tag == tag || it.tag == formal }?.tag
    }

    override suspend fun getTagByPrimaryKey(id: Any): Tag? {
        val tagName = id.toString()
        val snapshot = database.snapshot.value
        val tagsByName = snapshot.tags.associateBy { it.tag }
        return if (tagName in tagsByName) resolveTag(tagName, tagsByName) else null
    }

    override fun findParentTags(tag: String): Flow<List<Tag>> {
        val target = tag.trim().formalTag()
        return database.snapshot
            .map { snapshot ->
                val tagsByName = snapshot.tags.associateBy { it.tag }
                snapshot.tags
                    .filter { target in it.subTagIds || tag in it.subTagIds }
                    .map { resolveTag(it.tag, tagsByName) }
            }
            .distinctUntilChanged()
    }

    override fun findChildrenOf(tag: String): Flow<List<Tag>> {
        val target = tag.trim().formalTag()
        return database.snapshot
            .map { snapshot ->
                val tagsByName = snapshot.tags.associateBy { it.tag }
                val parent = tagsByName[tag] ?: tagsByName[target] ?: return@map emptyList()
                parent.subTagIds.map { resolveTag(it, tagsByName) }
            }
            .distinctUntilChanged()
    }

    override fun findWithAllAncestors(tag: String): Flow<List<Tag>> {
        val target = tag.trim().formalTag()
        return database.snapshot
            .map { snapshot ->
                val tagsByName = snapshot.tags.associateBy { it.tag }
                val start = tagsByName[tag]?.tag ?: tagsByName[target]?.tag ?: return@map emptyList()
                val collected = linkedSetOf(start)
                val queue = ArrayDeque<String>()
                queue.add(start)
                while (queue.isNotEmpty()) {
                    val current = queue.removeFirst()
                    snapshot.tags
                        .filter { current in it.subTagIds }
                        .forEach { parent ->
                            if (collected.add(parent.tag)) queue.add(parent.tag)
                        }
                }
                collected.map { resolveTag(it, tagsByName) }
            }
            .distinctUntilChanged()
    }

    override fun findWithAllDescendants(tag: String): Flow<List<Tag>> {
        val target = tag.trim().formalTag()
        return database.snapshot
            .map { snapshot ->
                val tagsByName = snapshot.tags.associateBy { it.tag }
                val start = tagsByName[tag]?.tag ?: tagsByName[target]?.tag ?: return@map emptyList()
                val collected = linkedSetOf(start)
                val queue = ArrayDeque<String>()
                queue.add(start)
                while (queue.isNotEmpty()) {
                    val current = queue.removeFirst()
                    tagsByName[current]?.subTagIds.orEmpty().forEach { child ->
                        if (collected.add(child)) queue.add(child)
                    }
                }
                collected.map { resolveTag(it, tagsByName) }
            }
            .distinctUntilChanged()
    }

    override fun getAllTags(): Flow<List<Tag>> = mapTags { it }

    override fun getTags(): Flow<List<Tag>> =
        mapTags { list -> list.filter { it.kind == Tag.Kind.Generic.ordinal } }

    override fun matchTags(vararg tags: String): Flow<List<Tag>> {
        val queries = tags.map { it.trim().lowercase() }.filter { it.isNotBlank() }
        return mapTags { list ->
            val generics = list.filter { it.kind == Tag.Kind.Generic.ordinal }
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
        mapTags { list -> list.filter { it.kind == Tag.Kind.Category.ordinal } }

    override fun matchCategories(vararg categories: String): Flow<List<Tag>> {
        val queries = categories.map { it.trim().lowercase() }.filter { it.isNotBlank() }
        return mapTags { list ->
            val cats = list.filter { it.kind == Tag.Kind.Category.ordinal }
            if (queries.isEmpty()) cats
            else cats.filter { rec -> queries.any { q -> rec.tag.lowercase().contains(q) } }
        }
    }

    override suspend fun getHighlightTag(): Tag = Tag.HighlightTag

    override fun getPriorityTags(): Flow<List<Tag>> =
        mapTags { list -> list.filter { it.kind == Tag.Kind.Priority.ordinal } }

    override fun getStatusTags(): Flow<List<Tag>> =
        mapTags { list -> list.filter { it.kind == Tag.Kind.Status.ordinal } }

    override suspend fun deleteTag(tag: String) {
        val normalized = tag.trim().formalTag()
        if (isProtectedSpecialTag(tag) || isProtectedSpecialTag(normalized)) return

        database.update { snapshot ->
            val targets = setOf(tag, normalized)
            snapshot.copy(
                tags = snapshot.tags
                    .filterNot { it.tag in targets }
                    .map { rec -> rec.copy(subTagIds = rec.subTagIds.filterNot { it in targets }) },
                plans = snapshot.plans.map { plan ->
                    plan.copy(tags = plan.tags.filterNot { it in targets })
                },
            )
        }
    }

    override suspend fun clearSubTags(tag: String) = modifyTag(tag) { rec ->
        rec.copy(subTagIds = emptyList())
    }

    override suspend fun renameTag(oldTag: String, newTag: String) {
        val oldFormal = oldTag.trim().formalTag()
        val isCategory = oldTag.startsWith("${CATEGORY_TAG_BASE_NAME}_")
        val newFormal = if (isCategory) {
            Tag.categoryOf(newTag.removePrefix("${CATEGORY_TAG_BASE_NAME}_").formalTag()).tag
        } else {
            newTag.trim().formalTag()
        }
        if (newFormal.isBlank() || isProtectedSpecialTag(oldTag) || isProtectedSpecialTag(oldFormal)) return

        database.update { snapshot ->
            val oldKeys = setOf(oldTag, oldFormal)
            val tags = snapshot.tags
                .map { rec ->
                    val renamed = if (rec.tag in oldKeys) rec.copy(tag = newFormal) else rec
                    renamed.copy(
                        subTagIds = renamed.subTagIds.map { if (it in oldKeys) newFormal else it }.distinct(),
                    )
                }
                .distinctBy { it.tag }

            val plans = snapshot.plans.map { plan ->
                plan.copy(tags = plan.tags.map { if (it in oldKeys) newFormal else it }.distinct())
            }
            snapshot.copy(tags = tags, plans = plans)
        }
    }

    override suspend fun replaceTagShorthand(tag: String, newShorthand: String) =
        modifyTag(tag) { rec -> rec.copy(shorthand = newShorthand.trim()) }

    override suspend fun replaceTagAliases(tag: String, vararg aliases: String) =
        modifyTag(tag) { rec ->
            rec.copy(aliases = aliases.map { it.trim().formalTag() }.filter { it.isNotBlank() }.distinct())
        }

    override suspend fun removeTagAlias(tag: String, vararg aliases: String) {
        val removeSet = aliases.map { it.trim().formalTag() }.toSet()
        modifyTag(tag) { rec ->
            rec.copy(aliases = rec.aliases.filterNot { it in removeSet || it in aliases })
        }
    }

    override suspend fun addTagAlias(tag: String, vararg aliases: String) {
        val toAdd = aliases.map { it.trim().formalTag() }.filter { it.isNotBlank() }
        modifyTag(tag) { rec ->
            rec.copy(aliases = (rec.aliases + toAdd).distinct())
        }
    }

    override suspend fun removeSubTag(tag: String, vararg childTags: String) {
        val removeSet = childTags.map { it.trim().formalTag() }.toSet()
        modifyTag(tag) { rec ->
            rec.copy(subTagIds = rec.subTagIds.filterNot { it in removeSet || it in childTags })
        }
    }

    override suspend fun addSubTag(tag: String, vararg childTags: String) {
        val parentFormal = tag.trim().formalTag()
        val children = childTags.map { it.trim().formalTag() }
            .filter { it.isNotBlank() && it != parentFormal && !isProtectedSpecialTag(it) }
        if (children.isEmpty()) return

        database.update { snapshot ->
            val tags = snapshot.tags.toMutableList()
            children.forEach { child ->
                if (tags.none { it.tag == child }) {
                    tags += TagRecord(tag = child, kind = Tag.Kind.Generic.ordinal)
                }
            }
            val updated = tags.map { rec ->
                if (rec.tag == tag || rec.tag == parentFormal) {
                    rec.copy(subTagIds = (rec.subTagIds + children).distinct())
                } else rec
            }
            snapshot.copy(tags = updated)
        }
    }

    override suspend fun createNewTag(name: String): Tag {
        val formal = name.trim().formalTag()
        if (formal.isBlank()) return Tag.Companion.TagBuilder("new_tag").build()

        return database.transaction { snapshot ->
            val existing = snapshot.tags.firstOrNull { it.tag == formal }
            val next = if (existing == null) {
                snapshot.copy(
                    tags = snapshot.tags + TagRecord(tag = formal, kind = Tag.Kind.Generic.ordinal),
                )
            } else snapshot
            val tagsByName = next.tags.associateBy { it.tag }
            next to resolveTag(formal, tagsByName)
        }
    }

    override suspend fun createNewCategory(name: String): Tag {
        val clean = name.removePrefix("${CATEGORY_TAG_BASE_NAME}_").trim().formalTag()
        val categoryTag = Tag.categoryOf(clean.ifBlank { "general" })

        return database.transaction { snapshot ->
            val existing = snapshot.tags.firstOrNull { it.tag == categoryTag.tag }
            val next = if (existing == null) {
                snapshot.copy(
                    tags = snapshot.tags + TagRecord(
                        tag = categoryTag.tag,
                        kind = Tag.Kind.Category.ordinal,
                    ),
                )
            } else snapshot
            next to categoryTag
        }
    }

    private suspend fun modifyTag(tag: String, transform: (TagRecord) -> TagRecord) {
        val formal = tag.trim().formalTag()
        database.update { snapshot ->
            snapshot.copy(
                tags = snapshot.tags.map { rec ->
                    if (rec.tag == tag || rec.tag == formal) transform(rec) else rec
                },
            )
        }
    }

    private fun mapTags(selector: (List<TagRecord>) -> List<TagRecord>): Flow<List<Tag>> {
        return database.snapshot
            .map { snapshot ->
                val tagsByName = snapshot.tags.associateBy { it.tag }
                selector(snapshot.tags).map { resolveTag(it.tag, tagsByName) }
            }
            .distinctUntilChanged()
    }

    private fun isProtectedSpecialTag(tag: String): Boolean =
        tag == HIGHLIGHT_TAG_BASE_NAME ||
            tag.startsWith("${PRIORITY_TAG_BASE_NAME}_") ||
            tag.startsWith("${STATUS_TAG_BASE_NAME}_")
}
