package data.diem.lib.storage.room

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import java.io.File

/**
 * Opens the Room 3.0 spike database on Desktop JVM using [BundledSQLiteDriver].
 */
fun openDesktopRoomSpikeDatabase(dbFile: File): RoomSpikeDatabase {
    dbFile.parentFile?.mkdirs()
    return Room.databaseBuilder<RoomSpikeDatabase>(
        name = dbFile.absolutePath,
    )
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
}
