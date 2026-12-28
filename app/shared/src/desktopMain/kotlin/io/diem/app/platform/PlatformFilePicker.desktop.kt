package io.diem.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import core.diem.lib.model.MAX_ATTACHMENT_BYTES
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.io.File
import java.net.URLConnection

@Composable
actual fun rememberPlatformFilePicker(
    onResult: (PickedFile?) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnError by rememberUpdatedState(onError)

    return {
        if (GraphicsEnvironment.isHeadless()) {
            currentOnError("File picker is not available in headless mode.")
        } else {
            scope.launch {
                try {
                    val picked = withContext(Dispatchers.IO) {
                        val dialog = FileDialog(null as Frame?, "Attach file", FileDialog.LOAD)
                        dialog.isVisible = true
                        val dir = dialog.directory
                        val filename = dialog.file
                        if (dir == null || filename == null) return@withContext null
                        val file = File(dir, filename)
                        if (!file.exists() || !file.isFile) error("Selected file is not readable.")
                        if (file.length() > MAX_ATTACHMENT_BYTES) error("File exceeds 25 MB limit.")
                        val mime = URLConnection.guessContentTypeFromName(file.name)
                            ?: "application/octet-stream"
                        PickedFile(
                            name = file.name,
                            mime = mime,
                            bytes = file.readBytes(),
                        )
                    }
                    currentOnResult(picked)
                } catch (t: Throwable) {
                    currentOnError(t.message ?: "Could not attach file.")
                }
            }
        }
    }
}
