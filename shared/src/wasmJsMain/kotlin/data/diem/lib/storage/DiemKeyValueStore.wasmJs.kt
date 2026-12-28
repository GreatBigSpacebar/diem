package data.diem.lib.storage

import web.storage.localStorage

private const val KEY_PREFIX = "diem_db_v2_"

private class WebLocalStorageTableStore : DiemKeyValueStore {
    override fun readTable(table: String): String? {
        return try {
            localStorage.getItem("$KEY_PREFIX$table")
        } catch (_: Throwable) {
            null
        }
    }

    override fun writeTable(table: String, content: String) {
        try {
            localStorage.setItem("$KEY_PREFIX$table", content)
        } catch (_: Throwable) {
            // Ignore quota errors at low-level write; surfaced via FileStore / UI when large
        }
    }

    override fun backupCorruptTable(table: String, rawContent: String) {
        try {
            localStorage.setItem("${KEY_PREFIX}${table}_corrupt", rawContent)
        } catch (_: Throwable) {
            // Best-effort backup
        }
    }
}

actual fun createPlatformStore(): DiemKeyValueStore = WebLocalStorageTableStore()
