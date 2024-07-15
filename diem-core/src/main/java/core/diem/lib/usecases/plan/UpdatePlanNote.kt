package core.diem.lib.usecases.plan

import core.diem.lib.entities.plan.PlanRepository

data class UpdatePlanNote(val repository: PlanRepository) {
    suspend operator fun invoke(key: Any, newNote: String) {
        repository.updatePlanNote(key, newNote)
    }
}

