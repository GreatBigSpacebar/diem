package data.diem.lib.plan

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Breadcrumb
import core.diem.lib.entities.plan.BreadcrumbTrail
import core.diem.lib.entities.plan.GROUP_BASE_NAME
import core.diem.lib.entities.plan.PHASE_BASE_NAME
import core.diem.lib.entities.plan.PROJECT_BASE_NAME
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.plan.TASK_BASE_NAME
import core.diem.lib.entities.plan.dsl.NewPlan
import core.diem.lib.entities.plan.request.PlanRequest
import core.diem.lib.entities.plan.request.PlanResultEntry
import core.diem.lib.entities.plan.trailOf
import core.diem.lib.entities.tag.ext.asTag
import core.diem.lib.entities.tag.ext.categoryOf
import core.diem.lib.entities.tag.ext.resolveKind
import core.diem.lib.entities.plan.ext.resolveKind
import core.diem.lib.tag.Tag
import core.diem.lib.tag.dsl.NewTag
import data.diem.lib.querydsl.RealmDslTokens.ALL
import data.diem.lib.querydsl.RealmDslTokens.ANY
import data.diem.lib.querydsl.RealmDslTokens.And
import data.diem.lib.querydsl.RealmDslTokens.CONTAINS
import data.diem.lib.querydsl.RealmDslTokens.ContainsCI
import data.diem.lib.querydsl.RealmDslTokens.Or
import data.diem.lib.querydsl.findFirst
import data.diem.lib.querydsl.queryFormat
import data.diem.lib.tag.RealmTag
import data.diem.lib.tag.copyAsNewRealmTag
import data.diem.lib.tag.isHighlight
import data.diem.lib.tag.matches
import data.diem.lib.tag.realmTag
import io.realm.kotlin.Realm
import io.realm.kotlin.internal.platform.runBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.mongodb.kbson.ObjectId

@Suppress("ClassName")
class PlanRepository_RealmImpl(private val realm: Realm) : PlanRepository {
    override fun generateKey(): Any = ObjectId()

    override fun restoreKey(abstractKey: String): Any = ObjectId(hexString = abstractKey)
    override fun abstractKey(key: Any): String {
        require(key is ObjectId)
        return key.toHexString()
    }

    override suspend fun createNewPlan(kind: Plan.Kind, title: String): PlanResultEntry<Plan> {
        return realm.write {
            val newPlan = with(NewPlan) {
                when (kind) {
                    Plan.Kind.Project -> project(title)
                    Plan.Kind.Group -> group(title)
                    else -> task(title)
                }
            }
            copyAsNewRealmPlan(
                newPlan
            ).let {
                PlanResultEntry(
                    it._id,
                    it.resolveKind()
                )
            }
        }
    }

    override suspend fun getPrimaryKeyOfPlan(abstractKey: String): Any? {
        return try {
            val id = ObjectId(hexString = abstractKey)
            realm
                .realmPlan()
                .objectId(id)
                .findFirst()
                ._id
        } catch (e: NoSuchElementException) {
            null
        }
    }

    override suspend fun getPlanByPrimaryKey(key: Any): PlanResultEntry<Plan>? {
        require(key is ObjectId)
        return try {
            realm
                .realmPlan()
                .objectId(key)
                .findFirst()
                .result()
        } catch (e: NoSuchElementException) {
            null
        }
    }

    override fun watchPlanByPrimaryKey(key: Any): Flow<PlanResultEntry<Plan>?> {
        require(key is ObjectId)
        return realm
            .realmPlan()
            .objectId(key)
            .asFlow()
            .map {
                try {
                    it.list
                        .first()
                        .let {
                            PlanResultEntry(it._id, it.resolveKind())
                        }
                } catch (e: NoSuchElementException) {
                    null
                }
            }
    }

