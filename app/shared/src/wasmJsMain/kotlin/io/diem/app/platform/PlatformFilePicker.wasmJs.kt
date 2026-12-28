package io.diem.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import core.diem.lib.model.MAX_ATTACHMENT_BYTES
import kotlinx.browser.document
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.get
import org.w3c.dom.HTMLInputElement
import org.w3c.files.FileReader
import org.w3c.files.get

@Composable
actual fun rememberPlatformFilePicker(
    onResult: (PickedFile?) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnError by rememberUpdatedState(onError)

    return {
        val input = document.createElement("input") as HTMLInputElement
        input.type = "file"
        input.onchange = {
            val file = input.files?.get(0)
            if (file == null) {
                currentOnResult(null)
            } else if (file.size.toDouble() > MAX_ATTACHMENT_BYTES.toDouble()) {
                currentOnError("File exceeds 25 MB limit.")
            } else {
                val reader = FileReader()
                reader.onload = {
                    try {
                        val buffer = reader.result as? ArrayBuffer
                        if (buffer == null) {
                            currentOnError("Could not read selected file.")
                        } else {
                            val int8 = Int8Array(buffer)
                            val bytes = ByteArray(int8.length) { i -> int8[i] }
                            currentOnResult(
                                PickedFile(
                                    name = file.name,
                                    mime = file.type.ifBlank { "application/octet-stream" },
                                    bytes = bytes,
                                ),
                            )
                        }
                    } catch (t: Throwable) {
                        currentOnError(t.message ?: "Could not read selected file.")
                    }
                }
                reader.onerror = {
                    currentOnError("Could not read selected file.")
                }
                reader.readAsArrayBuffer(file)
            }
        }
        input.click()
    }
}
