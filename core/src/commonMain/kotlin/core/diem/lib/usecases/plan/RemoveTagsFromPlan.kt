package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.PlanRepository

data class RemoveTagsFromPlan(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any, vararg tagsToRemove: String) {
        repository.removeTagsFromPlan(key, *tagsToRemove)
    }
}