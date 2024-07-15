package core.diem.lib.usecases.tag

import core.diem.lib.entities.tag.TagRepository

data class RenameTag(val repository: TagRepository) {
    suspend operator fun invoke(tag: String, newTag: String) {
        repository.renameTag(tag, newTag)
    }
}