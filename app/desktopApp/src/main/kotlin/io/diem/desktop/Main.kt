package io.diem.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.diem.app.resources.Res
import io.diem.app.resources.diem_brand_mark
import io.diem.app.DiemApp
import io.diem.app.di.initDiemKoin
import org.jetbrains.compose.resources.painterResource

fun main() {
    initDiemKoin()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Diem",
            icon = painterResource(Res.drawable.diem_brand_mark),
            state = rememberWindowState(width = 1180.dp, height = 780.dp),
        ) {
            DiemApp()
        }
    }
}
