package core.diem.lib.entities.plan.dsl

import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.Plan.Group
import core.diem.lib.entities.plan.Plan.Phase
import core.diem.lib.entities.plan.Plan.Project
import core.diem.lib.entities.plan.Plan.Task
import core.diem.lib.tag.Tag
import core.diem.lib.entities.plan.PLAN_NAME_LENGTH_RANGE
import core.diem.lib.entities.plan.PLAN_NAME_LENGTH_RANGE_ERROR

typealias NewPlan = PlanBuilder


object PlanBuilder {

    fun project(name: String, builder: ProjectBuilder.() -> Unit = {}): Project =
        ProjectBuilderInstance(name)
            .apply(builder).build()

    fun group(name: String, builder: GroupBuilder.() -> Unit = {}): Group =
        GroupBuilderInstance(name)
            .apply(builder).build()

    fun task(name: String, builder: TaskBuilder.() -> Unit = {}): Task =
        TaskBuilderInstance(name)
            .apply(builder).build()
}

interface ProjectBuilder {

    fun phase(name: String, builder: PhaseBuilder.() -> Unit = {})
    fun tag(tag: Tag)
    fun tags(vararg tags: Tag)
    fun name(name: String)
    fun note(note: String)
    fun build(): Project

    companion object
}

private class ProjectBuilderInstance(
    private var name: String,
) : ProjectBuilder {
    init {
        require(name.length in PLAN_NAME_LENGTH_RANGE) { PLAN_NAME_LENGTH_RANGE_ERROR }
    }

    private var note: String = ""
    private var phases: MutableList<Phase> = mutableListOf()
    private var tags: MutableList<Tag> = mutableListOf()

    override fun name(name: String) {
        this.name = name
    }

    override fun note(note: String) {
        this.note = note
    }

    override fun tag(tag: Tag) {
        tags.add(tag)
    }

    override fun tags(vararg tags: Tag) {
        this.tags.addAll(tags)
    }

    override fun phase(name: String, builder: PhaseBuilder.() -> Unit) {
        phases.add(
            PhaseBuilderInstance(name)
                .apply(builder).build())
    }

    override fun build(): Project {
        return Project(
            projectName = name,
            note = note,
            phases = phases,
            tags = tags,
        )
    }
}



interface PhaseBuilder {
    fun name(name: String)
    fun note(note: String)
    fun group(name: String, builder: GroupBuilder.() -> Unit = {})
    fun task(name: String, builder: TaskBuilder.() -> Unit = {})
    fun build(): Phase

}

private class PhaseBuilderInstance(
    private var name: String,
) : PhaseBuilder {
    private var note: String = ""
    private var subPlans: MutableList<Plan.SubPhase> = mutableListOf()

    override fun name(name: String) {
        this.name = name
    }

    override fun note(note: String) {
        this.note = note
    }

    override fun group(
        name: String, builder: GroupBuilder.() -> Unit
    ) {
        subPlans.add(
            GroupBuilderInstance(name)
                .apply(builder).build())
    }

    override fun task(
        name: String, builder: TaskBuilder.() -> Unit
    ) {
        subPlans.add(
            TaskBuilderInstance(name)
                .apply(builder).build())
    }

    override fun build(): Phase {
        return Phase(
            phaseName = name,
            note = note,
            subPlans = subPlans,
        )
    }
}

interface GroupBuilder {

    fun name(name: String)
    fun note(note: String)
    fun tag(tag: Tag)
    fun tags(vararg tags: Tag)
    fun task(name: String, builder: TaskBuilder.() -> Unit = {})
    fun group(name: String, builder: GroupBuilder.() -> Unit = {})
    fun build(): Group
}

private class GroupBuilderInstance(
    private var name: String,
) : GroupBuilder {
    private var note: String = ""

    private var tags: MutableList<Tag> = mutableListOf()
    private var subPlans: MutableList<Plan.SubGroup> = mutableListOf()
//        get() = field.distinctBy {
//            it.title
//        }.toMutableList()

    override fun name(name: String) {
        this.name = name
    }

    override fun note(note: String) {
        this.note = note
    }

    override fun tag(tag: Tag) {
        with(this.tags) {
            add(tag)
        }
    }

    override fun tags(vararg tags: Tag) {
        with(this.tags) {
            tags.forEach {

                add(it)
            }
        }
    }

    override fun task(
        name: String, builder: TaskBuilder.() -> Unit
    ) {
        subPlans.add(
            TaskBuilderInstance(name)
                .apply(builder).build())
    }

    override fun group(
        name: String, builder: GroupBuilder.() -> Unit
    ) {
        subPlans.add(
            GroupBuilderInstance(name)
                .apply(builder).build())

    }

    override fun build(): Group {
        return Group(
            groupName = name,
            note = note,
            tags = tags,
            subPlans = subPlans,
        )
    }
}


interface TaskBuilder {
    fun name(name: String)
    fun note(note: String)
    fun tag(tag: Tag)
    fun tags(vararg tags: Tag)
    fun build(): Task
}

private class TaskBuilderInstance(
    private var name: String,
) : TaskBuilder {
    private var note: String = ""
    private var tags: MutableList<Tag> = mutableListOf()

    override fun name(name: String) {
        this.name = name
    }

    override fun note(note: String) {
        this.note = note
    }

    override fun tag(tag: Tag) {
        with(this.tags) {
            add(tag)
        }
    }

    override fun tags(vararg tags: Tag) {
        tags.forEach {
            this.tags.add(it)
        }
    }

    override fun build(): Task {
        return Task(
            taskName = name, note = note, tags = tags
        )
    }
}
