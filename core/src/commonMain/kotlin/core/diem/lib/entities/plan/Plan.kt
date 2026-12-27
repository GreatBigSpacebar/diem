/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.entities.plan

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan.Task
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.ext.asCategoryTag
import core.diem.lib.entities.tag.ext.asPriorityTag
import core.diem.lib.entities.tag.ext.asStatusTag


/**
 * generally speaking, a plan identifies a collection of work to be done.
 *
 * there are various types of plan, limited to 3 levels: Project, TaskList
 * and Task
 *
 * [Task] identifies the smallest independent unit of work. (something that
 * can be done independently of something else or in other words at its oen
 * time). [Task] is the only plan that defines real action. All other types
 * of [Plan] exist to define order
 *
 * @constructor Create empty Plan
 */
sealed interface Plan {

    val title: String
    val note: String
    val tags: Collection<Tag>
    fun kind(): Kind = Kind.Generic


    enum class Kind {
        Generic,
        Task,
        Group,
        Phase,
        Project;

        companion object {

            fun conversionOptions(kind: Kind): List<Kind> {
                return selectable_kinds.filter {
                    it != kind
                }
            }

            val selectable_kinds = setOf(
                Task, Group, Phase, Project
            )

            fun ofOrdinal(ordinal: Int): Kind {
                return entries.first { it.ordinal == ordinal }
            }
        }
    }

    abstract class GenericPlan : Plan {
        abstract val subPlans: Collection<Plan>
    }

    data class PlanInstance(
        override val title: String,
        override val note: String,
        override val tags: Collection<Tag>,
        override val subPlans: Collection<Plan>,
    ) : GenericPlan()

    interface SubProject : Plan
    interface SubPhase : Plan
    interface SubGroup : Plan

    data class Project(
        val projectName: String,
        override var note: String = "",
        override val tags: List<Tag> = emptyList(),
        val phases: List<SubProject> = emptyList(),
    ) : Plan {

        override val title: String
            get() = "${PROJECT_BASE_NAME}_$projectName"

        override fun kind(): Kind = Kind.Project
    }

    data class Phase(
        val phaseName: String,
        override val note: String,
        override val subPlans: List<SubPhase>,
    ) : GenericPlan(), SubProject {

        override val tags: List<Tag> = emptyList()
        override val title: String
            get() = "${PHASE_BASE_NAME}_$phaseName"

        override fun kind(): Kind = Kind.Phase
    }

    data class Group(
        val groupName: String,
        override val note: String = "",
        override val tags: List<Tag> = emptyList(),
        override val subPlans: List<SubGroup> = emptyList(),
    ) : GenericPlan(), SubGroup, SubPhase {

        override val title: String
            get() = "${GROUP_BASE_NAME}_$groupName"

        override fun kind(): Kind = Kind.Group
    }

    data class Task(
        val taskName: String,
        override val note: String = "",
        override val tags: List<Tag> = mutableListOf(),
    ) : Plan, SubGroup, SubPhase {

        override val title: String
            get() = "${TASK_BASE_NAME}_$taskName"

        override fun kind(): Kind = Kind.Task
    }

    companion object {
        val Plan.simpleTitle: String
            get() {
                val index = title.indexOf("_")
                return try {
                    require(index >= 0 && index < title.length)
                    title.substring(index + 1)
                } catch (e: Exception) {
                    title
                }
            }
        val RESERVED_NAMES = setOf(
            PROJECT_RESERVED_NAME,
            PHASE_RESERVED_NAME,
            GROUP_RESERVED_NAME,
            TASK_RESERVED_NAME,
        )
        val RESERVED_TITLE_FORMATS = setOf(
            PROJECT_TITLE_FORMAT,
            PHASE_TITLE_FORMAT,
            GROUP_TITLE_FORMAT,
            TASK_TITLE_FORMAT,
        )
    }
}

val Plan.category: Tag.Category?
    get() = try {
        tags
            .first { it.kind() == Tag.Kind.Category }
            .asCategoryTag()
    } catch (e: NoSuchElementException) {
        null
    }
val Plan.status: Status
    get() = try {
        tags
            .first { it.kind() == Tag.Kind.Status }
            .asStatusTag().status
    } catch (e: NoSuchElementException) {
        Status.Unassigned
    }
val Plan.priority: Priority
    get() = try {
        tags
            .first { it.kind() == Tag.Kind.Priority }
            .asPriorityTag().priority
    } catch (e: NoSuchElementException) {
        Priority.Unassigned
    }
val Plan.isHighlighted: Boolean
    get() =
        tags.any { it.kind() == Tag.Kind.Highlight }

val Plan.isComplete: Boolean
    get() = status == Status.Complete
val Plan.genericTags: List<Tag>
    get() = tags.filter { it.kind() == Tag.Kind.Generic }