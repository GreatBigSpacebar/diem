package io.diem.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import io.diem.app.DiemApp
import io.diem.app.di.initDiemKoin

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    initDiemKoin()
    ComposeViewport {
        DiemApp()
    }
}
