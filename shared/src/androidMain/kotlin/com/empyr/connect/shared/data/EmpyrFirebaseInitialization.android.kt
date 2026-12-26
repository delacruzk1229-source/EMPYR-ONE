package com.empyr.connect.shared.data

/**
 * Android's existing Google Services ContentProvider initializes the default
 * Firebase app from the original google-services.json before the Activity.
 * Keep the current Android initialization path unchanged.
 */
actual fun initializeEmpyrFirebase() {
    // Existing Android Firebase initialization is intentionally preserved.
}
