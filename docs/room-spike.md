# Phase 0: Room 3.0 KMP Spike

*Recorded: 28 December 2026*

## Stack Tested

- Kotlin `2.5.0`
- AGP `9.3.1` (`com.android.kotlin.multiplatform.library`)
- KSP `2.3.16` (`com.google.devtools.ksp`)
- Room `3.0.3` (`androidx.room3:room3-runtime`, `androidx.room3:room3-compiler`, `androidx.room3` Gradle plugin)
- SQLite KMP `2.7.1` (`androidx.sqlite:sqlite-bundled` for Android/Desktop, `androidx.sqlite:sqlite-web` for WasmJS)

## What Was Proven

1. **KSP + Room 3.0 code generation & compilation**: `RoomSpikeDatabase`, `SpikeRecordDao`, `SpikeRecordEntity`, and `RoomSpikeDatabaseConstructor` compile and generate code + exported schema (`shared/schemas/data.diem.lib.storage.room.RoomSpikeDatabase/1.json`) across **Android**, **Desktop**, and **WasmJS** without errors.
2. **Disk-backed restart persistence (Desktop)**: `RoomSpikePersistenceTest` writes a record with a stable enum string (`"Active"`) and ISO-8601 instant to a real SQLite file using `BundledSQLiteDriver`, closes the database, reopens a fresh instance on the same file, and confirms the record survives restart.
3. **Android host builder**: `openAndroidRoomSpikeDatabase()` compiles cleanly against `BundledSQLiteDriver` + Android `Context`.
4. **WasmJS driver wiring**: `openWasmRoomSpikeDatabase(worker)` compiles cleanly against `WebWorkerSQLiteDriver`.

## Remaining Requirement Before Full Cutover From `DiemStore`

- `androidx.sqlite:sqlite-web:2.7.1` defines the driver messaging protocol but does **not** ship a default SQLite WASM Web Worker script. Full browser persistence requires:
  1. Bundling a SQLite WASM worker script (e.g., OPFS-backed `sqlite3.wasm` + worker JS) matching the `sqlite-web` protocol.
  2. Serving the web app with `Cross-Origin-Opener-Policy: same-origin` and `Cross-Origin-Embedder-Policy: require-corp` headers so `SharedArrayBuffer` and OPFS are available in browsers.
- Until that web worker + COOP/COEP hosting setup is wired, `DiemStore` remains the active runtime store behind the repository interfaces (with per-table JSON files, stable enum names, atomic temp-file writes, and corrupt-table `.corrupt.json` backup without overwriting).
