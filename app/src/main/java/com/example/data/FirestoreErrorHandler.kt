package com.example.data

import kotlinx.coroutines.CancellationException

/**
 * Converts errors from the current Supabase-backed data layer into concise UI messages.
 * Firebase Authentication remains the identity provider; Firestore is no longer the app data source.
 */
fun friendlyDataSourceMessage(error: Throwable): String {
    val cancellation = generateSequence(error) { it.cause }
        .filterIsInstance<CancellationException>()
        .firstOrNull()
    if (cancellation != null) throw cancellation

    val root = generateSequence(error) { it.cause }.lastOrNull() ?: error
    val message = (root.localizedMessage ?: error.localizedMessage)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: return "An unexpected error occurred."

    val normalized = message.lowercase()
    return when {
        "permission denied" in normalized || "forbidden" in normalized ||
            "http 401" in normalized || "http 403" in normalized ->
            "Access restricted. Please confirm your account permissions."
        "timeout" in normalized || "unavailable" in normalized ||
            "network" in normalized || "connection" in normalized ->
            "Connection temporarily unavailable. Check your network and retry."
        "http 429" in normalized || "rate limit" in normalized ->
            "The service is temporarily busy. Please try again shortly."
        else -> message
    }
}
