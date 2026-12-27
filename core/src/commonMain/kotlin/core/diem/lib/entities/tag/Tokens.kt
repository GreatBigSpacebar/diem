/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.entities.tag

const val TAG_NAME_MIN_LENGTH = 3
const val TAG_NAME_MAX_LENGTH = 15

const val CATEGORY_TAG_BASE_NAME = "category"
const val PRIORITY_TAG_BASE_NAME = "priority"
const val STATUS_TAG_BASE_NAME = "status"
const val HIGHLIGHT_TAG_BASE_NAME = "highlight"

internal val CATEGORY_TAG_FORMAT =
    Regex("^${CATEGORY_TAG_BASE_NAME}_[\\w:\\s]{${TAG_NAME_MIN_LENGTH},${TAG_NAME_MAX_LENGTH}}$")
internal val PRIORITY_TAG_FORMAT =
    Regex("^${PRIORITY_TAG_BASE_NAME}_\\d$")
internal val STATUS_TAG_FORMAT =
    Regex("^${STATUS_TAG_BASE_NAME}_\\d$")
internal val HIGHLIGHT_TAG_FORMAT =
    Regex("^$HIGHLIGHT_TAG_BASE_NAME")

internal val CATEGORY_TAG_RESERVED_NAME = Regex("^$CATEGORY_TAG_BASE_NAME$")
internal val PRIORITY_TAG_RESERVED_NAME =
    Regex("^($PRIORITY_TAG_BASE_NAME|high|medium|low|critical|essential|major|important|significant|minor|casual)$")
internal val STATUS_TAG_RESERVED_NAME =
    Regex("^($STATUS_TAG_BASE_NAME|complete|active|waiting|on[_\\s-]?hold|cancelled)$")
internal val HIGHLIGHT_TAG_RESERVED_NAME = Regex("^highlight$")


internal val ILLEGAL_TAG_NAME = Regex("^(\\s(.*\\s)?|unassigned)$")

val TAG_LENGTH_RANGE = IntRange(TAG_NAME_MIN_LENGTH, TAG_NAME_MAX_LENGTH)
