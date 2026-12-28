package io.diem.app.platform

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import core.diem.lib.model.MAX_ATTACHMENT_BYTES
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberPlatformFilePicker(
    onResult: (PickedFile?) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnError by rememberUpdatedState(onError)

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) {
            currentOnResult(null)
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                val picked = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    var displayName = "attachment"
                    var reportedSize = -1L
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                        ?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                                    displayName = cursor.getString(nameIdx) ?: displayName
                                }
                                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                    reportedSize = cursor.getLong(sizeIdx)
                                }
                            }
                        }
                    if (reportedSize > MAX_ATTACHMENT_BYTES) {
                        error("File exceeds 25 MB limit.")
                    }
                    val mime = resolver.getType(uri) ?: "application/octet-stream"
                    val bytes = resolver.openInputStream(uri)?.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_ATTACHMENT_BYTES) {
                                error("File exceeds 25 MB limit.")
                            }
                            out.write(buf, 0, read)
                        }
                        out.toByteArray()
                    } ?: error("Could not read selected file.")
                    PickedFile(name = displayName, mime = mime, bytes = bytes)
                }
                currentOnResult(picked)
            } catch (t: Throwable) {
                currentOnError(t.message ?: "Could not attach file.")
            }
        }
    }

    return { launcher.launch(arrayOf("*/*")) }
}
