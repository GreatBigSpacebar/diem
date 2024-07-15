package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.PlanRepository

data class RemoveHighlight(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any) {
        repository.removeHighlight(key)
    }
}