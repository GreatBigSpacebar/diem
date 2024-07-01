package core.diem.lib.entities.plan

internal val PROJECT_TITLE_FORMAT = Regex("^project_[\\w:\\s]{5,25}$")
internal val PHASE_TITLE_FORMAT = Regex("^phase_[\\w:\\s]{5,25}$")
internal val GROUP_TITLE_FORMAT = Regex("^group_[\\w:\\s]{5,25}$")
internal val TASK_TITLE_FORMAT = Regex("^task_[\\w:\\s]{5,25}$")

internal val PROJECT_RESERVED_NAME = Regex("^project_?")
internal val PHASE_RESERVED_NAME = Regex("^phase_?")
internal val GROUP_RESERVED_NAME = Regex("^group_?")
internal val TASK_RESERVED_NAME = Regex("^task_?")

const val PROJECT_BASE_NAME = "project"
const val PHASE_BASE_NAME = "phase"
const val GROUP_BASE_NAME = "group"
const val TASK_BASE_NAME = "task"

internal val ILLEGAL_PLAN_NAME = Regex("^(\\s(.*\\s)?)$")

val PLAN_NAME_LENGTH_RANGE = IntRange(5, 25)
val PLAN_NAME_LENGTH_RANGE_ERROR =
    "The length of the name you choose must be within the range of: (${PLAN_NAME_LENGTH_RANGE.first} , ${PLAN_NAME_LENGTH_RANGE.last})"