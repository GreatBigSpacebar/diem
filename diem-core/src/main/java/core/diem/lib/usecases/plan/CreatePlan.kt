package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.plan.request.PlanResultEntry

data class CreatePlan(val repository: PlanRepository) {
    suspend operator fun invoke(kind: Plan.Kind, title: String): PlanResultEntry<Plan> {
        return repository.createNewPlan(kind, title)
    }
}