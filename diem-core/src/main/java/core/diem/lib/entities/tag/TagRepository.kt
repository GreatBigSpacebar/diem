/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.entities.tag

import kotlinx.coroutines.flow.Flow

interface TagRepository {

    suspend fun getPrimaryKeyOfTag(tag: String): Any?
    suspend fun getTagByPrimaryKey(id: Any): Tag?

    /**
     * @param tag the name of the tag whose parents must be found
     * @return a [Flow] of a list of all generic tags which have in their
     *    collection of subTags ([Tag.GenericTag.subTags]), a tag whose name
     *    ([Tag.tag]) matches [tag]
     */
    fun findParentTags(tag: String): Flow<List<Tag>>

    /**
     * @param tag the name of the tag whose children are to be found
     * @return a flow of the list of tags which are subTags
     *    ([Tag.GenericTag.subTags]) of a tag whose name ([Tag.tag]) matches
     *    [tag]
     */
    fun findChildrenOf(tag: String): Flow<List<Tag>>

    /**
     * @param tag the name of the tag whose ancestors are to be found
     * @return a [Flow] of a [List] of all ancestors of a tag ([Tag]) whose
     *    name ([Tag.tag]) matches [tag]
     */
    fun findWithAllAncestors(tag: String): Flow<List<Tag>>

    /**
     * @param tag the name of the tag whose descendants are to be found
     * @return a [Flow] of a [List] of all descendants of a tag ([Tag]) whose
     *    name ([Tag.tag]) matches [tag]
     */
    fun findWithAllDescendants(tag: String): Flow<List<Tag>>

    /**
     * @return all tags stored in the database including special tags
     *    (category, status, tag, highlight)
     */
    fun getAllTags(): Flow<List<Tag>>

    /**
     * @return all tags, excluding special tags (category, status, tag,
     *    highlight)
     */
    fun getTags(): Flow<List<Tag>>

    /**
     * Match generic tags
     *
     * @param tags
     * @return
     */
    fun matchTags(vararg tags: String): Flow<List<Tag>>
    fun getCategories(): Flow<List<Tag>>

    /**
     * Match categories
     *
     * @param categories
     * @return
     */
    fun matchCategories(vararg categories: String): Flow<List<Tag>>

    /**
     * Get highlight tag
     *
     * @return
     */
    suspend fun getHighlightTag(): Tag
    fun getPriorityTags(): Flow<List<Tag>>
    fun getStatusTags(): Flow<List<Tag>>

    /**
     * Delete tag
     *
     * @param tag
     * @return
     */
    suspend fun deleteTag(tag: String)
    suspend fun clearSubTags(tag: String)

    /**
     * Rename tag
     *
     * @param oldTag
     * @param newTag
     * @return
     */
    suspend fun renameTag(oldTag: String, newTag: String)
    suspend fun replaceTagShorthand(tag: String, newShorthand: String)
    suspend fun replaceTagAliases(tag: String, vararg aliases: String)
    suspend fun removeTagAlias(tag: String, vararg aliases: String)
    suspend fun addTagAlias(tag: String, vararg aliases: String)
    suspend fun removeSubTag(tag: String, vararg childTags: String)
    suspend fun addSubTag(tag: String, vararg childTags: String)
    suspend fun createNewTag(name: String): Tag
    suspend fun createNewCategory(name: String): Tag
}
