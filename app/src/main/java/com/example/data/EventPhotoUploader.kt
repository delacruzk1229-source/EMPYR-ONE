package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object EventPhotoUploader {
    private const val MAX_BYTES = 5 * 1024 * 1024
    private const val FUNCTION_URL =
        "https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/create-event-photo-upload"
    private const val SUPABASE_PUBLISHABLE_KEY = "sb_publishable_VoZRNB-cmtqN2IsHwT9ctg_r-l0IQRi"

    suspend fun upload(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val user = FirebaseAuth.getInstance().currentUser
            ?: throw IllegalStateException("Please sign in again before uploading an event photo.")
        val idToken = user.getIdToken(false).await().token
            ?: throw IllegalStateException("Could not verify your EMPYR account.")

        val contentType = context.contentResolver.getType(uri)
            ?: throw IllegalArgumentException("This image format is not supported.")
        if (contentType !in setOf("image/jpeg", "image/png", "image/webp")) {
            throw IllegalArgumentException("Choose a JPG, PNG, or WEBP image.")
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("The selected photo could not be opened.")
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) {
            throw IllegalArgumentException("Event photos must be smaller than 5 MB.")
        }

        val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        } ?: "event-photo"

        val signConnection = (URL(FUNCTION_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 20000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
            setRequestProperty("Content-Type", "application/json")
        }
        val signBody = JSONObject()
            .put("fileName", displayName)
            .put("contentType", contentType)
            .toString()
        signConnection.outputStream.use { it.write(signBody.toByteArray(Charsets.UTF_8)) }
        val signCode = signConnection.responseCode
        val signText = (if (signCode in 200..299) signConnection.inputStream else signConnection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        signConnection.disconnect()
        if (signCode !in 200..299) {
            val message = runCatching { JSONObject(signText).optString("error") }.getOrNull()
            throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "Could not prepare the event photo upload.")
        }

        val signed = JSONObject(signText)
        val uploadUrl = signed.optString("uploadUrl")
        val publicUrl = signed.optString("publicUrl")
        if (uploadUrl.isBlank() || publicUrl.isBlank()) {
            throw IllegalStateException("The photo upload service returned an invalid response.")
        }

        val uploadConnection = (URL(uploadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            connectTimeout = 30000
            readTimeout = 30000
            doOutput = true
            setRequestProperty("Content-Type", contentType)
        }
        uploadConnection.outputStream.use { it.write(bytes) }
        val uploadCode = uploadConnection.responseCode
        val uploadError = if (uploadCode in 200..299) "" else
            uploadConnection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
        uploadConnection.disconnect()
        if (uploadCode !in 200..299) {
            throw IllegalStateException("Photo upload failed. Please try again.")
        }
        publicUrl
    }
}
