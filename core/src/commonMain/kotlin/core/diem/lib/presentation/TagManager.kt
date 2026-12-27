package core.diem.lib.presentation

import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.TagRepository
import kotlinx.coroutines.flow.Flow

class TagManager(private val repository: TagRepository) {
    val tags: Flow<List<Tag>> get() = repository.getTags()
    val categories: Flow<List<Tag>> get() = repository.getCategories()
    val allTags: Flow<List<Tag>> get() = repository.getAllTags()

    fun matchTags(vararg queries: String): Flow<List<Tag>> = repository.matchTags(*queries)
    fun findChildrenOf(tag: String): Flow<List<Tag>> = repository.findChildrenOf(tag)
    fun findParentTags(tag: String): Flow<List<Tag>> = repository.findParentTags(tag)

    suspend fun createTag(name: String): Tag = repository.createNewTag(name)
    suspend fun createCategory(name: String): Tag = repository.createNewCategory(name)
    suspend fun renameTag(oldTag: String, newTag: String) = repository.renameTag(oldTag, newTag)
    suspend fun deleteTag(tag: String) = repository.deleteTag(tag)
    suspend fun addSubTag(parentTag: String, vararg childTags: String) =
        repository.addSubTag(parentTag, *childTags)
    suspend fun removeSubTag(parentTag: String, vararg childTags: String) =
        repository.removeSubTag(parentTag, *childTags)
    suspend fun clearSubTags(parentTag: String) = repository.clearSubTags(parentTag)
}