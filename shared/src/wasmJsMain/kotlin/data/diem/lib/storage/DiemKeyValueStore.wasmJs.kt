package data.diem.lib.storage

import web.storage.localStorage

private const val STORAGE_KEY = "diem_store_v1"

private class WebLocalStorageStore : DiemKeyValueStore {
    override fun read(): String? {
        return runCatching { localStorage.getItem(STORAGE_KEY) }.getOrNull()
    }

    override fun write(content: String) {
        try {
            localStorage.setItem(STORAGE_KEY, content)
        } catch (_: Throwable) {
            // Ignore quota or storage restriction errors
        }
    }
}

actual fun createPlatformStore(): DiemKeyValueStore = WebLocalStorageStore()
