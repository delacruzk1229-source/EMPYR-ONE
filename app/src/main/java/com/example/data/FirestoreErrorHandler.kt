package com.example.data

import kotlinx.coroutines.CancellationException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Converts errors from the current Supabase-backed data layer into concise UI messages.
 * Firebase Authentication remains the identity provider; Firestore is no longer the app data source.
 */
fun friendlyDataSourceMessage(error: Throwable): String {
    val cancellation = generateSequence(error) { it.cause }
        .filterIsInstance<CancellationException>()
        .firstOrNull()
    if (cancellation != null) throw cancellation

    val causes = generateSequence(error) { it.cause }.toList()
    if (causes.any { it is UnknownHostException || it is ConnectException || it is SocketTimeoutException }) {
        return "Couldn't connect to EMPYR services. Please try again."
    }
    val root = causes.lastOrNull() ?: error
    val message = (root.localizedMessage ?: error.localizedMessage)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: return "An unexpected error occurred."

    val normalized = message.lowercase()
    return when {
        "permission denied" in normalized || "forbidden" in normalized ||
            "http 401" in normalized || "http 403" in normalized ->
            "Access restricted. Please confirm your account permissions."
        "unable to resolve host" in normalized || "no address associated with hostname" in normalized ||
            "failed to connect" in normalized || "connection refused" in normalized ||
            "connection reset" in normalized || "timed out" in normalized ->
            "Couldn't connect to EMPYR services. Please try again."
        "http 429" in normalized || "rate limit" in normalized ->
            "The service is temporarily busy. Please try again shortly."
        else -> message
    }
}
