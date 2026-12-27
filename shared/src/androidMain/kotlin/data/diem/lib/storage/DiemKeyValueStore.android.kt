package data.diem.lib.storage

import android.content.Context
import java.io.File

private const val STORE_FILE_NAME = "diem_store_v1.json"

private var appContextRef: Context? = null

fun initAndroidStorage(context: Context) {
    appContextRef = context.applicationContext
}

private class AndroidFileStore(private val context: Context) : DiemKeyValueStore {
    private val storeFile: File
        get() = File(context.filesDir, STORE_FILE_NAME)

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

private class InMemoryFallbackStore : DiemKeyValueStore {
    private var data: String? = null
    override fun read(): String? = data
    override fun write(content: String) {
        data = content
    }
}

actual fun createPlatformStore(): DiemKeyValueStore {
    val ctx = appContextRef
    return if (ctx != null) AndroidFileStore(ctx) else InMemoryFallbackStore()
}
