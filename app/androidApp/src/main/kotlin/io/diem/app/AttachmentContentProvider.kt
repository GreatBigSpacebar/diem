package io.diem.app

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Read-only content provider serving stored attachment files from app-private filesDir/attachments
 * without exposing raw file:// URIs on Android 7+.
 */
class AttachmentContentProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("Attachments are read-only")
        val ctx = context ?: throw FileNotFoundException("Context unavailable")
        val hash = uri.lastPathSegment.orEmpty()
        if (!HASH_REGEX.matches(hash)) {
            throw FileNotFoundException("Invalid attachment identifier")
        }
        val dir = File(ctx.filesDir, "attachments")
        val file = File(dir, hash)
        if (!file.canonicalPath.startsWith(dir.canonicalPath + File.separator) || !file.exists()) {
            throw FileNotFoundException("Attachment file missing")
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String? = uri.getQueryParameter("mime")?.takeIf { it.isNotBlank() }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    companion object {
        private val HASH_REGEX = Regex("^[0-9a-f]{32}$")
    }
}
