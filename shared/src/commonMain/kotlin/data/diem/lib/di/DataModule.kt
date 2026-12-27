package data.diem.lib.di

import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.tag.TagRepository
import data.diem.lib.plan.PlanRepositoryImpl
import data.diem.lib.storage.DiemDatabase
import data.diem.lib.storage.DiemKeyValueStore
import data.diem.lib.storage.createPlatformStore
import data.diem.lib.tag.TagRepositoryImpl
import org.koin.dsl.module

fun dataModule(store: DiemKeyValueStore = createPlatformStore()) = module {
    single<DiemKeyValueStore> { store }
    single { DiemDatabase(get()) }
    single<TagRepository> { TagRepositoryImpl(get()) }
    single<PlanRepository> { PlanRepositoryImpl(get()) }
}
