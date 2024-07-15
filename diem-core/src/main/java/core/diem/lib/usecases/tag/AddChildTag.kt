package core.diem.lib.usecases.tag

import core.diem.lib.entities.tag.TagRepository

data class AddChildTag(val repository: TagRepository) {
    suspend operator fun invoke(tag: String, vararg tagsToAdd: String) {
        repository.addSubTag(tag, *tagsToAdd)
    }
}