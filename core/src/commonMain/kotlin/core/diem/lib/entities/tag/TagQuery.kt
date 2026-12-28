/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.entities.tag

@ConsistentCopyVisibility
data class TagQuery private constructor(
    val includedTags: Set<String> = emptySet(),
    val excludedTags: Set<String> = emptySet(),
) {
    companion object {
        fun from(rawQuery: String): TagQuery {
            val includedTags = mutableSetOf<String>()
            val excludedTags = mutableSetOf<String>()


            rawQuery
                .replace(Regex("\\s+"), " ").lowercase() // Cleaning
                .split(",").map { it.trim() } // Splitting
                .forEach { // Separating
                    if (it.startsWith("-")) excludedTags.add(
                        it.removePrefix("-").trim().removeSurrounding("'").trim()
                    )
                    else {
                        includedTags.add(
                            it

                                .trim().removeSurrounding("'").trim()
                        )
                    }
                }
            return TagQuery(includedTags = includedTags, excludedTags = excludedTags)
        }
    }
}