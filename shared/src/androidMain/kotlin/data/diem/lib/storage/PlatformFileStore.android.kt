package data.diem.lib.storage

import android.content.Context
import android.content.Intent
import core.diem.lib.model.FileSaveResult
import core.diem.lib.model.FileStore
import core.diem.lib.model.MAX_ATTACHMENT_BYTES
import core.diem.lib.model.contentHashHex
import java.io.File

private const val ATTACHMENTS_DIR = "attachments"

private class AndroidFileStoreImpl(private val context: Context?) : FileStore {
    private val memoryFallback = mutableMapOf<String, ByteArray>()

    private val dir: File?
        get() = context?.let { File(it.filesDir, ATTACHMENTS_DIR).apply { mkdirs() } }

    override suspend fun save(bytes: ByteArray, mime: String): FileSaveResult {
        if (bytes.size.toLong() > MAX_ATTACHMENT_BYTES) {
            return FileSaveResult.TooLarge(bytes.size.toLong())
        }
        val hash = contentHashHex(bytes)
        return try {
            val targetDir = dir
            if (targetDir == null) {
                memoryFallback.putIfAbsent(hash, bytes)
            } else {
                val target = File(targetDir, hash)
                if (!target.exists()) target.writeBytes(bytes)
            }
            FileSaveResult.Saved(hash = hash, size = bytes.size.toLong())
        } catch (t: Throwable) {
            FileSaveResult.Failed(t.message ?: "Could not store file")
        }
    }

    override suspend fun readBytes(hash: String): ByteArray? = try {
        val targetDir = dir
        if (targetDir == null) memoryFallback[hash]
        else File(targetDir, hash).takeIf { it.exists() }?.readBytes()
    } catch (_: Throwable) {
        null
    }

    override suspend fun exists(hash: String): Boolean {
        val targetDir = dir
        return if (targetDir == null) hash in memoryFallback
        else File(targetDir, hash).exists()
    }

    override suspend fun delete(hash: String) {
        try {
            val targetDir = dir
            if (targetDir == null) memoryFallback.remove(hash)
            else File(targetDir, hash).delete()
        } catch (_: Throwable) {
            // Best-effort cleanup
        }
    }

    override suspend fun openExternally(hash: String, name: String, mime: String): Result<Unit> {
        val ctx = context ?: return Result.failure(IllegalStateException("Android context unavailable"))
        return runCatching {
            val file = File(dir, hash)
            if (!file.exists()) error("Attachment file missing")
            val resolvedMime = mime.ifBlank { "*/*" }
            val uri = android.net.Uri.Builder()
                .scheme("content")
                .authority("${ctx.packageName}.fileprovider")
                .appendPath(hash)
                .appendQueryParameter("mime", resolvedMime)
                .build()
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, resolvedMime)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(intent)
        }
    }
}

actual fun createPlatformFileStore(): FileStore = AndroidFileStoreImpl(androidAppContextOrNull())
