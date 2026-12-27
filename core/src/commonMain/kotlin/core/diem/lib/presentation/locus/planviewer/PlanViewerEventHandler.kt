package core.diem.lib.presentation.locus.planviewer

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan

fun interface PlanViewerEventHandler {

    fun onEvent(event: PlanViewerEvent)
}

sealed class PlanViewerEvent(val message: String) {


    data object LoadPlan : PlanViewerEvent("loading...")
    data object HighlightPlan : PlanViewerEvent("highlight on")
    data object RemoveHighlight : PlanViewerEvent("highlight off")
    data object ClearTags : PlanViewerEvent("tags cleared")
    data class ConvertPlan(val kind: Plan.Kind) :
        PlanViewerEvent("converting plan to kind '${kind.name}'")

    data class CreatePlan(val kind: Plan.Kind, val title: String) :
        PlanViewerEvent("create new plan '$title'")

    data class DeletePlan(val recursive: Boolean) :
        PlanViewerEvent("deleting${if (recursive) " with subplans" else ""}...")

    data class AddTag(val tag: String) : PlanViewerEvent("add tag '$tag'")
    data class RemoveTag(val tag: String) : PlanViewerEvent("remove tag '$tag'")
    data class SetTitle(val title: String) : PlanViewerEvent("set title to '$title'")
    data class SetNote(val note: String) : PlanViewerEvent("set note to '$note'")
    data class SetPriority(val priority: Priority) :
        PlanViewerEvent("set priority to '${priority.name}'")

    data class SetStatus(val status: Status) : PlanViewerEvent("set status to '${status.name}'")
    data class SetCategory(val category: String) : PlanViewerEvent("set category to '$category'")

}