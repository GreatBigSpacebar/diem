package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.PlanRepository

data class GeneratePlanKey(val repository: PlanRepository) {
    operator fun invoke(): Any {
        return repository.generateKey()
    }
}