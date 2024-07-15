package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.plan.request.PlanResultEntry
import kotlinx.coroutines.flow.Flow

data class GetPlanByKey(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any): PlanResultEntry<Plan>? {
        return repository.getPlanByPrimaryKey(key)
    }


    suspend operator fun invoke(vararg keys: Any): Flow<List<PlanResultEntry<Plan>>> {
        return repository.getPlansByPrimaryKey(keys)
    }
}

