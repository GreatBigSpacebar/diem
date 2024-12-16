/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.presentation

import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.TagRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onEach

class TagManager(private val repository: TagRepository) {

    private val _tags: MutableStateFlow<List<Tag>> = MutableStateFlow(emptyList())
    val tags: StateFlow<List<Tag>>
        get() = _tags

    init {
        repository
            .getTags()
            .onEach {
                _tags.value = it
            }
    }
}