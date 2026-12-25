package com.empyr.connect.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.empyr.connect.shared.ui.EmpyrConnectApp
import com.empyr.connect.shared.data.initializeEmpyrFirebase

fun main() {
    initializeEmpyrFirebase()
    application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "EMPYR CONNECT",
    ) {
        EmpyrConnectApp()
    }
    }
}