    override suspend fun getPlansByPrimaryKey(vararg keys: Any): Flow<List<PlanResultEntry<Plan>>> {
        require(keys.all { it is ObjectId })
        @Suppress("UNCHECKED_CAST") val allKeys = (keys.toList() as List<ObjectId>).toTypedArray()
        return realm
            .realmPlan()
            .objectIds(*allKeys)
            .mapResults()
    }

    override suspend fun getBreadcrumbTrailOf(key: Any): BreadcrumbTrail {
        require(key is ObjectId)
        return trailOf() {
            val item = realm
                .realmPlan()
                .objectId(key)
                .findFirst()
            Breadcrumb(item._id, item.title)
        }
    }

    override fun getAllPlans(): Flow<List<PlanResultEntry<Plan>>> {
        return realm
            .realmPlan()
            .mapResults()

    }

    override fun getAllHeadPlans(): Flow<List<PlanResultEntry<Plan>>> {
        return realm
            .realmPlan()
            .hasNoBacklinksToRealmPlans()
            .mapResults()
    }

    override suspend fun getParentOfPlan(abstractKey: String): PlanResultEntry<Plan>? {
        return try {
            realm
                .realmPlan()
                .parentOf(abstractKey)
                .findFirst()
                .result()
        } catch (e: NoSuchElementException) {
            null
        }
    }

    override suspend fun getChildrenOfPlan(abstractKey: String): PlanResultEntry<Plan>? {
        return try {
            realm
                .realmPlan()
                .childOf(abstractKey)
                .findFirst()
                .result()
        } catch (e: NoSuchElementException) {
            null
        }
    }


    override fun getAllProjects(): Flow<List<PlanResultEntry<Plan.Project>>> {
        return realm
            .realmPlan()
            .isProject()
            .mapProjectResults()
    }

    override fun getAllGroups(): Flow<List<PlanResultEntry<Plan.Group>>> {
        return realm
            .realmPlan()
            .isGroup()
            .mapGroupResults()
    }

    override fun getAllTasks(): Flow<List<PlanResultEntry<Plan.Task>>> {
        return realm
            .realmPlan()
            .isTask()
            .mapTaskResults()
    }

    override fun searchTasks(search: String): Flow<List<PlanResultEntry<Plan.Task>>> {
        return realm
            .realmPlan()
            .isTask()
            .textSearch(search)
            .mapTaskResults()
    }

    override fun searchPlans(search: String): Flow<List<PlanResultEntry<Plan>>> {
        return realm
            .realmPlan()
            .textSearch(search)
            .mapResults()
    }

    override suspend fun filterPlans(request: PlanRequest): Flow<List<PlanResultEntry<Plan>>> {

        val includedTags = realm
            .realmTag()
            .matches(*request.includedTags.toTypedArray())
            .find()
            .map { it.tag }
            .distinct()
        val excludedTags = realm
            .realmTag()
            .matches(*request.excludedTags.toTypedArray())
            .find()
            .map { it.tag }
            .distinct()
            .filter {
                !includedTags.contains(it)
            }

        val titleQuery =
            "${RealmPlan::title.name} ${if (request.caseSensitiveText) CONTAINS else ContainsCI} $ANY ${request.title.queryFormat()}"
        val noteQuery =
            "${RealmPlan::note.name} ${if (request.caseSensitiveText) CONTAINS else ContainsCI} $ANY ${request.note.queryFormat()}"

        val tagQuery = buildString {
            append("(${RealmPlan::tags}.${RealmTag::tag} == $ANY ${includedTags.queryFormat()})")
            append(" $And ")
            append("(${RealmPlan::tags}.${RealmTag::tag} != $ALL ${excludedTags.queryFormat()})")
        }


        val finalQuery = setOf(
            titleQuery,
            noteQuery,
            tagQuery
        ).joinToString(
            separator = " ${if (request.strictMode) And else Or} "
        ) {
            "($it)"
        }

        return realm
            .realmPlan()
            .query(finalQuery)
            .mapResults()
    }

