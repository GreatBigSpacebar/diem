package core.diem.lib.presentation.locus.library.usecases

import core.diem.lib.usecases.plan.DeletePlan
import core.diem.lib.usecases.plan.GetHeadPlans
import core.diem.lib.usecases.plan.GetProjects
import core.diem.lib.usecases.plan.GetTasks
import core.diem.lib.usecases.plan.HighlightPlan
import core.diem.lib.usecases.plan.SetPlanPriority
import core.diem.lib.usecases.plan.SetPlanStatus

data class LibraryUseCases internal constructor(
    val getHeadPlans: GetHeadPlans,
    val getProjects: GetProjects,
    val getTasks: GetTasks,
    val deletePlan: DeletePlan,
    val highlightPlan: HighlightPlan,
    val setPlanStatus: SetPlanStatus,
    val setPlanPriority: SetPlanPriority,
)
