package com.empyr.connect.shared.data

/**
 * Central reference for existing backend paths.
 *
 * Do not rename or deploy Firestore collections based on these placeholders.
 * Before wiring adapters, reconcile each path against the current Android
 * repository implementation and security rules.
 */
object FirestoreSchema {
    const val MEMBERS = "members"
    const val CONVERSATIONS = "conversations"
    const val MESSAGES = "messages"
    const val COMMUNITY = "community"
    const val EVENTS = "events"
    const val ANNOUNCEMENTS = "announcements"
    const val NOTIFICATIONS = "notifications"
}
