package com.empyr.connect.shared.data

/**
 * Collection names verified against the existing Android repositories.
 * Keep these names unchanged so every native client uses the same Firestore
 * records and security rules.
 */
object FirestoreSchema {
    const val USERS = "users"
    const val ADMINS = "admins"
    const val DIRECTORY = "directory"
    const val STARSHIPS = "starships"
    const val ANNOUNCEMENTS = "announcements"
    const val EVENTS = "events"
    const val EVENT_REGISTRATIONS = "eventRegistrations"
    const val RECOGNITIONS = "recognitions"
    const val RESOURCES = "resources"
    const val AUDIT_LOGS = "auditLogs"
    const val VERIFICATION_TOKENS = "verificationTokens"
    const val USERNAMES = "usernames"
    const val BIRTHDAYS = "birthdays"
    const val NOTIFICATIONS = "notifications"
    const val BIRTHDAY_GREETINGS = "birthdayGreetings"
    const val MOODS = "moods"
    const val PREFERENCES = "preferences"
    const val COMMUNITY_POSTS = "communityPosts"
    const val COMMUNITY_IMAGES = "communityImages"
    const val LIKES = "likes"
    const val COMMENTS = "comments"
    const val CONVERSATIONS = "conversations"
    const val MESSAGES = "messages"
    const val APP_CONFIG = "appConfig"
}
