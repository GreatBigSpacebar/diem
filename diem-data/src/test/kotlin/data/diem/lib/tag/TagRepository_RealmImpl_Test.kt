/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package data.diem.lib.tag

import com.google.common.truth.Truth.assertThat
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.entities.tag.dsl.NewTag
import core.diem.lib.entities.tag.dsl.tag
import core.diem.lib.entities.tag.dsl.with
import core.diem.lib.entities.tag.ext.asTag
import core.diem.lib.entities.tag.ext.removeIllegalCharacters
import core.diem.lib.entities.tag.ext.resolveKind
import data.diem.lib.SetupTeardownWatcher
import data.diem.lib.TestAnnouncer
import data.diem.lib.logT
import data.diem.lib.querydsl.mapFlow
import data.diem.lib.querydsl.peek
import data.diem.lib.querydsl.serializeCollection
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import io.realm.kotlin.internal.platform.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mongodb.kbson.ObjectId


@Suppress("LocalVariableName", "ClassName")
class TagRepository_RealmImpl_Test {

    @JvmField
    @Rule
    val testAnnouncer = TestAnnouncer()

    @JvmField
    @Rule
    val setupTeardownWatcher = SetupTeardownWatcher(testAnnouncer)

    private val highLightTag = RealmTag.fromTag(Tag.HighlightTag)

    private lateinit var evenTag: Tag
    private lateinit var oddTag: Tag
    private lateinit var specialNum: Tag
    private lateinit var nonExistentTag: Tag

