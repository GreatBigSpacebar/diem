package data.diem.lib.storage

import core.diem.lib.model.FileSaveResult
import core.diem.lib.model.FileStore
import core.diem.lib.model.MAX_ATTACHMENT_BYTES
import core.diem.lib.model.contentHashHex
import web.storage.localStorage
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private const val FILE_PREFIX = "diem_file_v2_"

@OptIn(ExperimentalEncodingApi::class)
private class WebFileStoreImpl : FileStore {
    override suspend fun save(bytes: ByteArray, mime: String): FileSaveResult {
        if (bytes.size.toLong() > MAX_ATTACHMENT_BYTES) {
            return FileSaveResult.TooLarge(bytes.size.toLong())
        }
        val hash = contentHashHex(bytes)
        val key = "$FILE_PREFIX$hash"
        if (runCatching { localStorage.getItem(key) != null }.getOrDefault(false)) {
            return FileSaveResult.Saved(hash = hash, size = bytes.size.toLong())
        }
        return try {
            val encoded = Base64.encode(bytes)
            localStorage.setItem(key, encoded)
            FileSaveResult.Saved(hash = hash, size = bytes.size.toLong())
        } catch (t: Throwable) {
            FileSaveResult.QuotaExceeded(
                "Browser storage quota exceeded while saving attachment. Try a smaller file or remove old files.",
            )
        }
    }

    override suspend fun readBytes(hash: String): ByteArray? = try {
        val raw = localStorage.getItem("$FILE_PREFIX$hash") ?: return null
        Base64.decode(raw)
    } catch (_: Throwable) {
        null
    }

    override suspend fun exists(hash: String): Boolean =
        runCatching { localStorage.getItem("$FILE_PREFIX$hash") != null }.getOrDefault(false)

    override suspend fun delete(hash: String) {
        try {
            localStorage.removeItem("$FILE_PREFIX$hash")
        } catch (_: Throwable) {
            // Best-effort cleanup
        }
    }

    override suspend fun openExternally(hash: String, name: String, mime: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Opening binary files externally requires download on web."))
}

actual fun createPlatformFileStore(): FileStore = WebFileStoreImpl()
