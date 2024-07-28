package data.diem.lib.plan

import core.diem.lib.entities.plan.GROUP_BASE_NAME
import core.diem.lib.entities.plan.PHASE_BASE_NAME
import core.diem.lib.entities.plan.PROJECT_BASE_NAME
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.TASK_BASE_NAME
import core.diem.lib.entities.plan.ext.isGroup
import core.diem.lib.entities.plan.ext.isProject
import core.diem.lib.entities.plan.ext.isTask
import core.diem.lib.entities.plan.ext.resolveKind
import core.diem.lib.entities.plan.request.PlanResultEntry
import data.diem.lib.querydsl.RealmDslTokens.ANY
import data.diem.lib.querydsl.RealmDslTokens.BeginsWithCI
import data.diem.lib.querydsl.RealmDslTokens.CONTAINS
import data.diem.lib.querydsl.RealmDslTokens.ContainsCI
import data.diem.lib.querydsl.RealmDslTokens.Count
import data.diem.lib.querydsl.RealmDslTokens.EQUAL_TO
import data.diem.lib.querydsl.RealmDslTokens.EqualToCI
import data.diem.lib.querydsl.RealmDslTokens.Links
import data.diem.lib.querydsl.RealmDslTokens.Or
import data.diem.lib.querydsl.backlink
import data.diem.lib.querydsl.copyToRealmDistinct
import data.diem.lib.querydsl.qF
import data.diem.lib.querydsl.queryFormat
import data.diem.lib.querydsl.subQuery
import data.diem.lib.tag.RealmTag
import io.realm.kotlin.MutableRealm
import io.realm.kotlin.TypedRealm
import io.realm.kotlin.UpdatePolicy
import io.realm.kotlin.query.RealmQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.mongodb.kbson.ObjectId


fun TypedRealm.realmPlan() =
    query(RealmPlan::class)

fun RealmQuery<RealmPlan>.mapProjectResults(): Flow<List<PlanResultEntry<Plan.Project>>> {
    return asFlow().map {
        it.list
            .filter { foundPlan ->
                foundPlan.isProject()
            }
            .map { realmPlan ->
                val resultPlan = realmPlan.resolveKind()
                require(resultPlan is Plan.Project)
                PlanResultEntry(realmPlan._id, resultPlan)
            }
    }
}

fun RealmQuery<RealmPlan>.mapGroupResults(): Flow<List<PlanResultEntry<Plan.Group>>> {
    return asFlow().map {
        it.list
            .filter { foundPlan ->
                foundPlan.isGroup()
            }
            .map { realmPlan ->
                val resultPlan = realmPlan.resolveKind()
                require(resultPlan is Plan.Group)
                PlanResultEntry(realmPlan._id, resultPlan)
            }
    }
}

fun RealmQuery<RealmPlan>.mapTaskResults(): Flow<List<PlanResultEntry<Plan.Task>>> {
    return asFlow().map {
        it.list
            .filter { foundPlan ->
                foundPlan.isTask()
            }
            .map { realmPlan ->
                val resultPlan = realmPlan.resolveKind()
                require(resultPlan is Plan.Task)
                PlanResultEntry(realmPlan._id, resultPlan)
            }
    }
}

inline fun <reified T : Plan> RealmQuery<RealmPlan>.mapResults(): Flow<List<PlanResultEntry<T>>> {
    return asFlow().map { it.list.map { realmPlan -> realmPlan.result<T>() } }
}

inline fun <reified T : Plan> RealmPlan.result() = let {
    val resultPlan = it.resolveKind()
    require(resultPlan is T)
    PlanResultEntry(it._id, resultPlan)
}

fun RealmQuery<RealmPlan>.distinctId() =
    distinct(RealmPlan::_id.name)

fun RealmQuery<RealmPlan>.title(title: String, caseSensitive: Boolean = false) =
    query("${RealmPlan::title.name} ${if (caseSensitive) EQUAL_TO else EqualToCI} ${title.qF}")

fun RealmQuery<RealmPlan>.objectId(id: ObjectId): RealmQuery<RealmPlan> =
    query("${RealmTag::_id.name} == ${id.qF}")

fun RealmQuery<RealmPlan>.objectIds(vararg ids: ObjectId): RealmQuery<RealmPlan> =
    query(
        "${RealmTag::_id.name} == $ANY ${
            ids
                .toList()
                .queryFormat()
        }"
    )

fun RealmQuery<RealmPlan>.isProject(): RealmQuery<RealmPlan> =
    query("${RealmPlan::title.name} $BeginsWithCI '${PROJECT_BASE_NAME}_'")

fun RealmQuery<RealmPlan>.isPhase() =
    query("${RealmPlan::title.name} $BeginsWithCI '${PHASE_BASE_NAME}_'")

fun RealmQuery<RealmPlan>.isGroup() =
    query("${RealmPlan::title.name} $BeginsWithCI '${GROUP_BASE_NAME}_'")

fun RealmQuery<RealmPlan>.isTask() =
    query("${RealmPlan::title.name} $BeginsWithCI '${TASK_BASE_NAME}_'")

fun RealmQuery<RealmPlan>.notFoundInAnySubPlanCollection() {
    TODO()
}

fun RealmQuery<RealmPlan>.hasNoBacklinksToRealmPlans() =
    query("$Links.${RealmPlan::class.simpleName}.${RealmPlan::subPlans.name}.$Count == ${0.qF}")

fun RealmQuery<RealmPlan>.textSearch(
    text: String,
    caseSensitive: Boolean = false,
) =
    query("(${RealmPlan::title.name} ${if (caseSensitive) CONTAINS else ContainsCI} ${text.qF}) $Or (${RealmPlan::note.name} ${if (caseSensitive) CONTAINS else ContainsCI} ${text.qF})")

fun RealmQuery<RealmPlan>.parentOf(abstractKey: String): RealmQuery<RealmPlan> {
    val id = ObjectId(hexString = abstractKey)
    return query("${RealmPlan::subPlans.name}.$Count > ${0.qF}")
        .subQuery(RealmPlan::subPlans) {
            "$it.${RealmPlan::_id.name} = ${id.qF}"
        }
}

fun RealmQuery<RealmPlan>.childOf(abstractKey: String): RealmQuery<RealmPlan> {
    return backlink(
        linkingClass = RealmPlan::class,
        linkingProperty = RealmPlan::subPlans,
    ) {
        val id = ObjectId(hexString = abstractKey)
        "${RealmPlan::_id.name} == ${id.qF}"
    }
}

fun MutableRealm.copyAsNewRealmPlan(plan: Plan): RealmPlan {
    val newRealmPlan = RealmPlan.fromPlan(plan)
    return copyToRealmDistinct(newRealmPlan, UpdatePolicy.ERROR, RealmPlan::_id)
}

fun main() {
    println("$Links.${RealmPlan::class.simpleName}.${RealmPlan::subPlans.name}.$Count == ${0.qF}")
}