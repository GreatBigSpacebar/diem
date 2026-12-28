package data.diem.lib.di

import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.model.FileStore
import core.diem.lib.repository.AttachmentRepository
import core.diem.lib.repository.BlockRepository
import core.diem.lib.repository.CustomFieldRepository
import core.diem.lib.repository.ItemRepository
import core.diem.lib.repository.PresetRepository
import core.diem.lib.repository.RecurrenceRepository
import core.diem.lib.repository.SettingsRepository
import core.diem.lib.repository.ViewRepository
import core.diem.lib.repository.WorkspaceRepository
import data.diem.lib.repository.AttachmentRepositoryImpl
import data.diem.lib.repository.BlockRepositoryImpl
import data.diem.lib.repository.CustomFieldRepositoryImpl
import data.diem.lib.repository.ItemRepositoryImpl
import data.diem.lib.repository.PresetRepositoryImpl
import data.diem.lib.repository.RecurrenceRepositoryImpl
import data.diem.lib.repository.SettingsRepositoryImpl
import data.diem.lib.repository.ViewRepositoryImpl
import data.diem.lib.repository.WorkspaceRepositoryImpl
import data.diem.lib.storage.DiemKeyValueStore
import data.diem.lib.storage.DiemStore
import data.diem.lib.storage.createPlatformFileStore
import data.diem.lib.storage.createPlatformStore
import data.diem.lib.tag.TagRepositoryImpl
import org.koin.dsl.module

fun dataModule(
    store: DiemKeyValueStore = createPlatformStore(),
    fileStore: FileStore = createPlatformFileStore(),
) = module {
    single { store }
    single { fileStore }
    single { DiemStore(get(), seedSampleData = true) }
    single<TagRepository> { TagRepositoryImpl(get()) }
    single<WorkspaceRepository> { WorkspaceRepositoryImpl(get(), get()) }
    single<ItemRepository> { ItemRepositoryImpl(get(), get()) }
    single<BlockRepository> { BlockRepositoryImpl(get()) }
    single<CustomFieldRepository> { CustomFieldRepositoryImpl(get()) }
    single<AttachmentRepository> { AttachmentRepositoryImpl(get(), get()) }
    single<PresetRepository> { PresetRepositoryImpl(get()) }
    single<ViewRepository> { ViewRepositoryImpl(get()) }
    single<RecurrenceRepository> { RecurrenceRepositoryImpl(get()) }
    single<SettingsRepository> { SettingsRepositoryImpl(get()) }
}
