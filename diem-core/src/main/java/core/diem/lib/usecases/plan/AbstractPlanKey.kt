package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.PlanRepository

data class AbstractPlanKey(val repository: PlanRepository){
    operator fun invoke(key:Any): String {
        return repository.abstractKey(key)
    }
}