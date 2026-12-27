/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.entities.plan

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.request.PlanRequest
import core.diem.lib.entities.plan.request.PlanResultEntry
import kotlinx.coroutines.flow.Flow

interface PlanRepository {
    fun generateKey(): Any
    fun restoreKey(abstractKey: String): Any
    fun abstractKey(key: Any): String
    suspend fun createNewPlan(kind: Plan.Kind, title: String): PlanResultEntry<Plan>

    suspend fun getPrimaryKeyOfPlan(abstractKey: String): Any?
    suspend fun getPlanByPrimaryKey(key: Any): PlanResultEntry<Plan>?
    fun watchPlanByPrimaryKey(key: Any): Flow<PlanResultEntry<Plan>?>
    suspend fun getPlansByPrimaryKey(vararg keys: Any): Flow<List<PlanResultEntry<Plan>>>
    suspend fun getBreadcrumbTrailOf(key: Any): BreadcrumbTrail
    fun getAllPlans(): Flow<List<PlanResultEntry<Plan>>>

    /**
     * @return a list of all plans which have no higher plan that they are a
     *    part of. (this can be a full plan, a tasklist that's not part of a
     *    plan, a task that is not part of any other plan)
     */
    fun getAllHeadPlans(): Flow<List<PlanResultEntry<Plan>>>
    suspend fun getParentOfPlan(abstractKey: String): PlanResultEntry<Plan>?
    suspend fun getChildrenOfPlan(abstractKey: String): PlanResultEntry<Plan>?
    fun getAllProjects(): Flow<List<PlanResultEntry<Plan>>>
    fun getAllGroups(): Flow<List<PlanResultEntry<Plan>>>
    fun getAllTasks(): Flow<List<PlanResultEntry<Plan>>>
    fun searchTasks(search: String): Flow<List<PlanResultEntry<Plan>>>
    fun searchPlans(search: String): Flow<List<PlanResultEntry<Plan>>>
    suspend fun filterPlans(
        request: PlanRequest,
    ): Flow<List<PlanResultEntry<Plan>>>

    suspend fun convertPlan(key: Any, kind: Plan.Kind, dumpChildren: Boolean): Any?
    suspend fun deletePlan(key: Any, recursive: Boolean)
    suspend fun highlightPlan(key: Any)
    suspend fun removeHighlight(key: Any)
    suspend fun setStatus(key: Any, status: Status)
    suspend fun setPriority(key: Any, priority: Priority)
    suspend fun updatePlanTitle(key: Any, newTitle: String)
    suspend fun updatePlanNote(key: Any, newNote: String)
    suspend fun updatePlanPriority(key: Any, priority: Priority)
    suspend fun updatePlanStatus(key: Any, status: Status)
    suspend fun updatePlanCategory(key: Any, newCategory: String)
    suspend fun clearPlanTags(key: Any)
    suspend fun addTagsToPlan(key: Any, vararg newTags: String)
    suspend fun removeTagsFromPlan(key: Any, vararg tagsToRemove: String)

}