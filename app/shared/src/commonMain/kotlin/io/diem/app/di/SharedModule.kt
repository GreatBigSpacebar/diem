package io.diem.app.di

import core.diem.lib.di.coreModule
import data.diem.lib.di.dataModule
import data.diem.lib.storage.DiemKeyValueStore
import data.diem.lib.storage.createPlatformStore
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.module

fun sharedModule() = module {
    includes(coreModule())
}

fun initDiemKoin(
    store: DiemKeyValueStore = createPlatformStore(),
    extraModules: List<Module> = emptyList(),
    appDeclaration: KoinApplication.() -> Unit = {},
) {
    startKoin {
        appDeclaration()
        modules(listOf(sharedModule(), dataModule(store)) + extraModules)
    }
}
