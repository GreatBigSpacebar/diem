package core.diem.lib.di

import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.presentation.TagManager
import org.koin.core.scope.Scope
import org.koin.dsl.module

fun coreModule() = module {
    single {
        TagManager(TagRepoDependency)
    }
}

val Scope.TagRepoDependency: TagRepository
    get() = get()
val Scope.TagManagerDependency: TagManager
    get() = get()