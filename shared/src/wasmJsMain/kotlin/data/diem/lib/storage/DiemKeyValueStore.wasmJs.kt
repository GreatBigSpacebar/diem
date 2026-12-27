package data.diem.lib.storage

import kotlinx.browser.window

private const val STORAGE_KEY = "diem_store_v1"

private class WebLocalStorageStore : DiemKeyValueStore {
    override fun read(): String? {
        return runCatching { window.localStorage.getItem(STORAGE_KEY) }.getOrNull()
    }

    override fun write(content: String) {
        runCatching { window.localStorage.setItem(STORAGE_KEY, content) }
    }
}

actual fun createPlatformStore(): DiemKeyValueStore = WebLocalStorageStore()
