package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.BreadcrumbTrail
import core.diem.lib.entities.plan.PlanRepository

data class GetBreadcrumbTrailOf(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any): BreadcrumbTrail {
        return repository.getBreadcrumbTrailOf(key)
    }
}