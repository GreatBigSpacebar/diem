package data.diem.lib.storage.room

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import data.diem.lib.storage.androidAppContextOrNull
import kotlinx.coroutines.Dispatchers

/**
 * Opens the Room 3.0 spike database on Android using [BundledSQLiteDriver].
 * Requires [data.diem.lib.storage.initAndroidStorage] to have been called first.
 */
fun openAndroidRoomSpikeDatabase(fileName: String = "diem_spike.db"): RoomSpikeDatabase {
    val context = checkNotNull(androidAppContextOrNull()) {
        "Android storage context is not initialized. Call initAndroidStorage(context) first."
    }
    val dbFile = context.getDatabasePath(fileName)
    dbFile.parentFile?.mkdirs()
    return Room.databaseBuilder<RoomSpikeDatabase>(
        context = context,
        name = dbFile.absolutePath,
    )
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
}
