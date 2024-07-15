package io.diem.app

import android.app.Application
import data.diem.lib.di.dataModule
import io.diem.app.di.androidModule
import io.diem.common.di.sharedModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin


class Diem : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@Diem)
            modules(sharedModule(), dataModule(), androidModule())
        }
    }
}