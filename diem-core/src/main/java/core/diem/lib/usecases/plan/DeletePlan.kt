package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.PlanRepository

data class DeletePlan(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any, recursive: Boolean) {
        repository.deletePlan(key, recursive)
    }
}

