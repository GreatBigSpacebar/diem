package core.diem.lib.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

const val MAX_ATTACHMENT_BYTES: Long = 25L * 1024L * 1024L

@Serializable
sealed interface AttachmentSource {
    @Serializable
    @SerialName("stored_file")
    data class StoredFile(
        val hash: String,
        val mime: String,
        val size: Long,
    ) : AttachmentSource

    @Serializable
    @SerialName("link")
    data class Link(
        val url: String,
    ) : AttachmentSource
}

@Serializable
data class Attachment(
    val id: AttachmentId,
    val itemId: ItemId,
    val fieldId: FieldId? = null,
    val name: String,
    val source: AttachmentSource,
    @Serializable(with = InstantIsoSerializer::class) val addedAt: Instant,
)

sealed interface FileSaveResult {
    data class Saved(val hash: String, val size: Long) : FileSaveResult
    data class TooLarge(val size: Long, val limit: Long = MAX_ATTACHMENT_BYTES) : FileSaveResult
    data class QuotaExceeded(val message: String) : FileSaveResult
    data class Failed(val message: String) : FileSaveResult
}

/**
 * Platform file storage abstraction outside the database.
 * Files are content-addressed by hash so moving originals breaks nothing and duplicates store once.
 */
interface FileStore {
    suspend fun save(bytes: ByteArray, mime: String): FileSaveResult
    suspend fun readBytes(hash: String): ByteArray?
    suspend fun exists(hash: String): Boolean
    suspend fun delete(hash: String)
    suspend fun openExternally(hash: String, name: String, mime: String): Result<Unit>
}

/**
 * Pure Kotlin deterministic content hash (64-bit FNV-1a doubled to 128-bit hex)
 * for content-addressing stored files without JVM-only MessageDigest.
 */
fun contentHashHex(bytes: ByteArray): String {
    var h1 = -3750763034362895579L // 0xcbf29ce484222325
    var h2 = 0x517cc1b727220a95L
    for (i in bytes.indices) {
        val b = (bytes[i].toLong() and 0xffL)
        h1 = (h1 xor b) * 1099511628211L
        h2 = (h2 xor (b + i.toLong())) * 0x9e3779b97f4a7c15uL.toLong()
    }
    return h1.toULong().toString(16).padStart(16, '0') +
        h2.toULong().toString(16).padStart(16, '0')
}
