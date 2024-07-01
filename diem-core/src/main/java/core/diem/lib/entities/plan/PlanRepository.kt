package core.diem.lib.entities.plan

import core.diem.lib.plan.Plan
import core.diem.lib.tag.Tag
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import kotlinx.coroutines.flow.Flow

interface PlanRepository {

    suspend fun getPrimaryKeyOfPlan(abstractKey: String): Any?
    suspend fun getPlanByPrimaryKey(key: Any): Plan?
    suspend fun getBreadcrumbTrailOf(key: Any): Any
    fun getAllPlans(): Flow<List<Plan>>

    /**
     * @return a list of all plans which have no higher plan that they are a part of. (this can be a full plan, a tasklist that's not part of a plan, a task that is not part of any other plan)
     */
    fun getAllHeadPlans(): Flow<List<Plan>>
    suspend fun getParentOfPlan(abstractKey: String): Plan?
    suspend fun getChildrenOfPlan(abstractKey: String): Plan?
    fun getAllProjects(): Flow<List<Plan>>
    fun getAllGroups(): Flow<List<Plan>>
    fun getAllTasks(): Flow<List<Plan>>
    fun filterPlans(text: String,caseSensitive:Boolean, tags: List<Tag>): Flow<List<Plan>>
    fun filterPlans(title: String, note: String, tags: List<Tag>): Flow<List<Plan>>
    suspend fun deletePlan(abstractKey: String, recursive: Boolean)
    suspend fun updatePlanTitle(primaryKey: Any, newTitle: String)
    suspend fun updatePlanNote(primaryKey: Any, newNote: String)
    suspend fun updatePlanPriority(primaryKey: Any, priority: Priority)
    suspend fun updatePlanStatus(primaryKey: Any, status: Status)
    suspend fun updatePlanCategory(primaryKey: Any, newCategory: String)
    suspend fun clearPlanTags(primaryKey: Any)
    suspend fun addTagsToPlan(primaryKey: Any, vararg newTags: String)
    suspend fun removeTagsFromPlan(primaryKey: Any, vararg tagsToRemove: String)

}