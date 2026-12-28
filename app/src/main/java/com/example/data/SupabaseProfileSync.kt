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

    suspend fun sync(auth: FirebaseAuth, profile: JSONObject, onProgress: (Int) -> Unit = {}): Result<Unit> = try {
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
                val requestBytes = profile.toString().toByteArray(Charsets.UTF_8)
                connection.outputStream.use { output ->
                    var offset = 0
                    onProgress(1)
                    while (offset < requestBytes.size) {
                        val count = minOf(16 * 1024, requestBytes.size - offset)
                        output.write(requestBytes, offset, count)
                        offset += count
                        onProgress((offset * 95 / requestBytes.size).coerceIn(1, 95))
                    }
                    output.flush()
                }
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
                onProgress(100)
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

    suspend fun fetchVerificationToken(auth: FirebaseAuth, rawToken: String): Result<VerificationTokenRecord?> = try {
        val token = rawToken.trim().removePrefix("empyrconnect://verify/").trim()
        if (token.isBlank() || token.length > 128) return Result.success(null)
        val idToken = auth.currentUser?.getIdToken(false)?.await()?.token
            ?: throw IllegalStateException("Please sign in to verify a membership QR code.")
        val record = withContext(Dispatchers.IO) {
            val connection = (URL("https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/verify-member-token")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("apikey", PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $idToken")
            }
            try {
                val body = JSONObject().put("token", token)
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = runCatching { JSONObject(response) }.getOrNull()
                if (status !in 200..299 || result?.optBoolean("ok") != true) {
                    throw IllegalStateException(result?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Membership verification failed (HTTP $status).")
                }
                val item = result.optJSONObject("record") ?: return@withContext null
                fun parseTimestamp(key: String): com.google.firebase.Timestamp? = runCatching {
                    val raw = item.optString(key).takeIf { it.isNotBlank() } ?: return@runCatching null
                    com.google.firebase.Timestamp(java.util.Date.from(java.time.Instant.parse(raw)))
                }.getOrNull()
                VerificationTokenRecord(
                    id = item.optString("id"), token = item.optString("token"), userId = item.optString("userId"),
                    empyrScreenName = item.optString("empyrScreenName"), memberId = item.optString("memberId"),
                    membershipStatus = item.optString("membershipStatus"), starshipName = item.optString("starshipName"),
                    position = item.optString("position"), avatarInitials = item.optString("avatarInitials"),
                    valid = item.optBoolean("valid"), createdAt = parseTimestamp("createdAt"), updatedAt = parseTimestamp("updatedAt")
                )
            } finally {
                connection.disconnect()
            }
        }
        Result.success(record)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun syncVerificationToken(auth: FirebaseAuth, targetUid: String): Result<String> = try {
        require(targetUid.isNotBlank() && targetUid.length <= 128) { "Invalid member account." }
        val idToken = auth.currentUser?.getIdToken(true)?.await()?.token
            ?: throw IllegalStateException("A valid sign-in token is required to sync membership verification.")
        val token = withContext(Dispatchers.IO) {
            val connection = (URL("https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/sync-member-verification-token")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("apikey", PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $idToken")
            }
            try {
                val body = JSONObject().put("targetUid", targetUid)
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = runCatching { JSONObject(response) }.getOrNull()
                val value = result?.optString("token").orEmpty()
                if (status !in 200..299 || result?.optBoolean("ok") != true || value.isBlank()) {
                    throw IllegalStateException(result?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Verification token sync failed (HTTP $status).")
                }
                value
            } finally {
                connection.disconnect()
            }
        }
        Result.success(token)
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

    suspend fun manageGroupMembers(
        auth: FirebaseAuth,
        conversationId: String,
        action: String,
        targetUids: List<String>
    ): Result<Unit> = try {
        require(conversationId.isNotBlank() && conversationId.length <= 128) { "Invalid conversation." }
        require(action in setOf("ADD", "REMOVE") && targetUids.isNotEmpty() && targetUids.size <= 50) {
            "Invalid group member selection."
        }
        val token = auth.currentUser?.getIdToken(true)?.await()?.token
            ?: throw IllegalStateException("A valid sign-in token is required for this action.")
        withContext(Dispatchers.IO) {
            val connection = (URL("https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/manage-group-members")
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
                val body = JSONObject().put("conversationId", conversationId).put("action", action)
                    .put("targetUids", org.json.JSONArray(targetUids))
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = runCatching { JSONObject(response) }.getOrNull()
                if (status !in 200..299 || result?.optBoolean("ok") != true) {
                    throw IllegalStateException(result?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Group membership update failed (HTTP $status).")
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

    suspend fun adminEditMemberName(auth: FirebaseAuth, field: String, value: String): Result<Unit> = try {
        require(field in setOf("FULL_NAME", "EMPYR_SCREEN_NAME") && value.trim().length in 2..100) {
            "Invalid member name update."
        }
        val token = auth.currentUser?.getIdToken(true)?.await()?.token
            ?: throw IllegalStateException("A valid sign-in token is required for this action.")
        withContext(Dispatchers.IO) {
            val connection = (URL("https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/admin-edit-member-name")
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
                val body = JSONObject().put("field", field).put("value", value.trim().take(100))
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = runCatching { JSONObject(response) }.getOrNull()
                if (status !in 200..299 || result?.optBoolean("ok") != true) {
                    throw IllegalStateException(result?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Member name update failed (HTTP $status).")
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

    suspend fun adminDeleteMember(auth: FirebaseAuth, targetUid: String): Result<Unit> = try {
        require(targetUid.isNotBlank() && targetUid.length <= 128) { "Invalid target member." }
        val token = auth.currentUser?.getIdToken(true)?.await()?.token
            ?: throw IllegalStateException("A valid sign-in token is required for this action.")
        withContext(Dispatchers.IO) {
            val connection = (URL("https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/admin-delete-member")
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
                val body = JSONObject().put("targetUid", targetUid)
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = runCatching { JSONObject(response) }.getOrNull()
                if (status !in 200..299 || result?.optBoolean("ok") != true) {
                    throw IllegalStateException(result?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Member cleanup failed (HTTP $status).")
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
    suspend fun createGroupConversation(
        auth: FirebaseAuth,
        conversationId: String,
        groupName: String,
        groupPhotoData: String?,
        memberUids: List<String>
    ): Result<Unit> = try {
        require(conversationId.matches(Regex("^grp_[A-Za-z0-9_-]{1,80}$"))) { "Invalid group conversation ID." }
        require(groupName.trim().length in 1..60) { "Please enter a group chat name." }
        require(memberUids.size in 2..50 && memberUids.distinct().size == memberUids.size) {
            "Select a valid group member list."
        }
        val body = JSONObject()
            .put("conversationId", conversationId)
            .put("groupName", groupName.trim().take(60))
            .put("groupPhotoData", groupPhotoData ?: JSONObject.NULL)
            .put("memberUids", org.json.JSONArray(memberUids))
        postSupabaseFunction(auth, "create-group-conversation", body)
        Result.success(Unit)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun ensureDirectConversation(
        auth: FirebaseAuth,
        conversationId: String,
        participantUids: List<String>
    ): Result<Unit> = try {
        require(conversationId.matches(Regex("^(conv_[A-Za-z0-9_-]{1,120}|self_[A-Za-z0-9_-]{1,123})$"))) { "Invalid direct conversation ID." }
        require(participantUids.isNotEmpty() && participantUids.size <= 2 && participantUids.distinct().size == participantUids.size) {
            "A direct conversation must have one or two unique participants."
        }
        require((participantUids.size == 1 && conversationId.startsWith("self_")) ||
            (participantUids.size == 2 && conversationId.startsWith("conv_"))) {
            "Conversation type does not match its participant list."
        }
        val body = JSONObject()
            .put("conversationId", conversationId)
            .put("participantUids", org.json.JSONArray(participantUids))
        postSupabaseFunction(auth, "ensure-direct-conversation", body)
        Result.success(Unit)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun postSupabaseFunction(
        auth: FirebaseAuth,
        functionName: String,
        body: JSONObject
    ): JSONObject {
        require(functionName.matches(Regex("^[a-z0-9-]{1,64}$"))) { "Invalid Supabase function name." }
        val token = auth.currentUser?.getIdToken(false)?.await()?.token
            ?: throw IllegalStateException("A valid sign-in token is required for this action.")
        return withContext(Dispatchers.IO) {
            val connection = (URL("https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/$functionName")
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
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val result = runCatching { JSONObject(response) }.getOrNull()
                if (status !in 200..299 || result?.optBoolean("ok") != true) {
                    throw IllegalStateException(
                        result?.optString("error")?.takeIf { it.isNotBlank() }
                            ?: "Supabase function $functionName failed (HTTP $status)."
                    )
                }
                result
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun markEmpyrConversationRead(
        auth: FirebaseAuth,
        conversationId: String
    ): Result<Unit> = try {
        require(conversationId.matches(Regex("^[A-Za-z0-9_-]{1,128}$"))) { "Invalid conversation ID." }
        postSupabaseFunction(
            auth,
            "mark-empyr-conversation-read",
            JSONObject().put("conversationId", conversationId)
        )
        Result.success(Unit)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun sendEmpyrMessage(
        auth: FirebaseAuth,
        messageId: String,
        conversationId: String,
        senderScreenName: String,
        body: String,
        messagePayload: JSONObject = JSONObject()
    ): Result<Unit> = try {
        require(messageId.matches(Regex("^msg_[A-Za-z0-9_-]{1,80}$"))) { "Invalid message ID." }
        require(conversationId.isNotBlank() && conversationId.length <= 128) { "Invalid conversation ID." }
        require(body.trim().length in 1..2000) { "Message body must contain 1 to 2000 characters." }
        require(messagePayload.toString().length <= 1_500_000) { "Message attachment payload is too large." }
        val request = JSONObject()
            .put("messageId", messageId)
            .put("conversationId", conversationId)
            .put("senderScreenName", senderScreenName.trim().take(100))
            .put("body", body.trim())
            .put("messagePayload", messagePayload)
        postSupabaseFunction(auth, "send-empyr-message", request)
        Result.success(Unit)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

}
