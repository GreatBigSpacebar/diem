package data.diem.lib.plan

import core.diem.lib.plan.Plan
import core.diem.lib.tag.Tag
import core.diem.lib.tag.dsl.NewTag
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Breadcrumb
import core.diem.lib.entities.plan.BreadcrumbTrail
import core.diem.lib.entities.plan.GROUP_BASE_NAME
import core.diem.lib.entities.plan.PHASE_BASE_NAME
import core.diem.lib.entities.plan.PROJECT_BASE_NAME
import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.plan.TASK_BASE_NAME
import core.diem.lib.entities.plan.trailOf
import core.diem.lib.entities.tag.ext.asTag
import core.diem.lib.entities.tag.ext.categoryOf
import data.diem.lib.querydsl.findFirst
import data.diem.lib.querydsl.mapFlow
import data.diem.lib.tag.RealmTag
import data.diem.lib.tag.copyAsNewRealmTag
import data.diem.lib.tag.matches
import data.diem.lib.tag.realmTag
import io.realm.kotlin.Realm
import io.realm.kotlin.internal.platform.runBlocking
import kotlinx.coroutines.flow.Flow
import org.mongodb.kbson.ObjectId

@Suppress("ClassName")
class PlanRepository_RealmImpl(private val realm: Realm) : PlanRepository {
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

    override suspend fun getPlanByPrimaryKey(key: Any): Plan? {
        require(key is ObjectId)
        return try {
            realm
                .realmPlan()
                .objectId(key)
                .findFirst()
        } catch (e: NoSuchElementException) {
            null
        }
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

    override fun getAllPlans(): Flow<List<Plan>> {
        return realm
            .realmPlan()
            .mapFlow()
    }

    override fun getAllHeadPlans(): Flow<List<Plan>> {
        return realm
            .realmPlan()
            .hasNoBacklinksToRealmPlans()
            .mapFlow()
    }

    override suspend fun getParentOfPlan(abstractKey: String): Plan? {
        return try {
            realm
                .realmPlan()
                .parentOf(abstractKey)
                .findFirst()
        } catch (e: NoSuchElementException) {
            null
        }
    }

    override suspend fun getChildrenOfPlan(abstractKey: String): Plan? {
        return try {
            realm
                .realmPlan()
                .childOf(abstractKey)
                .findFirst()
        } catch (e: NoSuchElementException) {
            null
        }
    }


    override fun getAllProjects(): Flow<List<Plan>> {
        return realm
            .realmPlan()
            .isProject()
            .mapFlow()
    }

    override fun getAllGroups(): Flow<List<Plan>> {
        return realm
            .realmPlan()
            .isGroup()
            .mapFlow()
    }

    override fun getAllTasks(): Flow<List<Plan>> {
        return realm
            .realmPlan()
            .isTask()
            .mapFlow()
    }

    override fun filterPlans(
        text: String,
        caseSensitive: Boolean,
        tags: List<Tag>,
    ): Flow<List<Plan>> {
        return realm
            .realmPlan()
            .textSearch(text, caseSensitive)
            .mapFlow()
    }
    override fun filterPlans(title: String, note: String, tags: List<Tag>): Flow<List<Plan>> {
        TODO("Not yet implemented")
    }


    override suspend fun deletePlan(abstractKey: String, recursive: Boolean) {
        val id = ObjectId(abstractKey)

        realm.write {
            val targetPlan = realmPlan()
                .objectId(id)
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

    override suspend fun updatePlanTitle(primaryKey: Any, newTitle: String) {
        require(primaryKey is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(primaryKey)
                    .findFirst()
            )?.apply {
                when (kind()) {
                    Plan.Kind.Task -> "${TASK_BASE_NAME}_$newTitle"
                    Plan.Kind.Group -> "${GROUP_BASE_NAME}_$newTitle"
                    Plan.Kind.Phase -> "${PHASE_BASE_NAME}_$newTitle"
                    Plan.Kind.Project -> "${PROJECT_BASE_NAME}_$newTitle"
                    else -> throw IllegalStateException("the `kind` of this plan is abnormal")
                }
            }
        }
    }

    override suspend fun updatePlanNote(primaryKey: Any, newNote: String) {
        require(primaryKey is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(primaryKey)
                    .findFirst()
            )?.apply {
                note = newNote
            }
        }
    }

    override suspend fun updatePlanPriority(primaryKey: Any, priority: Priority) {
        require(primaryKey is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(primaryKey)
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

    override suspend fun updatePlanStatus(primaryKey: Any, status: Status) {
        require(primaryKey is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(primaryKey)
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

    override suspend fun updatePlanCategory(primaryKey: Any, newCategory: String) {
        require(primaryKey is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(primaryKey)
                    .findFirst()
            )?.apply {
                tags.removeAll(tags.filter { it.kind() == Tag.Kind.Category })
                val updatedTag = copyAsNewRealmTag(RealmTag.fromTag(Tag.categoryOf(newCategory)))
                tags.add(updatedTag)
            }
        }
    }

    override suspend fun clearPlanTags(primaryKey: Any) {
        require(primaryKey is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(primaryKey)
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

    override suspend fun addTagsToPlan(primaryKey: Any, vararg newTags: String) {
        require(primaryKey is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(primaryKey)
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

    override suspend fun removeTagsFromPlan(primaryKey: Any, vararg tagsToRemove: String) {
        require(primaryKey is ObjectId)
        realm.write {
            findLatest(
                realmPlan()
                    .objectId(primaryKey)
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
