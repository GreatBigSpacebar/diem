package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.plan.request.PlanResultEntry
import kotlinx.coroutines.flow.Flow

data class WatchPlanByKey(val repository: PlanRepository) {
     operator fun invoke(key: Any): Flow<PlanResultEntry<Plan>?> {
        return repository.watchPlanByPrimaryKey(key)
    }
}