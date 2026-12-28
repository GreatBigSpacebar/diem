package data.diem.lib.room

import data.diem.lib.storage.room.SpikeRecordEntity
import data.diem.lib.storage.room.openDesktopRoomSpikeDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class RoomSpikePersistenceTest {

    @Test
    fun recordSurvivesRoomDatabaseCloseAndReopenOnDisk() = runBlocking {
        val tempDir = Files.createTempDirectory("diem-room-spike-").toFile()
        val dbFile = tempDir.resolve("spike.db")
        try {
            val db1 = openDesktopRoomSpikeDatabase(dbFile)
            db1.spikeDao().upsert(
                SpikeRecordEntity(
                    id = "rec_1",
                    title = "Survive restart",
                    statusName = "Active",
                    createdAtIso = "2026-12-28T09:00:00Z",
                ),
            )
            db1.close()

            val db2 = openDesktopRoomSpikeDatabase(dbFile)
            val loaded = db2.spikeDao().getById("rec_1")
            assertNotNull(loaded)
            assertEquals("Survive restart", loaded.title)
            assertEquals("Active", loaded.statusName)
            assertEquals("2026-12-28T09:00:00Z", loaded.createdAtIso)
            assertEquals(1, db2.spikeDao().observeAll().first().size)

            db2.spikeDao().deleteById("rec_1")
            assertNull(db2.spikeDao().getById("rec_1"))
            db2.close()
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
