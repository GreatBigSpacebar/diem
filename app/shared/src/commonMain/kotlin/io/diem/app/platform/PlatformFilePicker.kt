package io.diem.app.platform

import androidx.compose.runtime.Composable

class PickedFile(
    val name: String,
    val mime: String,
    val bytes: ByteArray,
)

/**
 * Returns a launcher lambda that opens the platform's native document picker
 * without requiring broad storage permissions.
 */
@Composable
expect fun rememberPlatformFilePicker(
    onResult: (PickedFile?) -> Unit,
    onError: (String) -> Unit,
): () -> Unit
