package core.diem.lib.usecases.plan

import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.PlanRepository

data class SetPlanStatus(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any, status: Status) {
        repository.setStatus(key, status)
    }
}