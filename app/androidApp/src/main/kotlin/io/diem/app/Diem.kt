package io.diem.app

import android.app.Application
import data.diem.lib.storage.initAndroidStorage
import io.diem.app.di.initDiemKoin
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger

class Diem : Application() {
    override fun onCreate() {
        super.onCreate()
        initAndroidStorage(this)
        initDiemKoin {
            androidLogger()
            androidContext(this@Diem)
        }
    }
}
