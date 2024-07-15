package io.diem.common.di

import core.diem.lib.di.coreModule
import org.koin.dsl.module

fun sharedModule() = module {
    includes(coreModule())
}