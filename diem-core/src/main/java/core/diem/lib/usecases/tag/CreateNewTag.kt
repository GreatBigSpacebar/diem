/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.usecases.tag

import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.TagRepository

data class CreateNewTag(val repository: TagRepository) {
    suspend operator fun invoke(tag: String): Tag {
        return repository.createNewTag(tag)
    }
}