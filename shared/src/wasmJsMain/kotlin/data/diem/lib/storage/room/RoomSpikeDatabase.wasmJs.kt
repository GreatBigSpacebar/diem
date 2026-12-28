package data.diem.lib.storage.room

import androidx.room3.Room
import androidx.sqlite.driver.web.WebWorkerSQLiteDriver
import org.w3c.dom.Worker

/**
 * Opens the Room 3.0 spike database on WasmJS using [WebWorkerSQLiteDriver].
 *
 * NOTE: Executing this in a browser requires:
 * 1. A bundled SQLite WASM worker script implementing the `androidx.sqlite:sqlite-web`
 *    messaging protocol and backed by OPFS.
 * 2. HTTP response headers `Cross-Origin-Opener-Policy: same-origin` and
 *    `Cross-Origin-Embedder-Policy: require-corp` so SharedArrayBuffer / OPFS work.
 */
fun openWasmRoomSpikeDatabase(
    worker: Worker,
    name: String = "diem_spike.db",
): RoomSpikeDatabase {
    return Room.databaseBuilder<RoomSpikeDatabase>(name = name)
        .setDriver(WebWorkerSQLiteDriver(worker))
        .build()
}
