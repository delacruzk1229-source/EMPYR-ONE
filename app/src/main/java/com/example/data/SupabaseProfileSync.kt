package com.example.data

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sends an allowlisted profile patch to Supabase using the current Firebase identity.
 * Firebase remains the sign-in authority; no privileged key is stored in the APK.
 */
internal object SupabaseProfileSync {
    private const val ENDPOINT =
        "https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/sync-profile-name"
    private const val PUBLISHABLE_KEY =
        "sb_publishable_VoZRNB-cmtqN2IsHwT9ctg_r-l0IQRi"

    suspend fun sync(auth: FirebaseAuth, profile: JSONObject): Result<Unit> = try {
        val token = auth.currentUser?.getIdToken(true)?.await()?.token
            ?: throw IllegalStateException("A valid sign-in token is required for profile synchronization.")
        withContext(Dispatchers.IO) {
            val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("apikey", PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                connection.outputStream.use { it.write(profile.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    val message = runCatching { JSONObject(body).optString("error") }.getOrDefault("")
                    throw IllegalStateException(message.ifBlank { "Supabase returned HTTP $status." })
                }
                if (!JSONObject(body).optBoolean("ok")) {
                    throw IllegalStateException("Supabase did not confirm the profile update.")
                }
            } finally {
                connection.disconnect()
            }
        }
        Result.success(Unit)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun ensureProfile(auth: FirebaseAuth, displayName: String?): Result<Unit> = try {
        val token = auth.currentUser?.getIdToken(true)?.await()?.token
            ?: throw IllegalStateException("A valid sign-in token is required to initialize your profile.")
        withContext(Dispatchers.IO) {
            val connection = (URL("https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/ensure-member-profile")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("apikey", PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                val body = JSONObject().put("displayName", displayName?.take(100) ?: "")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = runCatching { JSONObject(response) }.getOrNull()
                if (status !in 200..299 || result?.optBoolean("ok") != true) {
                    throw IllegalStateException(result?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Supabase could not initialize your member profile (HTTP $status).")
                }
            } finally {
                connection.disconnect()
            }
        }
        Result.success(Unit)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun adminUpdateMember(
        auth: FirebaseAuth,
        targetUid: String,
        status: String,
        tier: String,
        position: String,
        role: String
    ): Result<Unit> = try {
        require(targetUid.isNotBlank() && targetUid.length <= 128) { "Invalid target member." }
        val token = auth.currentUser?.getIdToken(true)?.await()?.token
            ?: throw IllegalStateException("A valid sign-in token is required for this action.")
        withContext(Dispatchers.IO) {
            val connection = (URL("https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/admin-update-member")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("apikey", PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                val body = JSONObject().put("targetUid", targetUid).put("status", status)
                    .put("tier", tier).put("position", position).put("role", role)
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val statusCode = connection.responseCode
                val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = runCatching { JSONObject(response) }.getOrNull()
                if (statusCode !in 200..299 || result?.optBoolean("ok") != true) {
                    throw IllegalStateException(result?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Member update failed (HTTP $statusCode).")
                }
            } finally {
                connection.disconnect()
            }
        }
        Result.success(Unit)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun reviewNameChange(
        auth: FirebaseAuth,
        requestId: String,
        approve: Boolean,
        reviewerName: String
    ): Result<Unit> = try {
        require(requestId.isNotBlank() && requestId.length <= 128) {
            "Invalid name change request."
        }
        require(reviewerName.trim().isNotEmpty()) {
            "Reviewer name is required."
        }
        val token = auth.currentUser?.getIdToken(true)?.await()?.token
            ?: throw IllegalStateException("A valid sign-in token is required for this review.")
        withContext(Dispatchers.IO) {
            val connection = (URL("https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/review-name-change-request")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("apikey", PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                val body = JSONObject()
                    .put("requestId", requestId)
                    .put("approve", approve)
                    .put("reviewerName", reviewerName.trim().take(100))
                connection.outputStream.use {
                    it.write(body.toString().toByteArray(Charsets.UTF_8))
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    val message = runCatching { JSONObject(response).optString("error") }
                        .getOrDefault("")
                    throw IllegalStateException(message.ifBlank { "Name change review failed (HTTP $status)." })
                }
                if (!JSONObject(response).optBoolean("ok")) {
                    throw IllegalStateException("Supabase did not confirm the name change review.")
                }
            } finally {
                connection.disconnect()
            }
        }
        Result.success(Unit)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
