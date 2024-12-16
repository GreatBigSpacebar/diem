/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.entities.plan.dsl

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.Plan.Group
import core.diem.lib.entities.plan.Plan.Phase
import core.diem.lib.entities.plan.Plan.Project
import core.diem.lib.entities.plan.Plan.Task
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.ext.asTag

typealias NewPlan = PlanBuilder


object PlanBuilder {

    fun project(builder: ProjectBuilder.() -> Unit = {}): Project =
        ProjectBuilderInstance()
            .apply(builder).build()

    fun group(builder: GroupBuilder.() -> Unit = {}): Group =
        GroupBuilderInstance()
            .apply(builder).build()

    fun task(builder: TaskBuilder.() -> Unit = {}): Task =
        TaskBuilderInstance()
            .apply(builder).build()
}

interface ProjectBuilder {

    fun phase(builder: PhaseBuilder.() -> Unit = {})
    fun tag(tag: Tag)
    fun tags(vararg tags: Tag)
    fun name(name: String)
    fun note(note: String)
    fun priority(priority: Priority)
    fun status(status: Status)
    fun category(category: Tag.Category)
    fun highlight()
    fun clearCategory()
    fun build(): Project

    companion object
}

private class ProjectBuilderInstance : ProjectBuilder {
    private var name: String = ""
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

    override fun phase(builder: PhaseBuilder.() -> Unit) {
        phases.add(
            PhaseBuilderInstance()
                .apply(builder).build()
        )
    }

    override fun priority(priority: Priority) {
        tags.removeAll { it.kind() == Tag.Kind.Priority }
        tags.add(priority.asTag())
    }

    override fun status(status: Status) {
        tags.removeAll { it.kind() == Tag.Kind.Status }
        tags.add(status.asTag())
    }

    override fun category(category: Tag.Category) {
        tags.removeAll { it.kind() == Tag.Kind.Category }
        tags.add(category)
    }

    override fun highlight() {
        if (tags.none { it.kind() == Tag.Kind.Highlight })
            tags.add(Tag.HighlightTag)
    }

    override fun clearCategory() {
        tags.removeAll { it.kind() == Tag.Kind.Category }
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
    fun group(builder: GroupBuilder.() -> Unit = {})
    fun task(builder: TaskBuilder.() -> Unit = {})
    fun build(): Phase

}

private class PhaseBuilderInstance : PhaseBuilder {
    private var name: String = ""
    private var note: String = ""
    private var subPlans: MutableList<Plan.SubPhase> = mutableListOf()

    override fun name(name: String) {
        this.name = name
    }

    override fun note(note: String) {
        this.note = note
    }

    override fun group(
        builder: GroupBuilder.() -> Unit
    ) {
        subPlans.add(
            GroupBuilderInstance()
                .apply(builder).build()
        )
    }

    override fun task(
        builder: TaskBuilder.() -> Unit
    ) {
        subPlans.add(
            TaskBuilderInstance()
                .apply(builder).build()
        )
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
    fun task(builder: TaskBuilder.() -> Unit = {})
    fun priority(priority: Priority)
    fun status(status: Status)
    fun category(category: Tag.Category)
    fun highlight()
    fun clearCategory()
    fun group(builder: GroupBuilder.() -> Unit = {})
    fun build(): Group
}

private class GroupBuilderInstance : GroupBuilder {
    private var name: String = ""
    private var note: String = ""
    private var tags: MutableList<Tag> = mutableListOf()
    private var subPlans: MutableList<Plan.SubGroup> = mutableListOf()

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

    override fun priority(priority: Priority) {
        tags.removeAll { it.kind() == Tag.Kind.Priority }
        tags.add(priority.asTag())
    }

    override fun status(status: Status) {
        tags.removeAll { it.kind() == Tag.Kind.Status }
        tags.add(status.asTag())
    }

    override fun category(category: Tag.Category) {
        tags.removeAll { it.kind() == Tag.Kind.Category }
        tags.add(category)
    }

    override fun highlight() {
        if (tags.none { it.kind() == Tag.Kind.Highlight })
            tags.add(Tag.HighlightTag)
    }

    override fun clearCategory() {
        tags.removeAll { it.kind() == Tag.Kind.Category }
    }

    override fun tags(vararg tags: Tag) {
        with(this.tags) {
            tags.forEach {

                add(it)
            }
        }
    }

    override fun task(
        builder: TaskBuilder.() -> Unit
    ) {
        subPlans.add(
            TaskBuilderInstance()
                .apply(builder).build()
        )
    }

    override fun group(
        builder: GroupBuilder.() -> Unit
    ) {
        subPlans.add(
            GroupBuilderInstance()
                .apply(builder).build()
        )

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
    fun priority(priority: Priority)
    fun status(status: Status)
    fun category(category: Tag.Category)
    fun highlight()
    fun clearCategory()
    fun tag(tag: Tag)
    fun tags(vararg tags: Tag)
    fun build(): Task
}

private class TaskBuilderInstance : TaskBuilder {
    private var name: String = ""
    private var note: String = ""
    private var tags: MutableList<Tag> = mutableListOf()

    override fun name(name: String) {
        this.name = name
    }

    override fun note(note: String) {
        this.note = note
    }

    override fun priority(priority: Priority) {
        tags.removeAll { it.kind() == Tag.Kind.Priority }
        tags.add(priority.asTag())
    }

    override fun status(status: Status) {
        tags.removeAll { it.kind() == Tag.Kind.Status }
        tags.add(status.asTag())
    }

    override fun category(category: Tag.Category) {
        tags.removeAll { it.kind() == Tag.Kind.Category }
        tags.add(category)
    }

    override fun highlight() {
        if (tags.none { it.kind() == Tag.Kind.Highlight })
            tags.add(Tag.HighlightTag)
    }

    override fun clearCategory() {
        tags.removeAll { it.kind() == Tag.Kind.Category }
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
