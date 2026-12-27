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
}
