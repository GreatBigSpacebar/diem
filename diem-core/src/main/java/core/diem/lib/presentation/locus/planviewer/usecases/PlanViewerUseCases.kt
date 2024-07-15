package core.diem.lib.presentation.locus.planviewer.usecases

import core.diem.lib.usecases.plan.AbstractPlanKey
import core.diem.lib.usecases.plan.CreatePlan
import core.diem.lib.usecases.plan.DeletePlan
import core.diem.lib.usecases.plan.GeneratePlanKey
import core.diem.lib.usecases.plan.GetPlanByKey
import core.diem.lib.usecases.plan.HighlightPlan
import core.diem.lib.usecases.plan.RemoveHighlight
import core.diem.lib.usecases.plan.RestorePlanKey
import core.diem.lib.usecases.plan.SetPlanPriority
import core.diem.lib.usecases.plan.SetPlanStatus
import core.diem.lib.usecases.plan.UpdatePlanNote
import core.diem.lib.usecases.plan.UpdatePlanTitle
import core.diem.lib.usecases.plan.WatchPlanByKey

data class PlanViewerUseCases internal constructor(
    val createPlan: CreatePlan,
    val getPlanByKey: GetPlanByKey,
    val watchPlanByKey: WatchPlanByKey,
    val updatePlanTitle: UpdatePlanTitle,
    val updatePlanNote: UpdatePlanNote,
    val setPlanStatus: SetPlanStatus,
    val setPlanPriority: SetPlanPriority,
    val highlightPlan: HighlightPlan,
    val removeHighlight: RemoveHighlight,
    val deletePlan: DeletePlan,
    val generatePlanKey: GeneratePlanKey,
    val restorePlanKey: RestorePlanKey,
    val abstractPlanKey: AbstractPlanKey
)
