package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.PlanRepository

data class AddTagsToPlan(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any, vararg tagsToAdd: String) {
        repository.addTagsToPlan(key, *tagsToAdd)
    }
}