package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.plan.request.PlanResultEntry
import kotlinx.coroutines.flow.Flow

data class GetHeadPlans(val repository: PlanRepository) {
    operator fun invoke(): Flow<List<PlanResultEntry<Plan>>> {
        return repository.getAllHeadPlans()
    }
}