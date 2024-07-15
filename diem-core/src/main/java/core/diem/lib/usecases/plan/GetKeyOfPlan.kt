package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.plan.request.PlanResultEntry

data class GetKeyOfPlan(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any): PlanResultEntry<Plan>? {
        return repository.getPlanByPrimaryKey(key)
    }
}