    private lateinit var foundTags: Collection<Tag>
    private lateinit var foundTag: Tag
    private lateinit var exampleTagName: String
    private lateinit var config: RealmConfiguration
    private lateinit var realm: Realm
    private lateinit var repo: TagRepository
    private fun printFoundTags() {
        foundTags.forEach {
            val tag = it.resolveKind()
            logT(
                "Tag : (${tag.kind().name}) ${tag.tag} \"${tag.simpleName}\"${
                    if (tag is Tag.GenericTag) " ${
                        tag.subTags.serializeCollection { subTag ->
                            subTag.tag
                        }
                    }"
                    else ""
                }")
        }
    }

    private fun printFoundTag() {
        foundTag
            .resolveKind()
            .let { tag ->
                logT(
                    "Tag : (${tag.kind().name}) ${tag.tag} \"${tag.simpleName}\"${
                        if (tag is Tag.GenericTag) " ${
                            tag.subTags.serializeCollection { subTag ->
                                subTag.tag
                            }
                        }"
                        else ""
                    }")
            }
    }

    @Before
    fun setUp() {
        val range = (1..20)
        evenTag =
            NewTag("even")
                .with {
                    range
                        .filter { it % 2 == 0 }
                        .forEach {
                            tag("num_$it") {
                                if (it % 3 == 0)
                                    with {
                                        tag(highLightTag)
                                    }
                            }
                        }
                }
                .build()
        oddTag =
            NewTag("odd")
                .with {
                    range
                        .filter { it % 2 != 0 }
                        .forEach {
                            tag("num_$it") {
                                if (it % 3 == 0)
                                    with {
                                        tag(highLightTag)
                                    }
                            }
                        }
                }
                .build()

        specialNum = NewTag("the_number_20")
            .with {
                tag("positive_2") {
                    tag("multiple_of_2") {
                        tag(evenTag)
                    }
                }
            }
            .build()

        nonExistentTag = NewTag("what do you mean i'm not real?".removeIllegalCharacters()).build()
        exampleTagName = "example"

        config = RealmConfiguration
            .Builder(setOf(RealmTag::class))
            .name("tag-repository_realm-impl-test.realm")
            .initialData {
                copyAsNewRealmTag(specialNum)
                copyAsNewRealmTag(highLightTag)
                copyAsNewRealmTag(evenTag)
                copyAsNewRealmTag(oddTag)
                copyAsNewRealmTag(NewTag("category_work").build())
                copyAsNewRealmTag(NewTag("category_hustle").build())
                copyAsNewRealmTag(NewTag("category_fun").build())
                copyAsNewRealmTag(NewTag("category_life").build())
                Status.entries.forEach { copyAsNewRealmTag(it.asTag()) }
                Priority.entries.forEach { copyAsNewRealmTag(it.asTag()) }
            }
            .build()
        realm = Realm.open(config)
        repo = TagRepository_RealmImpl(realm = realm)

    }

    @Test
    fun `getIdOfTag - can get primary key of tag`() {
        val result = runBlocking {
            repo.getPrimaryKeyOfTag("num_2") as ObjectId?
        }
        logT("${result?.toHexString()} - $result")
        assertThat(result is ObjectId).isTrue()
    }

    @Test
    fun `can get RealmTag by primary key`() {

        val targetId = runBlocking { repo.getPrimaryKeyOfTag("num_2") as ObjectId? }
        require(targetId != null) { "no tag found with the given name" }

        logT("${targetId.toHexString()} - $targetId")
        val resultTag = runBlocking {
            repo.getTagByPrimaryKey(targetId) as RealmTag
        }
        logT("${resultTag._id.toHexString()} - ${resultTag._id} > tag: ${resultTag.tag}")
        val `target and result ids match` = (targetId.toHexString() == resultTag._id.toHexString())
        assertThat(`target and result ids match`).isTrue()
    }

    @Test
    fun `cannot create tags with the same name and different ids`() {

        val nova = NewTag(exampleTagName)
        val original = nova.build()
        val clone = nova.build()
        runBlocking {
            realm.write {
                copyAsNewRealmTag(original)
                logT("original tag successful")
                copyAsNewRealmTag(clone)
                logT("clone tag successful")
            }
        }
        val `only one copy exists`: Boolean =
            realm
                .realmTag()
                .matches(original.tag)
                .count()
                .find() == 1L

        assertThat(`only one copy exists`).isTrue()
    }

    @Test
    fun `can get all tags`() {
        foundTags = runBlocking {
            realm
                .query(RealmTag::class)
                .asFlow()
                .map { it.list }
                .take(1)
                .first()
        }
        printFoundTags()
    }

    @Test
    fun `can get parent tags`() {
        foundTags = runBlocking {
            repo
                .findParentTags("num_2")
                .take(1)
                .first()
        }
        printFoundTags()
    }

    @Test
    fun `can get child tags`() {

        foundTags = runBlocking {
            repo
                .findChildrenOf("odd")
                .take(1)
                .first()
        }
        printFoundTags()
    }

    @Test
    fun `can get categories`() {
        foundTags = repo
            .getCategories()
            .peek()
        printFoundTags()
    }

    @Test
    fun `can find from subTags`() {
        foundTags = runBlocking {
            realm
                .query(RealmTag::class)
                .hasSubTags("num_2", "num_4")
                .mapFlow()
                .peek()
        }
        printFoundTags()
        val result = foundTags.any { foundTag ->
            (foundTag as RealmTag).subTags.any { it.tag == "num_2" || it.tag == "num_4" }
        }
        assertThat(result).isTrue()
    }

    @Test
    fun `can get highlight tag`() {
        foundTag = runBlocking { repo.getHighlightTag() }
        printFoundTag()
        val result = foundTag.tag == Tag.HighlightTag.tag
        assertThat(result).isTrue()
    }

    @Test
    fun `can get ancestors`() {
        val results =
            repo
                .findWithAllAncestors("num_2")
        foundTags = results.peek()
        printFoundTags()
    }

    @Test
    fun `can get generic tags`() {
        val results = repo
            .getTags()
        foundTags = results.peek()
        printFoundTags()
    }

    @Test
    fun `can get status tags`() {
        val results = repo
            .getStatusTags()
        foundTags = results.peek()
        printFoundTags()
    }

    @Test
    fun `can get priority tags`() {
        val results = repo
            .getPriorityTags()
        foundTags = results.peek()
        printFoundTags()
    }

    @After
    fun tearDown() {

        realm.close()
        Realm.deleteRealm(config)
    }

    @Test
    fun `findAllAncestors ~ returns empty list when target tag not found`() {
        val results = repo
            .findWithAllAncestors(nonExistentTag.tag)

        foundTags = results.peek()
        printFoundTags()

        val result = foundTags.isEmpty()
        assertThat(result).isTrue()
    }

    @Test
    fun `findAllDescendants ~ returns empty list when target tag not found`() {
        val results = repo
            .findWithAllDescendants("MrSpok")
        foundTags = results.peek()
        printFoundTags()
    }

    @Test
    fun `findAllDescendants ~ returns all descendants of target tag`() {
        val results = repo
            .findWithAllDescendants(nonExistentTag.tag)


        foundTags = results.peek()
        printFoundTags()
    }

    @Test
    fun `findAllDescendants ~ only returns unique tags`() {
        val results = repo
            .findWithAllDescendants(nonExistentTag.tag)

        foundTags = results.peek()
        printFoundTags()

        val `all tags occur only once` = foundTags.all { tag ->
            foundTags.count { occurrence -> occurrence.tag == tag.tag } == 1
        }
        assertThat(`all tags occur only once`).isTrue()
    }

    @Test
    fun `matchCategories ~ results all matched in arguments`() {
        val arguments = setOf("work", "fun")
        foundTags = repo
            .matchCategories(categories = arguments.toTypedArray())
            .peek()
        printFoundTags()
        val `only matching results returned` = foundTags.all { resultTag ->
            val tag = resultTag.resolveKind()
            require(tag is Tag.Category) { "found a non-category result: ${tag.tag}" }
            arguments.contains(tag.category)
        }
        assertThat(`only matching results returned`).isTrue()
    }

    @Test
    fun `matchCategories ~ results are all category tags`() {

        val arguments = arrayOf("work", "fun")
        foundTags = repo
            .matchCategories(categories = arguments)
            .peek()

        val `all found tags are categories` = foundTags
            .map { it.resolveKind() }
            .all { it is Tag.Category }
        printFoundTags()
        assertThat(`all found tags are categories`).isTrue()
    }

    @Test
    fun `deleteTag - deleted tag no longer exists`() {
        var result = repo.matchTags(oddTag.tag)
        foundTag = result
            .peek()
            .first()
            .resolveKind()
        printFoundTag()
        runBlocking {
            repo.deleteTag(foundTag.tag)
        }
        result = repo.matchTags(oddTag.tag)

        val `no tag matches the argument anymore` = result
            .peek()
            .isEmpty()

        assertThat(`no tag matches the argument anymore`).isTrue()
    }

    @Test
    fun `renameTag - tag name has been replaced with new name`() {
        val targetTagName = "num_2"
        val newName = "funny_number_69"
        val targetTagId = runBlocking { repo.getPrimaryKeyOfTag(targetTagName) as ObjectId? }
        require(targetTagId != null) { "no tag found with the given name" }
        foundTag = runBlocking {
            repo.getTagByPrimaryKey(targetTagId) as RealmTag
        }
        printFoundTag()
        runBlocking {
            repo.renameTag(targetTagName, newName)
        }
        runBlocking {
            foundTag = repo
                .matchTags(newName)
                .peek()
                .first() as RealmTag
        }
        printFoundTag()
        val `tag with new name has same primary key as tag with old name` =
            (foundTag as RealmTag)._id.toHexString() == targetTagId.toHexString()
        assertThat(`tag with new name has same primary key as tag with old name`).isTrue()
    }

    @Test
    fun `renameTag - if tag cannot be found does nothing`() {
        runBlocking {
            repo.renameTag("gbiubfgeuh", "new thang")
        }
    }

    @Test
    fun `removeChildTag - removed child tag is no longer in subTags`() {
        var `child tag does not exist in subTags`: Boolean
        // identify target tag
        val targetTagName = evenTag.tag
        logT("looking in subTags of '$targetTagName'")
        // identify child tag
        val childTagName = (evenTag as Tag.GenericTag).subTags.random().tag
        logT("looking for child named '$childTagName'")
        // find persisted target tag
        foundTag = repo
            .matchTags(targetTagName)
            .peek()
            .first()
        printFoundTag()
        // confirm target child exists in subTags
        `child tag does not exist in subTags` =
            (foundTag as RealmTag).subTags.none { it.tag == childTagName }
        assertThat(`child tag does not exist in subTags`).isFalse()
        // remove child tag from target tag
        runBlocking {
            repo.removeSubTag(targetTagName, childTagName)
        }
        // confirm child tag does not exist in subtags
        foundTag = repo
            .matchTags(targetTagName)
            .peek()
            .first()
        `child tag does not exist in subTags` =
            (foundTag as RealmTag).subTags.none { it.tag == childTagName }
        assertThat(`child tag does not exist in subTags`).isTrue()
    }

    @Test
    fun `addChildTag - if tag exists add it to target tag as subTag`() {

        var `child tag does not exist in subTags`: Boolean
        // identify target tag
        val targetTagName = oddTag.tag
        logT("adding to subTags of '$targetTagName'")
        // identify child tag
        val childTagName = (evenTag as Tag.GenericTag).subTags.random().tag
        logT("adding child named '$childTagName'")
        // find persisted target tag
        foundTag = repo
            .matchTags(targetTagName)
            .peek()
            .first()
        printFoundTag()
        // confirm target child exists in subTags
        `child tag does not exist in subTags` =
            (foundTag as RealmTag).subTags.none { it.tag == childTagName }
        assertThat(`child tag does not exist in subTags`).isTrue()
        // remove child tag from target tag
        runBlocking {
            repo.addSubTag(targetTagName, childTagName)
        }
        // confirm child tag does not exist in subtags
        foundTag = repo
            .matchTags(targetTagName)
            .peek()
            .first()
        printFoundTag()
        `child tag does not exist in subTags` =
            (foundTag as RealmTag).subTags.none { it.tag == childTagName }
        assertThat(`child tag does not exist in subTags`).isFalse()
    }

    @Test
    fun `createNewTag - tag with new name exists after creation`() {
        var `tag with new name does exist`: Boolean
        val newTagName = "jarvis"

        `tag with new name does exist` = repo
            .matchTags(newTagName)
            .peek()
            .isNotEmpty()
        assertThat(`tag with new name does exist`).isFalse()

        runBlocking {
            repo.createNewTag(newTagName)
        }
        foundTag = repo
            .matchTags(newTagName)
            .peek()
            .first()
        printFoundTag()

        `tag with new name does exist` = repo
            .matchTags(newTagName)
            .peek()
            .isNotEmpty()


        assertThat(`tag with new name does exist`).isTrue()
    }

    @Test
    fun `createNewCategory - category with new name exists after creation`() {
        var `tag with new name does exist`: Boolean
        val newTagName = "ultron"

        `tag with new name does exist` = repo
            .matchCategories(newTagName)
            .peek()
            .isNotEmpty()
        assertThat(`tag with new name does exist`).isFalse()

        runBlocking {
            repo.createNewCategory(newTagName)
        }
        foundTag = repo
            .matchCategories(newTagName)
            .peek()
            .first()
        printFoundTag()

        `tag with new name does exist` = repo
            .matchCategories(newTagName)
            .peek()
            .isNotEmpty()


        assertThat(`tag with new name does exist`).isTrue()
    }

}

