package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.PlanRepository

data class UpdatePlanCategory(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any, category: String) {
        repository.updatePlanCategory(key, category)
    }
}
