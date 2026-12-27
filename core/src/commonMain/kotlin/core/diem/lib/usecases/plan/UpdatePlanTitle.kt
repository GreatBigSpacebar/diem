package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.PlanRepository

data class UpdatePlanTitle(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any, title: String) {
        repository.updatePlanTitle(key, title)
    }
}