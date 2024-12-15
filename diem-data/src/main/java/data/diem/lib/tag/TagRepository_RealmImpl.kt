/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package data.diem.lib.tag

import core.diem.lib.entities.tag.CATEGORY_TAG_BASE_NAME
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.entities.tag.ext.categoryOf
import core.diem.lib.entities.tag.ext.formalTag
import data.diem.lib.querydsl.RealmDslTokens
import data.diem.lib.querydsl.findFirst
import data.diem.lib.querydsl.mapFlow
import data.diem.lib.querydsl.modifyFound
import data.diem.lib.querydsl.queryFormat
import data.diem.lib.querydsl.subQuery
import io.realm.kotlin.Realm
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.mongodb.kbson.ObjectId

@Suppress("ClassName")
class TagRepository_RealmImpl(private val realm: Realm) : TagRepository {

    override suspend fun getPrimaryKeyOfTag(tag: String): ObjectId? {
        return try {
            realm
                .realmTag()
                .matches(tag)
                .findFirst()
                ._id
        } catch (e: NoSuchElementException) {
            null
        }
    }

    override suspend fun getTagByPrimaryKey(id: Any): RealmTag? {
        require(id is ObjectId) { "`id` argument must be of type: [${ObjectId::class.qualifiedName}]" }
        return try {
            realm
                .realmTag()
                .objectId(id)
                .findFirst()
        } catch (e: NoSuchElementException) {
            null
        }
    }

    private fun findChildrenRecursive(tag: Tag): List<Tag> {

        val children = realm
            .realmTag()
            .childOf(tag.tag)
            .find()

        val descendants = children
            .map { parentTag ->
                findChildrenRecursive(parentTag)
            }
            .flatten()
            .distinctBy { it.tag }

        return listOf(children, descendants).flatten()

    }

    private fun findParentsRecursive(tag: Tag): List<Tag> {

        val parents = realm
            .realmTag()
            .query(
                "${RealmTag::subTags.name}.${RealmDslTokens.Count} > 0"
            )
            .subQuery(RealmTag::subTags) {
                "$it.${RealmTag::tag.name} = ${queryFormat(tag.tag)} "
            }
            .find()

        val ancestors = parents
            .map { parentTag ->
                findParentsRecursive(parentTag)
            }
            .flatten()

        return listOf(parents, ancestors).flatten()

    }

    override fun findParentTags(tag: String): Flow<List<Tag>> {
        return realm
            .realmTag()
            .parentOf(tag)
            .mapFlow()
    }

    override fun findChildrenOf(tag: String): Flow<List<Tag>> {
        return realm
            .realmTag()
            .childOf(tag)
            .mapFlow()
    }

    override fun findWithAllAncestors(tag: String): Flow<List<Tag>> {
        val targetTag: RealmTag
        try {
            targetTag = realm
                .realmTag()
                .matches(tag)
                .find()
                .first()
        } catch (e: NoSuchElementException) {
            return flow { emit(emptyList()) }
        }
        return flow {
            emit(findParentsRecursive(targetTag))
        }
    }

    override fun findWithAllDescendants(tag: String): Flow<List<Tag>> {
        val targetTag: RealmTag
        try {
            targetTag = realm
                .realmTag()
                .matches(tag)
                .find()
                .first()
        } catch (e: NoSuchElementException) {
            return flow { emit(emptyList()) }
        }
        return flow { emit(findChildrenRecursive(targetTag)) }
    }

    override fun getTags(): Flow<List<Tag>> {
        return realm
            .realmTag()
            .isGeneric()
            .mapFlow()

    }

    override fun getAllTags(): Flow<List<Tag>> {
        return realm
            .realmTag()
            .mapFlow()
    }

    override fun matchTags(vararg tags: String): Flow<List<Tag>> {
        return realm
            .realmTag()
            .matches(
                tags = tags
                    .toSet()
                    .toTypedArray()
            )
            .mapFlow()
    }

    override suspend fun getHighlightTag(): Tag {
        return realm
            .realmTag()
            .isHighlight()
            .first()
            .find() ?: realm.write { copyAsNewRealmTag(Tag.HighlightTag) }
    }

    override fun getCategories(): Flow<List<Tag>> {
        return realm
            .realmTag()
            .isCategory()
            .mapFlow()

    }

    override fun matchCategories(vararg categories: String): Flow<List<Tag>> {
        return realm
            .realmTag()
            .isCategory()
            .matches(tags = categories
                .map { "${CATEGORY_TAG_BASE_NAME}_${it.formalTag()}" }
                .toTypedArray())
            .mapFlow()
    }

    override fun getPriorityTags(): Flow<List<Tag>> {
        return realm
            .realmTag()
            .isPriority()
            .mapFlow()
    }

    override fun getStatusTags(): Flow<List<Tag>> {
        return realm
            .realmTag()
            .isStatus()
            .mapFlow()
    }

    override suspend fun deleteTag(tag: String) {
        realm.write {
            val targetTag =
                realmTag()
                    .matches(tag)
            delete(targetTag)
        }
    }

    override suspend fun clearSubTags(tag: String) {
        realm.write {
            val targetTag =
                realmTag()
                    .matches(tag)
                    .findFirst()
            findLatest(targetTag)?.apply {
                subTags.clear()
            }
        }
    }

    override suspend fun renameTag(oldTag: String, newTag: String) {

        realm.write {
            modifyFound({ realmTag().matches(oldTag) }) { liveTag ->
                liveTag.tag = newTag
            }
        }
    }

    override suspend fun replaceTagShorthand(tag: String, newShorthand: String) {
        realm.write {
            modifyFound({ realmTag().matches(tag) }) { liveTag ->
                liveTag.shorthand = newShorthand
            }
        }
    }

    override suspend fun replaceTagAliases(tag: String, vararg aliases: String) {
        realm.write {
            modifyFound({ realmTag().matches(tag) }) { liveTag ->
                liveTag.aliases.clear()
                liveTag.aliases.addAll(aliases)
            }
        }
    }

    override suspend fun removeTagAlias(tag: String, vararg aliases: String) {
        realm.write {
            modifyFound({ realmTag().matches(tag) }) { liveTag ->
                aliases.forEach {
                    liveTag.aliases.remove(it)
                }
            }
        }
    }

    override suspend fun addTagAlias(tag: String, vararg aliases: String) {
        realm.write {

            modifyFound({ realmTag().matches(tag) }) { liveTag ->
                aliases.forEach {
                    if (aliases.contains(it))
                        liveTag.aliases.remove(it)
                }
            }
        }
    }

    override suspend fun removeSubTag(tag: String, vararg childTags: String) {
        realm.write {
            modifyFound({ realmTag().matches(tag) }) { liveTag ->
                liveTag.subTags
                    .filter { subTag -> childTags.any { it == subTag.tag } }
                    .forEach {
                        liveTag.subTags.remove(it)
                    }
            }
        }
    }

    override suspend fun addSubTag(tag: String, vararg childTags: String) {
        realm.write {
            modifyFound({ realmTag().matches(tag) }) { liveTag ->
                realmTag()
                    .matches(tags = childTags)
                    .find()
                    .forEach {
                        liveTag.subTags.add(it)
                    }
            }
        }
    }

    override suspend fun createNewTag(name: String): Tag {
        return realm.write {
            copyAsNewRealmTag(
                Tag.Companion
                    .TagBuilder(name)
                    .build()
            )
        }
    }

    override suspend fun createNewCategory(name: String): Tag {
        return realm.write { copyAsNewRealmTag(Tag.categoryOf(name)) }
    }
}

