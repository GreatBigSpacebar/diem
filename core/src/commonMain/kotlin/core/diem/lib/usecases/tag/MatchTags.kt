/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.usecases.tag

import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.TagRepository
import kotlinx.coroutines.flow.Flow

data class MatchTags(val repository: TagRepository) {
    operator fun invoke(vararg tags: String): Flow<List<Tag>> {
        return repository.matchTags(*tags)
    }
}