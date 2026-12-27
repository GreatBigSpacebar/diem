package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.PlanRepository

data class ConvertPlan(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any, kind: Plan.Kind, dumpChildren: Boolean = false): Any? {
        return repository.convertPlan(key, kind, dumpChildren)
    }
}