    override suspend fun convertPlan(key: Any, kind: Plan.Kind, dumpChildren: Boolean): Any? {

        require(key is ObjectId) { "passed key $key is not `ObjectId`" }

        var newPlanId: ObjectId? = null
        realm.write {
            val targetPlan = realmPlan()
                .objectId(key)
                .findFirst()

            if (kind == targetPlan.kind()) {
                return@write
            }

            // Convert

            when (kind) {
                Plan.Kind.Generic, Plan.Kind.Phase -> return@write // Disallow conversion to Generic Plan

                Plan.Kind.Task -> {
                    NewPlan.task {
                        name(targetPlan.simpleTitle)
                        note(targetPlan.note)
                        priority(targetPlan.priority)
                        status(targetPlan.status)
                        targetPlan.category?.let {
                            category(it)
                        }
                    }.let {
                        val newPlan = copyAsNewRealmPlan(it)
                        newPlanId = newPlan._id
                        findLatest(newPlan)?.tags?.addAll(targetPlan.tags)
                    }
                }

                Plan.Kind.Group -> {

                    NewPlan.group {
                        name(targetPlan.simpleTitle)
                        note(targetPlan.note)
                        priority(targetPlan.priority)
                        status(targetPlan.status)
                        targetPlan.category?.let {
                            category(it)
                        }
                    }.let {
                        val newPlan = copyAsNewRealmPlan(it)
                        newPlanId = newPlan._id
                        findLatest(newPlan)?.tags?.addAll(targetPlan.tags)
                    }
                }

                Plan.Kind.Project -> {
                    NewPlan.project {
                        name(targetPlan.simpleTitle)
                        note(targetPlan.note)
                        priority(targetPlan.priority)
                        status(targetPlan.status)
                        targetPlan.category?.let {
                            category(it)
                        }
                    }.let {
                        val newPlan = copyAsNewRealmPlan(it)
                        newPlanId = newPlan._id
                        findLatest(newPlan)?.tags?.addAll(targetPlan.tags)
                    }
                }
            }
            // Dump / Migrate Children
            if (
                dumpChildren
                && targetPlan.kind() != Plan.Kind.Task
                && targetPlan.subPlans.isNotEmpty()
            ) {
                targetPlan.subPlans.forEach { subPlan ->
                    findLatest(subPlan)?.let { latestInstance ->
                        delete(
                            latestInstance
                        )
                    }
                }
            }
            // delete original
            findLatest(targetPlan)?.let { delete(it) }
        }
        return newPlanId
    }
        realm.write {
            val targetPlan = realmPlan()
                .objectId(key)
                .findFirst()

            if (recursive) {
                targetPlan.subPlans.forEach {
                    runBlocking {
                        deletePlan(it._id.toHexString(), true)
                    }
                }
            }
            findLatest(targetPlan)?.let {
                delete(it)
            }
        }
    }

    override suspend fun highlightPlan(key: Any) {
        require(key is ObjectId)

        realm.write {
            val targetPlan = realmPlan()
                .objectId(key)
                .findFirst()
            val highlightTag =
                realmTag()
                    .isHighlight()
                    .findFirst()
            findLatest(targetPlan)?.let { realmPlan ->
                realmPlan.tags.removeAll { realmTag ->
                    realmTag.tag == Tag.HighlightTag.tag
                }
                realmPlan.tags.add(highlightTag)
            }
        }
    }

    override suspend fun removeHighlight(key: Any) {
        require(key is ObjectId)

        realm.write {
            val targetPlan = realmPlan()
                .objectId(key)
                .findFirst()
            findLatest(targetPlan)?.let { realmPlan ->
                realmPlan.tags.removeAll { realmTag ->
                    realmTag.tag == Tag.HighlightTag.tag
                }
            }
        }
    }

    override suspend fun setStatus(key: Any, status: Status) {
        require(key is ObjectId)
        realm.write {
            val targetPlan = realmPlan()
                .objectId(key)
                .findFirst()

            findLatest(targetPlan)?.apply {

                tags.removeAll {
                    (it as Tag).resolveKind() is Tag.StatusTag
                }

                tags.add(RealmTag.fromTag(status.asTag()))
            }
        }
    }

    override suspend fun setPriority(key: Any, priority: Priority) {
        require(key is ObjectId)
        realm.write {
            val targetPlan = realmPlan()
                .objectId(key)
                .findFirst()

            findLatest(targetPlan)?.apply {

                tags.removeAll {
                    it.kind() == Tag.Kind.Priority
                }

                tags.add(RealmTag.fromTag(priority.asTag()))
            }
        }
    }

    override suspend fun updatePlanTitle(key: Any, newTitle: String) {
        require(key is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(key)
                    .findFirst()
            )?.apply {
                title = when (kind()) {
                    Plan.Kind.Task -> "${TASK_BASE_NAME}_$newTitle"
                    Plan.Kind.Group -> "${GROUP_BASE_NAME}_$newTitle"
                    Plan.Kind.Phase -> "${PHASE_BASE_NAME}_$newTitle"
                    Plan.Kind.Project -> "${PROJECT_BASE_NAME}_$newTitle"
                    else -> throw IllegalStateException("the `kind` of this plan is abnormal")
                }
            }
        }
    }

    override suspend fun updatePlanNote(key: Any, newNote: String) {
        require(key is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(key)
                    .findFirst()
            )?.apply {
                note = newNote
            }
        }
    }

    override suspend fun updatePlanPriority(key: Any, priority: Priority) {
        require(key is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(key)
                    .findFirst()
            )?.apply {
                tags.removeAll(
                    tags.filter {
                        it.kind() == Tag.Kind.Priority
                    }
                )
                tags.add(RealmTag.fromTag(priority.asTag()))
            }
        }
    }

    override suspend fun updatePlanStatus(key: Any, status: Status) {
        require(key is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(key)
                    .findFirst()
            )?.apply {
                tags.removeAll(
                    tags.filter {
                        it.kind() == Tag.Kind.Status
                    }
                )
                tags.add(RealmTag.fromTag(status.asTag()))
            }
        }
    }

    override suspend fun updatePlanCategory(key: Any, newCategory: String) {
        require(key is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(key)
                    .findFirst()
            )?.apply {
                tags.removeAll(tags.filter { it.kind() == Tag.Kind.Category })
                val updatedTag = copyAsNewRealmTag(RealmTag.fromTag(Tag.categoryOf(newCategory)))
                tags.add(updatedTag)
            }
        }
    }

    override suspend fun clearPlanTags(key: Any) {
        require(key is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(key)
                    .findFirst()
            )?.apply {
                tags.removeAll {
                    it.kind() != Tag.Kind.Priority
                            && it.kind() != Tag.Kind.Status
                            && it.kind() != Tag.Kind.Category
                            && it.kind() != Tag.Kind.Highlight
                }
            }
        }
    }

    override suspend fun addTagsToPlan(key: Any, vararg newTags: String) {
        require(key is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(key)
                    .findFirst()
            )?.apply {
                newTags.forEach { tag ->
                    copyAsNewRealmTag(RealmTag.fromTag(NewTag(tag).build()))
                }
                val existingRealmTags = realmTag()
                    .matches(*newTags)
                    .find()
                    .filter { fTag -> tags.none { it.tag == fTag.tag } }

                tags.addAll(existingRealmTags)
            }
        }
    }

    override suspend fun removeTagsFromPlan(key: Any, vararg tagsToRemove: String) {
        require(key is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(key)
                    .findFirst()
            )?.apply {
                tags.removeAll(
                    tags.filter { fTag ->
                        tagsToRemove.any {
                            fTag.tag == it
                        }
                    }
                )
            }
        }
    }
}
