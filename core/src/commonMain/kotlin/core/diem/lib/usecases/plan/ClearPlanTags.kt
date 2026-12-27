package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.PlanRepository

data class ClearPlanTags(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any) {
        repository.clearPlanTags(key)
    }
}