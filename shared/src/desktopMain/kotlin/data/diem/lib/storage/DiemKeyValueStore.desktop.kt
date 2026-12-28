package data.diem.lib.storage

import java.io.File

private const val STORE_DIR_NAME = ".diem"
private const val DB_SUBDIR = "db"

private class DesktopTableStore : DiemKeyValueStore {
    private val dbDir: File
        get() {
            val home = System.getProperty("user.home").orEmpty().ifBlank { "." }
            return File(File(home, STORE_DIR_NAME), DB_SUBDIR).apply { mkdirs() }
        }

    override fun readTable(table: String): String? {
        return try {
            val file = File(dbDir, "$table.json")
            if (file.exists()) file.readText() else null
        } catch (_: Throwable) {
            null
        }
    }

    override fun writeTable(table: String, content: String) {
        val dir = dbDir
        val file = File(dir, "$table.json")
        val tempFile = File(dir, "$table.json.tmp")
        tempFile.writeText(content)
        if (!tempFile.renameTo(file)) {
            file.writeText(content)
            tempFile.delete()
        }
    }

    override fun backupCorruptTable(table: String, rawContent: String) {
        try {
            File(dbDir, "$table.corrupt.json").writeText(rawContent)
        } catch (_: Throwable) {
            // Best-effort backup
        }
    }
}

actual fun createPlatformStore(): DiemKeyValueStore = DesktopTableStore()
