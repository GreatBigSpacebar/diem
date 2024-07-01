package core.diem.lib.entities.tag

internal val CATEGORY_TAG_FORMAT = Regex("^category_[\\w:\\s]{3,25}$")
internal val PRIORITY_TAG_FORMAT = Regex("^priority_\\d$")
internal val STATUS_TAG_FORMAT = Regex("^status_\\d$")
internal val HIGHLIGHT_TAG_FORMAT = Regex("^highlight$")

internal val CATEGORY_TAG_RESERVED_NAME = Regex("^category$")
internal val PRIORITY_TAG_RESERVED_NAME = Regex("^(priority|high|medium|low|critical|essential|major|important|significant|minor|casual)$")
internal val STATUS_TAG_RESERVED_NAME = Regex("^(status|complete|active|waiting|on[_\\s-]?hold|cancelled)$")
internal val HIGHLIGHT_TAG_RESERVED_NAME = Regex("^highlight$")

const val CATEGORY_TAG_BASE_NAME = "category"
const val PRIORITY_TAG_BASE_NAME = "priority"
const val STATUS_TAG_BASE_NAME = "status"
const val HIGHLIGHT_TAG_BASE_NAME = "highlight"

internal val ILLEGAL_TAG_NAME = Regex("^(\\s(.*\\s)?|unassigned)$")
val TAG_LENGTH_RANGE = IntRange(3, 25)
