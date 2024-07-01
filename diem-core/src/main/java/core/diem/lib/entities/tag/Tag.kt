package core.diem.lib.tag

import core.diem.lib.entities.tag.ext.normalTag
import core.diem.lib.entities.tag.ext.readableTag
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.tag.CATEGORY_TAG_BASE_NAME
import core.diem.lib.entities.tag.CATEGORY_TAG_FORMAT
import core.diem.lib.entities.tag.CATEGORY_TAG_RESERVED_NAME
import core.diem.lib.entities.tag.HIGHLIGHT_TAG_BASE_NAME
import core.diem.lib.entities.tag.HIGHLIGHT_TAG_FORMAT
import core.diem.lib.entities.tag.HIGHLIGHT_TAG_RESERVED_NAME
import core.diem.lib.entities.tag.PRIORITY_TAG_BASE_NAME
import core.diem.lib.entities.tag.PRIORITY_TAG_FORMAT
import core.diem.lib.entities.tag.PRIORITY_TAG_RESERVED_NAME
import core.diem.lib.entities.tag.STATUS_TAG_BASE_NAME
import core.diem.lib.entities.tag.STATUS_TAG_FORMAT
import core.diem.lib.entities.tag.STATUS_TAG_RESERVED_NAME

sealed interface Tag : Comparable<Tag> {
    
    val tag: String
    val simpleName: String
    
    fun kind(): Kind = Kind.Generic
    
    override fun compareTo(other: Tag): Int {
        return tag
            .hashCode()
            .compareTo(other.tag.hashCode())
    }
    
    enum class Kind {
        Generic,
        Highlight,
        Category,
        Priority,
        Status,
    }
    
    interface BasicTag : Tag {
        
        override fun serialize(): String = tag
    }
    
    abstract class GenericTag : Tag {
        
        abstract override val tag: String
        abstract val shorthand: String
        abstract val subTags: Collection<Tag>
        abstract val aliases: Set<String>
        
        override val simpleName: String
            get() = tag.readableTag()
        
        override fun serialize(): String =
            "$tag#${shorthand.ifEmpty { tag }}#${
                aliases.joinToString(";", "{", "}") {
                    it
                }
            }:${
                subTags.joinToString(";", "{", "}") {
                    it.serialize()
                }
            }"
        
    }
    
    data class TagInstance internal constructor(
        override val tag: String,
        override val shorthand: String,
        override val aliases: Set<String>,
        override val subTags: Set<Tag>,
    ) : GenericTag() {
        
        override fun toString(): String {
            return "tag : $tag"
        }
    }
    
    data object HighlightTag : Tag {
        
        override val tag: String
            get() = HIGHLIGHT_TAG_BASE_NAME
        override val simpleName: String
            get() = tag
        
        override fun kind(): Kind = Kind.Highlight
    }
    
    data class CategoryTag(
        val category: String,
    ) : BasicTag {
        
        override val tag: String
            get() = "${CATEGORY_TAG_BASE_NAME}_$category"
        override val simpleName: String
            get() = category.readableTag(true)
        
        override fun kind(): Kind = Kind.Category
        override fun toString(): String {
            return "category : $category"
        }
    }
    
    data class PriorityTag(
        val priority: Priority,
    ) : BasicTag {
        
        override val tag: String
            get() = "${PRIORITY_TAG_BASE_NAME}_${priority.ordinal}"
        override val simpleName: String
            get() = priority.name.readableTag(true)
        
        override fun toString(): String = "priority : $tag"
        
        override fun kind(): Kind = Kind.Priority
    }
    
    data class StatusTag(
        val status: Status,
    ) : BasicTag {
        
        override val tag: String
            get() = "${STATUS_TAG_BASE_NAME}_${status.ordinal}"
        override val simpleName: String
            get() = status.name.readableTag(true)
        
        override fun toString(): String {
            return "status : $tag"
        }
        
        override fun kind(): Kind = Kind.Status
    }
    
    fun serialize(): String = tag
    
    companion object {
        
        class TagBuilder(name: String) {
            
            private var tag: String = name.normalTag()
            var shorthand: String = ""
            var aliases: MutableSet<String> = mutableSetOf()
            var subTags: MutableSet<Tag> = mutableSetOf()
            fun build(): Tag = TagInstance(tag, shorthand, aliases, subTags)
        }
        
        val RESERVED_NAMES = setOf(
            PRIORITY_TAG_RESERVED_NAME,
            STATUS_TAG_RESERVED_NAME,
            CATEGORY_TAG_RESERVED_NAME,
            HIGHLIGHT_TAG_RESERVED_NAME,
        )
        
        val RESERVED_FORMATS = setOf(
            PRIORITY_TAG_FORMAT,
            STATUS_TAG_FORMAT,
            CATEGORY_TAG_FORMAT,
            HIGHLIGHT_TAG_FORMAT,
        )
    }
}
