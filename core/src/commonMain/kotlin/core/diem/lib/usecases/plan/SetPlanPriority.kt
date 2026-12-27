package core.diem.lib.usecases.plan

import core.diem.lib.entities.Priority
import core.diem.lib.entities.plan.PlanRepository

data class SetPlanPriority(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any, priority: Priority) {
        repository.setPriority(key, priority)
    }
}