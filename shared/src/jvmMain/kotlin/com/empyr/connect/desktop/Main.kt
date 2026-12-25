package com.empyr.connect.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.empyr.connect.shared.ui.EmpyrConnectApp

fun main() {
    initializeDesktopFirebase()
    application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "EMPYR CONNECT",
    ) {
        EmpyrConnectApp()
    }
    }
}
