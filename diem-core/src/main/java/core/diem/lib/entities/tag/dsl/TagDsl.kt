/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.entities.tag.dsl

import core.diem.lib.entities.tag.Tag

typealias NewTag = Tag.Companion.TagBuilder

fun Tag.Companion.TagBuilder.alsoKnownAs(vararg otherNames: String): Tag.Companion.TagBuilder {
    aliases.addAll(otherNames)
    return this
}

fun Tag.Companion.TagBuilder.shortBy(shortTag: String): Tag.Companion.TagBuilder {
    shorthand = shortTag
    return this
}

fun Tag.Companion.TagBuilder.with(builder: MutableSet<Tag>.() -> Unit): Tag.Companion.TagBuilder {
    subTags.builder()
    return this
}

fun MutableSet<Tag>.tag(tag: Tag) {
    add(tag)
}

fun MutableSet<Tag>.tag(name: String, builder: Tag.Companion.TagBuilder.() -> Unit = {}) {
    val newTag = NewTag(name)
    newTag.builder()
    add(newTag.build())
}