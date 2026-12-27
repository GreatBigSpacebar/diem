package data.diem.lib.storage

import java.io.File

private const val STORE_DIR_NAME = ".diem"
private const val STORE_FILE_NAME = "diem_store_v1.json"

private class DesktopFileStore : DiemKeyValueStore {
    private val storeFile: File
        get() {
            val home = System.getProperty("user.home").orEmpty().ifBlank { "." }
            return File(File(home, STORE_DIR_NAME), STORE_FILE_NAME)
        }

    override fun read(): String? {
        return runCatching {
            val file = storeFile
            if (file.exists()) file.readText() else null
        }.getOrNull()
    }

    override fun write(content: String) {
        val file = storeFile
        file.parentFile?.mkdirs()
        val tempFile = File(file.parentFile, "$STORE_FILE_NAME.tmp")
        tempFile.writeText(content)
        if (!tempFile.renameTo(file)) {
            file.writeText(content)
            tempFile.delete()
        }
    }
}

actual fun createPlatformStore(): DiemKeyValueStore = DesktopFileStore()
