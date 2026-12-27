package core.diem.lib.entities.plan.ext

import core.diem.lib.entities.plan.GROUP_BASE_NAME
import core.diem.lib.entities.plan.GROUP_RESERVED_NAME
import core.diem.lib.entities.plan.ILLEGAL_PLAN_NAME
import core.diem.lib.entities.plan.PHASE_BASE_NAME
import core.diem.lib.entities.plan.PHASE_RESERVED_NAME
import core.diem.lib.entities.plan.PROJECT_BASE_NAME
import core.diem.lib.entities.plan.PROJECT_RESERVED_NAME
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.Plan.Companion.RESERVED_NAMES
import core.diem.lib.entities.plan.Plan.Companion.RESERVED_TITLE_FORMATS
import core.diem.lib.entities.plan.Plan.SubGroup
import core.diem.lib.entities.plan.TASK_BASE_NAME
import core.diem.lib.entities.plan.TASK_RESERVED_NAME
import core.diem.lib.entities.tag.ext.resolveKind

// -- Common Plan to Special Plan conversion
fun Plan.asProject(): Plan.Project {
    require(kind() == Plan.Kind.Project) { "the plan `$title` is not of the special kind: Project" }
    return Plan.Project(
        projectName = title.asProjectName(),
        note = note,
        tags = tags.map { it.resolveKind() },
        phases = if (this is Plan.GenericPlan) subPlans.map { it as Plan.SubProject }
        else emptyList()
    )
}

fun Plan.asPhase(): Plan.Phase {
    require(kind() == Plan.Kind.Phase) { "the plan `$title` is not of the special kind: Phase" }
    return Plan.Phase(
        phaseName = title.asPhaseName(),
        note = note,
        subPlans = if (this is Plan.GenericPlan) subPlans.map { it as Plan.SubPhase }
        else emptyList()
    )
}

fun Plan.asGroup(): Plan.Group {
    require(kind() == Plan.Kind.Group) { "the plan `$title` is not of the special kind: Group" }
    return Plan.Group(groupName = title.asGroupName(),
        note = note,
        tags = tags.map { it.resolveKind() },
        subPlans = if (this is Plan.GenericPlan) subPlans.map { it as SubGroup }
        else emptyList())
}

fun Plan.asTask(): Plan.Task {
    require(kind() == Plan.Kind.Task) { "the plan `$title` is not of the special kind: Task" }
    return Plan.Task(taskName = this.title.asTaskName(),
        note = this.note,
        tags = tags.map { it.resolveKind() })
}

// -- Special Plan to Common Plan conversion
@Suppress("unused")
fun Plan.asGenericPlan(): Plan.GenericPlan {
    return Plan.PlanInstance(
        title = title,
        note = note,
        tags = tags.map { it.resolveKind() },
        subPlans = if (this is Plan.GenericPlan) this.subPlans
        else emptyList()
    )
}

// -- Name Conformity - Conformation
@Suppress("unused")
fun String.isLegalSimpleTitle(): Boolean =
    RESERVED_TITLE_FORMATS.none { matches(it) }
            && RESERVED_NAMES.none { matches(it) }
            && !matches(ILLEGAL_PLAN_NAME)

fun String.isProjectTitle(): Boolean = matches(PROJECT_RESERVED_NAME)
fun String.isPhaseTitle(): Boolean = matches(PHASE_RESERVED_NAME)
fun String.isGroupTitle(): Boolean = matches(GROUP_RESERVED_NAME)
fun String.isTaskTitle(): Boolean = matches(TASK_RESERVED_NAME)

// -- Name Conformity - Translation
private fun String.asProjectName(): String {
    require(isProjectTitle())
    return removePrefix("${PROJECT_BASE_NAME}_")
}

private fun String.asPhaseName(): String {
    require(isPhaseTitle())
    return removePrefix("${PHASE_BASE_NAME}_")
}

private fun String.asGroupName(): String {
    require(isGroupTitle())
    return removePrefix("${GROUP_BASE_NAME}_")
}

private fun String.asTaskName(): String {
    require(isTaskTitle())
    return removePrefix("${TASK_BASE_NAME}_")
}

// -- Plan Kind Resolution
fun Plan.resolveKind(): Plan {
    return when (kind()) {
        Plan.Kind.Project -> asProject()
        Plan.Kind.Phase -> asPhase()
        Plan.Kind.Group -> asGroup()
        Plan.Kind.Task -> asTask()
        else -> (this as Plan.GenericPlan)
    }
}
