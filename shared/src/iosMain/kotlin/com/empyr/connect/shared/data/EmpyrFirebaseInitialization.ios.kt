package com.empyr.connect.shared.data

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.apps
import dev.gitlive.firebase.initialize

/**
 * Reads GoogleService-Info.plist from the native iOS application bundle.
 */
actual fun initializeEmpyrFirebase() {
    if (Firebase.apps(null).isEmpty()) {
        Firebase.initialize()
    }
}
