package core.diem.lib.usecases.tag

import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.tag.Tag
import kotlinx.coroutines.flow.Flow

data class MatchTags(val repository: TagRepository) {
    operator fun invoke(vararg tags: String): Flow<List<Tag>> {
        return repository.matchTags(*tags)
    }
}