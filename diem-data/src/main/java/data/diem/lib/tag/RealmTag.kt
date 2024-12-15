/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package data.diem.lib.tag

import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.ext.isCategoryTag
import core.diem.lib.entities.tag.ext.isHighlightTag
import core.diem.lib.entities.tag.ext.isPriorityTag
import core.diem.lib.entities.tag.ext.isStatusTag
import core.diem.lib.entities.tag.ext.readableTag
import io.realm.kotlin.ext.realmListOf
import io.realm.kotlin.ext.realmSetOf
import io.realm.kotlin.types.RealmList
import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.RealmSet
import io.realm.kotlin.types.annotations.Ignore
import io.realm.kotlin.types.annotations.Index
import io.realm.kotlin.types.annotations.PrimaryKey
import org.mongodb.kbson.ObjectId

class RealmTag : Tag.GenericTag(), RealmObject {

    @PrimaryKey
    var _id: ObjectId = ObjectId()

    @Index
    override var tag: String = "new_tag"
    override var shorthand: String = ""
        get() = field.ifEmpty { tag.substring(0, 3) }
    override var subTags: RealmList<RealmTag> = realmListOf()
    override var aliases: RealmSet<String> = realmSetOf()

    @Ignore
    override val simpleName: String
        get() = tag.readableTag(true)

    override fun kind(): Tag.Kind {

        return when {
            tag.isHighlightTag() -> Tag.Kind.Highlight
            tag.isCategoryTag() -> Tag.Kind.Category
            tag.isStatusTag() -> Tag.Kind.Status
            tag.isPriorityTag() -> Tag.Kind.Priority
            else -> Tag.Kind.Generic
        }
    }

    companion object {

        fun fromTag(source: Tag): RealmTag {
            return RealmTag().apply {
                tag = source.tag
                if (source is Tag.GenericTag) {
                    shorthand = source.shorthand
                    with(aliases) {
                        source.aliases.forEach {
                            add(it)
                        }
                    }
                    with(subTags) {
                        source.subTags.forEach { sTag ->
                            if (subTags.none { rTag ->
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
}