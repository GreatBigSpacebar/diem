package data.diem.lib.tag

import core.diem.lib.entities.tag.CATEGORY_TAG_BASE_NAME
import core.diem.lib.entities.tag.HIGHLIGHT_TAG_BASE_NAME
import core.diem.lib.entities.tag.PRIORITY_TAG_BASE_NAME
import core.diem.lib.entities.tag.STATUS_TAG_BASE_NAME
import core.diem.lib.tag.Tag
import data.diem.lib.querydsl.RealmDslTokens.BeginsWithCI
import data.diem.lib.querydsl.RealmDslTokens.Count
import data.diem.lib.querydsl.RealmDslTokens.Links
import data.diem.lib.querydsl.RealmDslTokens.NONE
import data.diem.lib.querydsl.backlink
import data.diem.lib.querydsl.copyToRealmDistinct
import data.diem.lib.querydsl.qF
import data.diem.lib.querydsl.queryFormat
import data.diem.lib.querydsl.serializeCollection
import data.diem.lib.querydsl.subQuery
import io.realm.kotlin.MutableRealm
import io.realm.kotlin.TypedRealm
import io.realm.kotlin.UpdatePolicy
import io.realm.kotlin.query.RealmQuery
import org.mongodb.kbson.ObjectId

fun RealmQuery<RealmTag>.dslFun() {}
fun RealmQuery<RealmTag>.objectId(id: ObjectId): RealmQuery<RealmTag> {
    return query("${RealmTag::_id.name} == ${id.qF}")
}

fun TypedRealm.realmTag(): RealmQuery<RealmTag> {
    return query(RealmTag::class)
}

fun RealmQuery<RealmTag>.hasSubTags(vararg tags: String): RealmQuery<RealmTag> {
    return subQuery(RealmTag::subTags) { item ->
        "$item.${RealmTag::tag.name} == ANY ${
            tags.joinToString(separator = ", ", prefix = "{", postfix = "}") { "'$it'" }
        }"
    }
}

fun RealmQuery<RealmTag>.parentOf(tag: String): RealmQuery<RealmTag> {
    return query("${RealmTag::subTags.name}.$Count > ${0.qF}")
        .subQuery(RealmTag::subTags) {
            "$it.${RealmTag::tag.name} = ${tag.qF} "
        }
}

fun RealmQuery<RealmTag>.childOf(tag: String): RealmQuery<RealmTag> {
    return backlink(
        linkingClass = RealmTag::class,
        linkingProperty = RealmTag::subTags,
        predicate = {
            "${RealmTag::tag.name} == ${queryFormat(tag)}"
        },
    )
}

fun RealmQuery<RealmTag>.hasParentTags(vararg tags: String): RealmQuery<RealmTag> {
    return subQuery(RealmTag::subTags) { item ->
        "$item.${RealmTag::tag.name} == ANY ${
            tags.joinToString(separator = ", ", prefix = "{", postfix = "}") { "'$it'" }
        }"
    }
}

fun RealmQuery<RealmTag>.matches(vararg tags: String): RealmQuery<RealmTag> {
    return query(
        "${RealmTag::tag.name} $BeginsWithCI ANY ${
            tags.joinToString(separator = ", ", prefix = "{", postfix = "}") { "'$it'" }
        }")
}

fun RealmQuery<RealmTag>.isGeneric(): RealmQuery<RealmTag> {
    return query(
        "${RealmTag::tag.name} $BeginsWithCI $NONE ${
            setOf(
                HIGHLIGHT_TAG_BASE_NAME,
                CATEGORY_TAG_BASE_NAME,
                PRIORITY_TAG_BASE_NAME,
                STATUS_TAG_BASE_NAME,
            ).serializeCollection()
        }"
    )
}

fun RealmQuery<RealmTag>.isHighlight(): RealmQuery<RealmTag> =
    query("${RealmTag::tag.name} $BeginsWithCI ${HIGHLIGHT_TAG_BASE_NAME.qF}")

fun RealmQuery<RealmTag>.isCategory(): RealmQuery<RealmTag> =
    query("${RealmTag::tag.name} $BeginsWithCI ${CATEGORY_TAG_BASE_NAME.qF}")

fun RealmQuery<RealmTag>.isPriority(): RealmQuery<RealmTag> =
    query("${RealmTag::tag.name} $BeginsWithCI ${PRIORITY_TAG_BASE_NAME.qF}")

fun RealmQuery<RealmTag>.isStatus(): RealmQuery<RealmTag> =
    query("${RealmTag::tag.name} $BeginsWithCI ${STATUS_TAG_BASE_NAME.qF}")

fun RealmQuery<RealmTag>.category(category: String): RealmQuery<RealmTag> =
    query("${RealmTag::tag.name} $BeginsWithCI ${"${CATEGORY_TAG_BASE_NAME}_$category".qF}")

fun main() {
    println("$Links.${RealmTag::class.simpleName}.${RealmTag::subTags.name}.${RealmTag::tag.name}")
}

fun MutableRealm.copyAsNewRealmTag(tag: Tag): RealmTag {
    val newRealmTag = RealmTag.fromTag(tag)
    return copyToRealmDistinct(newRealmTag, UpdatePolicy.ERROR, RealmTag::tag)
}