package core.diem.lib.usecases.tag

import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.tag.Tag

data class CreateCategory(val repository: TagRepository) {
    suspend operator fun invoke(category: String): Tag {
        return repository.createNewCategory(category)
    }
}