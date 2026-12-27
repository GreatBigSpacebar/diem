package data.diem.lib.storage

/**
 * Minimal cross-platform durable key-value backing store for Diem snapshots.
 * Implementations persist data natively on Android (filesDir), Desktop (user home),
 * and Web (browser localStorage).
 */
interface DiemKeyValueStore {
    fun read(): String?
    fun write(content: String)
}

expect fun createPlatformStore(): DiemKeyValueStore
