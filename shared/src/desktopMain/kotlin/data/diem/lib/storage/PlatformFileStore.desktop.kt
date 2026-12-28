package data.diem.lib.storage

import core.diem.lib.model.FileSaveResult
import core.diem.lib.model.FileStore
import core.diem.lib.model.MAX_ATTACHMENT_BYTES
import core.diem.lib.model.contentHashHex
import java.awt.Desktop
import java.io.File

private class DesktopFileStoreImpl : FileStore {
    private val dir: File
        get() {
            val home = System.getProperty("user.home").orEmpty().ifBlank { "." }
            return File(File(home, ".diem"), "files").apply { mkdirs() }
        }

    override suspend fun save(bytes: ByteArray, mime: String): FileSaveResult {
        if (bytes.size.toLong() > MAX_ATTACHMENT_BYTES) {
            return FileSaveResult.TooLarge(bytes.size.toLong())
        }
        val hash = contentHashHex(bytes)
        return try {
            val target = File(dir, hash)
            if (!target.exists()) target.writeBytes(bytes)
            FileSaveResult.Saved(hash = hash, size = bytes.size.toLong())
        } catch (t: Throwable) {
            FileSaveResult.Failed(t.message ?: "Failed to save attachment")
        }
    }

    override suspend fun readBytes(hash: String): ByteArray? = try {
        File(dir, hash).takeIf { it.exists() }?.readBytes()
    } catch (_: Throwable) {
        null
    }

    override suspend fun exists(hash: String): Boolean = File(dir, hash).exists()

    override suspend fun delete(hash: String) {
        try {
            File(dir, hash).delete()
        } catch (_: Throwable) {
            // Best-effort cleanup
        }
    }

    override suspend fun openExternally(hash: String, name: String, mime: String): Result<Unit> =
        runCatching {
            val file = File(dir, hash)
            if (!file.exists()) error("Attachment file missing")
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(file)
            } else {
                error("Desktop file launcher is not supported on this system")
            }
        }
}

actual fun createPlatformFileStore(): FileStore = DesktopFileStoreImpl()
