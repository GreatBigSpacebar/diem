package core.diem.lib.usecases.tag

import core.diem.lib.entities.tag.TagRepository

data class RemoveChildTag(val repository: TagRepository) {
    suspend operator fun invoke(tag: String, vararg tagsToRemove: String) {
        repository.removeSubTag(tag, *tagsToRemove)
    }
}