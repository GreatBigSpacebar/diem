package core.diem.lib.presentation.locus.taskpool.usecases

import core.diem.lib.usecases.plan.AbstractPlanKey
import core.diem.lib.usecases.plan.CreatePlan
import core.diem.lib.usecases.plan.DeletePlan
import core.diem.lib.usecases.plan.GetTasks
import core.diem.lib.usecases.plan.HighlightPlan
import core.diem.lib.usecases.plan.RemoveHighlight
import core.diem.lib.usecases.plan.SearchTasks
import core.diem.lib.usecases.plan.SetPlanPriority
import core.diem.lib.usecases.plan.SetPlanStatus

data class TaskPoolUseCases(
    val getTasks: GetTasks,
    val searchTasks: SearchTasks,
    val createPlan: CreatePlan,
    val highlightPlan: HighlightPlan,
    val removeHighlight: RemoveHighlight,
    val deletePlan: DeletePlan,
    val setPlanStatus: SetPlanStatus,
    val setPlanPriority: SetPlanPriority,
    val abstractPlanKey: AbstractPlanKey,
)
