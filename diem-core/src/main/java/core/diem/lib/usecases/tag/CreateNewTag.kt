package core.diem.lib.usecases.tag

import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.tag.Tag

data class CreateNewTag(val repository: TagRepository) {
    suspend operator fun invoke(tag: String): Tag {
        return repository.createNewTag(tag)
    }
}