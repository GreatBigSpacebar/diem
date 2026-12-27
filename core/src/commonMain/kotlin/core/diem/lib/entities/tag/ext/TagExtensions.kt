/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.entities.tag.ext

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.tag.CATEGORY_TAG_BASE_NAME
import core.diem.lib.entities.tag.CATEGORY_TAG_FORMAT
import core.diem.lib.entities.tag.HIGHLIGHT_TAG_FORMAT
import core.diem.lib.entities.tag.ILLEGAL_TAG_NAME
import core.diem.lib.entities.tag.PRIORITY_TAG_BASE_NAME
import core.diem.lib.entities.tag.PRIORITY_TAG_FORMAT
import core.diem.lib.entities.tag.STATUS_TAG_BASE_NAME
import core.diem.lib.entities.tag.STATUS_TAG_FORMAT
import core.diem.lib.entities.tag.Tag

//  -- Common Tag to Special Tag conversion
fun Tag.asPriorityTag(): Tag.PriorityTag {
    require(tag.isPriorityTag()) { "Tag is not of special kind: priority" }
    return when (tag) {
        "${PRIORITY_TAG_BASE_NAME}_${Priority.Unassigned.ordinal}" -> Tag.PriorityTag(Priority.Unassigned)
        "${PRIORITY_TAG_BASE_NAME}_${Priority.Critical.ordinal}" -> Tag.PriorityTag(Priority.Critical)
        "${PRIORITY_TAG_BASE_NAME}_${Priority.Essential.ordinal}" -> Tag.PriorityTag(Priority.Essential)
        "${PRIORITY_TAG_BASE_NAME}_${Priority.Major.ordinal}" -> Tag.PriorityTag(Priority.Major)
        "${PRIORITY_TAG_BASE_NAME}_${Priority.Important.ordinal}" -> Tag.PriorityTag(Priority.Important)
        "${PRIORITY_TAG_BASE_NAME}_${Priority.Significant.ordinal}" -> Tag.PriorityTag(Priority.Significant)
        "${PRIORITY_TAG_BASE_NAME}_${Priority.Minor.ordinal}" -> Tag.PriorityTag(Priority.Minor)
        "${PRIORITY_TAG_BASE_NAME}_${Priority.Casual.ordinal}" -> Tag.PriorityTag(Priority.Casual)
        else -> throw IllegalArgumentException("Tag is not of special kind: priority")
    }
}

fun Tag.asStatusTag(): Tag.StatusTag {
    require(tag.isStatusTag()) { "Tag is not of special kind: status" }
    return when (tag) {
        "${STATUS_TAG_BASE_NAME}_${Status.Unassigned.ordinal}" -> Tag.StatusTag(Status.Unassigned)
        "${STATUS_TAG_BASE_NAME}_${Status.Complete.ordinal}" -> Tag.StatusTag(Status.Complete)
        "${STATUS_TAG_BASE_NAME}_${Status.Active.ordinal}" -> Tag.StatusTag(Status.Active)
        "${STATUS_TAG_BASE_NAME}_${Status.Waiting.ordinal}" -> Tag.StatusTag(Status.Waiting)
        "${STATUS_TAG_BASE_NAME}_${Status.OnHold.ordinal}" -> Tag.StatusTag(Status.OnHold)
        "${STATUS_TAG_BASE_NAME}_${Status.Cancelled.ordinal}" -> Tag.StatusTag(Status.Cancelled)
        else -> throw IllegalArgumentException("Tag is not of special kind: status")
    }
}

fun Tag.asCategoryTag(): Tag.Category {
    require(tag.isCategoryTag()) { "Tag is not of special kind: category" }
    return Tag.Category(tag.substringAfter("${CATEGORY_TAG_BASE_NAME}_"))
}

fun Tag.asHighlightTag(): Tag.HighlightTag {
    require(tag.isHighlightTag()) { "Tag is not of special kind: highlight" }
    return Tag.HighlightTag
}

//  -- Special Tag Creation
fun Priority.asTag(): Tag.PriorityTag = Tag.PriorityTag(priority = this)
fun Status.asTag(): Tag.StatusTag = Tag.StatusTag(status = this)
fun Tag.Companion.categoryOf(name: String): Tag.Category = Tag.Category(name)

//  -- Tag conformity & serialization
fun String.stripEnds() = trim(' ', '-', '_')
fun String.removeIllegalCharacters(): String = replace(Regex("(['?*])+"), "")

fun String.formalTag(): String =
    stripEnds()
        .lowercase()
        .replace(Regex("[_\\s-]+"), "_")

fun String.readableTag(capitalize: Boolean = false): String =
    stripEnds()
        .lowercase()
        .split(Regex("[_\\s-]+"))
        .map { word ->
            if (capitalize) {
                word.replaceFirstChar {
                    it.titlecaseChar()
                }
            } else word
        }
        .joinToString(" ") { it }

//  -- Accessory Flags
fun String.isLegalTagName(): Boolean {
    return (Tag.RESERVED_NAMES.none {
        matches(it)
    } && Tag.RESERVED_FORMATS.none {
        matches(it)
    }) && !matches(ILLEGAL_TAG_NAME)
}

fun String.isGenericTag() = !isPriorityTag()
        && !isStatusTag()
        && !isHighlightTag()
        && !isCategoryTag()

fun String.isPriorityTag(): Boolean = matches(PRIORITY_TAG_FORMAT)
fun String.isStatusTag(): Boolean = matches(STATUS_TAG_FORMAT)
fun String.isCategoryTag(): Boolean = matches(CATEGORY_TAG_FORMAT)
fun String.isHighlightTag(): Boolean = matches(HIGHLIGHT_TAG_FORMAT)

//  -- Tag Kind Resolution
fun Tag.resolveKind(): Tag {
    return when (kind()) {
        Tag.Kind.Generic -> (this as Tag.GenericTag)
        Tag.Kind.Highlight -> Tag.HighlightTag
        Tag.Kind.Category -> asCategoryTag()
        Tag.Kind.Priority -> asPriorityTag()
        Tag.Kind.Status -> asStatusTag()
    }
}