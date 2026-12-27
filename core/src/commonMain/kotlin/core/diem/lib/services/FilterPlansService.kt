package core.diem.lib.services

import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.request.PlanRequest
import core.diem.lib.entities.plan.request.PlanResultEntry
import kotlinx.coroutines.flow.Flow

interface FilterPlansService {
    fun run(request: PlanRequest): Flow<List<PlanResultEntry<Plan>>>
}