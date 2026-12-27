package io.diem.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.CanvasBasedWindow
import io.diem.app.DiemApp
import io.diem.app.di.initDiemKoin

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    initDiemKoin()
    CanvasBasedWindow(canvasElementId = "ComposeTarget", title = "Diem") {
        DiemApp()
    }
}
