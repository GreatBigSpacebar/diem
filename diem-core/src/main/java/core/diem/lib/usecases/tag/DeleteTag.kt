package core.diem.lib.usecases.tag

import core.diem.lib.entities.tag.TagRepository

data class DeleteTag(val repository: TagRepository) {
    suspend operator fun invoke(tag: String) {
        repository.deleteTag(tag)
    }
}