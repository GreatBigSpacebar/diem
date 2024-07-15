package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.PlanRepository

data class RestorePlanKey(val repository: PlanRepository) {
    operator fun invoke(abstractKey: String): Any {
        return repository.restoreKey(abstractKey)
    }
}

