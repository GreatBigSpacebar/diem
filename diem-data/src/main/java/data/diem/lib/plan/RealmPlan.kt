package data.diem.lib.plan

import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.ext.isGroupTitle
import core.diem.lib.entities.plan.ext.isPhaseTitle
import core.diem.lib.entities.plan.ext.isProjectTitle
import core.diem.lib.entities.plan.ext.isTaskTitle
import data.diem.lib.tag.RealmTag
import data.diem.lib.tag.RealmTag.Companion.fromTag
import io.realm.kotlin.ext.realmListOf
import io.realm.kotlin.types.RealmList
import io.realm.kotlin.types.RealmObject
import org.mongodb.kbson.ObjectId

class RealmPlan : RealmObject, Plan.GenericPlan(), Plan.SubProject, Plan.SubPhase, Plan.SubGroup {
    var _id: ObjectId = ObjectId()
    override var title: String = ""
    override var note: String = ""
    override var subPlans: RealmList<RealmPlan> = realmListOf()
    override var tags: RealmList<RealmTag> = realmListOf()

    override fun kind(): Plan.Kind {
        return when {
            title.isProjectTitle() -> Plan.Kind.Project
            title.isPhaseTitle() -> Plan.Kind.Phase
            title.isGroupTitle() -> Plan.Kind.Group
            title.isTaskTitle() -> Plan.Kind.Task
            else -> {
                if (subPlans.isEmpty()) Plan.Kind.Task
                else Plan.Kind.Group
            }
        }
    }

    companion object {


        fun fromPlan(plan: Plan): RealmPlan {
            return RealmPlan().apply {
                title = plan.title
                note = plan.note
                if (plan is Plan.GenericPlan)
                    with(subPlans) {
                        plan.subPlans.forEach { sPlan ->
                            if (none { rPlan -> rPlan.title == sPlan.title })
                                add(fromPlan(sPlan))
                        }
                    }
                with(tags) {
                    plan.tags.forEach { sTag ->
                        if (tags.none { rTag ->
                                rTag.tag == sTag.tag
                            }) {
                            add(fromTag(sTag))
                        }
                    }
                }
            }
        }
    }
}

