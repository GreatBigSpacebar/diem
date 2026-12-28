package data.diem.lib.storage

/**
 * Per-table durable key-value storage abstraction behind DiemStore.
 * Separating tables ensures a corrupt read in one table never overwrites others,
 * and allows explicit corrupt-file backup instead of silent data loss.
 */
interface DiemKeyValueStore {
    fun readTable(table: String): String?
    fun writeTable(table: String, content: String)
    fun backupCorruptTable(table: String, rawContent: String)
}

expect fun createPlatformStore(): DiemKeyValueStore
