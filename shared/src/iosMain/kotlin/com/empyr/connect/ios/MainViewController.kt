package com.empyr.connect.ios

import androidx.compose.ui.window.ComposeUIViewController
import com.empyr.connect.shared.ui.EmpyrConnectApp
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController {
    initializeEmpyrFirebase()
    return ComposeUIViewController {
    EmpyrConnectApp()
    }
}
