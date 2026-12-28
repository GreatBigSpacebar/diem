package data.diem.lib.storage

import android.content.Context
import java.io.File

private const val DB_DIR_NAME = "diem_db"

private var appContextRef: Context? = null

fun initAndroidStorage(context: Context) {
    appContextRef = context.applicationContext
}

internal fun androidAppContextOrNull(): Context? = appContextRef

private class AndroidTableStore(private val context: Context) : DiemKeyValueStore {
    private val dbDir: File
        get() = File(context.filesDir, DB_DIR_NAME).apply { mkdirs() }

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

private class InMemoryTableFallback : DiemKeyValueStore {
    private val tables = mutableMapOf<String, String>()
    override fun readTable(table: String): String? = tables[table]
    override fun writeTable(table: String, content: String) {
        tables[table] = content
    }
    override fun backupCorruptTable(table: String, rawContent: String) {
        tables["$table.corrupt"] = rawContent
    }
}

actual fun createPlatformStore(): DiemKeyValueStore {
    val ctx = appContextRef
    return if (ctx != null) AndroidTableStore(ctx) else InMemoryTableFallback()
}
