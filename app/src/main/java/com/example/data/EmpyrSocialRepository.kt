package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flow
import java.util.UUID
import org.json.JSONObject

/**
 * Modular repository extension for EMPYR CONNECT social & productivity features:
 * Mood Check, Birthdays, Community Photo Feed, Private Messaging, QR Verification,
 * Notifications, and Member Preferences.
 */
class EmpyrSocialRepository(
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val realtimeClient = SupabaseRealtimeClient(auth)
    private val messageLoadErrors = kotlinx.coroutines.flow.MutableStateFlow<Map<String, String>>(emptyMap())

    fun observeMessageLoadError(convId: String): Flow<String?> =
        messageLoadErrors.map { it[convId] }.distinctUntilChanged()

    private fun setMessageLoadError(convId: String, error: Throwable?) {
        messageLoadErrors.value = messageLoadErrors.value.toMutableMap().apply {
            if (error == null) remove(convId)
            else put(convId, error.message?.takeIf { it.isNotBlank() }?.take(240)
                ?: "Messages couldn't be loaded. Please try again.")
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in to continue.")

    private fun shortId(): String = UUID.randomUUID().toString().replace("-", "").take(16)


    private fun <T> observeRealtimeCollection(
        subscriptions: List<RealtimeSubscription>,
        load: suspend () -> T
    ): Flow<T> = kotlinx.coroutines.flow.channelFlow {
        val realtimeConnected = kotlinx.coroutines.flow.MutableStateFlow(false)
        suspend fun refreshQuietly() {
            try {
                send(load())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Background refresh failures must not surface as misleading network
                // alerts or terminate the collection. The next realtime event/poll retries.
            }
        }

        refreshQuietly()
        val realtimeJob = launch {
            realtimeClient.observeChanges(subscriptions).collect { signal ->
                when (signal) {
                    RealtimeSignal.Connected -> {
                        realtimeConnected.value = true
                        refreshQuietly()
                    }
                    RealtimeSignal.Changed -> refreshQuietly()
                    RealtimeSignal.Disconnected -> realtimeConnected.value = false
                }
            }
        }
        val fallbackJob = launch {
            while (isActive) {
                kotlinx.coroutines.delay(if (realtimeConnected.value) 60_000L else 15_000L)
                refreshQuietly()
            }
        }
        try {
            kotlinx.coroutines.awaitCancellation()
        } finally {
            realtimeJob.cancel()
            fallbackJob.cancel()
        }
    }

    // --- ADMIN MEMBER ACCESS REVOCATION ---
    // A Firebase-token-verified Supabase Edge Function performs the privileged cleanup.
    // The Firebase Auth identity is retained; the Supabase profile is marked SUSPENDED.
    suspend fun adminDeleteMember(targetUid: String): Result<Unit> {
        val callerUid = requireUserId()
        if (targetUid.isBlank() || targetUid == callerUid ||
            !targetUid.matches(Regex("^[a-zA-Z0-9_-]{1,128}$"))) {
            return Result.failure(IllegalArgumentException("A valid different member account must be selected."))
        }
        return SupabaseProfileSync.adminDeleteMember(auth, targetUid)
    }
    // --- MOOD CHECK (PRIVATE) ---

    suspend fun saveMood(mood: String): Result<Unit> {
        val uid = requireUserId()
        return try {
            require(mood.isNotBlank()) { "Please choose a mood first." }
            val client = SupabaseRestClient(auth)
            client.insert(
                "user_moods",
                JSONObject()
                    .put("id", "mood_${shortId()}")
                    .put("user_id", uid)
                    .put("mood", mood.trim().take(40))
                    .put("payload", JSONObject().put("userId", uid).put("mood", mood.trim().take(40)))
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- PREFERENCES (THEME, TIME ZONE, NOTIFICATIONS) ---

    fun observePreferences(uid: String): Flow<UserPreferences?> {
        val client = SupabaseRestClient(auth)
        return observeRealtimeCollection(
            listOf(RealtimeSubscription("user_preferences", "user_id=eq.$uid"))
        ) {
            val ownerUid = requireUserId()
            require(ownerUid == uid) { "You can only view your own preferences." }
            val rows = client.select("user_preferences", mapOf("user_id" to "eq.$uid"), limit = 1)
            val row = rows.optJSONObject(0)
            val payload = row?.optJSONObject("payload")
            if (row == null) null else UserPreferences(
                id = "main",
                userId = uid,
                themeMode = row.optString("theme_mode", payload?.optString("themeMode", "DARK") ?: "DARK"),
                timeZoneId = row.optString("time_zone_id", payload?.optString("timeZoneId", "UTC") ?: "UTC"),
                country = row.optString("country", payload?.optString("country", "International") ?: "International"),
                notificationsEnabled = payload?.optBoolean("notificationsEnabled", true) ?: true,
                messageNotifications = payload?.optBoolean("messageNotifications", true) ?: true,
                announcementNotifications = payload?.optBoolean("announcementNotifications", true) ?: true,
                birthdayNotifications = payload?.optBoolean("birthdayNotifications", true) ?: true,
                eventNotifications = payload?.optBoolean("eventNotifications", true) ?: true,
                calendarNotifications = payload?.optBoolean("calendarNotifications", true) ?: true,
                calendarReminderMinutes = payload?.optLong("calendarReminderMinutes", 30L) ?: 30L,
                lastDailyCheckInDate = payload?.optString("lastDailyCheckInDate")?.takeIf { it.isNotBlank() },
                lastDailyMood = payload?.optString("lastDailyMood")?.takeIf { it.isNotBlank() },
                updatedAt = row.optString("updated_at").takeIf { it.isNotBlank() }?.let {
                    runCatching { com.google.firebase.Timestamp(java.util.Date.from(java.time.Instant.parse(it))) }.getOrNull()
                }
            )
        }
    }

    suspend fun savePreferences(prefs: UserPreferences): Result<Unit> {
        val uid = requireUserId()
        return try {
            val theme = if (prefs.themeMode == "LIGHT") "LIGHT" else "DARK"
            val timeZone = prefs.timeZoneId.ifBlank { "UTC" }.take(64)
            val country = prefs.country.ifBlank { "International" }.take(80)
            val payload = JSONObject()
                .put("notificationsEnabled", prefs.notificationsEnabled)
                .put("messageNotifications", prefs.messageNotifications)
                .put("announcementNotifications", prefs.announcementNotifications)
                .put("birthdayNotifications", prefs.birthdayNotifications)
                .put("eventNotifications", prefs.eventNotifications)
                .put("calendarNotifications", prefs.calendarNotifications)
                .put("calendarReminderMinutes", prefs.calendarReminderMinutes.coerceIn(5L, 1440L))
            prefs.lastDailyCheckInDate?.let { payload.put("lastDailyCheckInDate", it.take(10)) }
            prefs.lastDailyMood?.let { payload.put("lastDailyMood", it.take(40)) }
            SupabaseRestClient(auth).upsert(
                "user_preferences",
                JSONObject()
                    .put("user_id", uid)
                    .put("theme_mode", theme)
                    .put("time_zone_id", timeZone)
                    .put("country", country)
                    .put("payload", payload),
                onConflict = "user_id"
            )
            val sync = SupabaseProfileSync.sync(
                auth,
                JSONObject()
                    .put("themeMode", theme)
                    .put("timeZoneId", timeZone)
                    .put("country", country)
            )
            if (sync.isFailure) return Result.failure(sync.exceptionOrNull()!!)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- QR MEMBERSHIP VERIFICATION ---

    suspend fun fetchVerificationToken(token: String): Result<VerificationTokenRecord?> =
        SupabaseProfileSync.fetchVerificationToken(auth, token)
    suspend fun syncVerificationTokenForUser(profile: UserProfile): Result<String> {
        val uid = profile.userId.ifBlank { requireUserId() }
        return SupabaseProfileSync.syncVerificationToken(auth, uid)
    }
    private fun String.toInstantOrNull(): java.time.Instant? {
        val raw = trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            ?: return null
        val normalized = raw
            .replaceFirst(Regex("^(\\d{4}-\\d{2}-\\d{2}) "), "$1T")
            .replace(Regex("([+-]\\d{2})$"), "$1:00")
        return runCatching { java.time.Instant.parse(normalized) }.getOrNull()
            ?: runCatching { java.time.OffsetDateTime.parse(normalized).toInstant() }.getOrNull()
    }

    private fun String.toTimestampOrNull(): com.google.firebase.Timestamp? =
        toInstantOrNull()?.let {
            com.google.firebase.Timestamp(java.util.Date.from(it))
        }

    // --- BIRTHDAYS ---

    fun observeBirthdays(uid: String): Flow<List<BirthdayRecord>> {
        val client = SupabaseRestClient(auth)
        return observeRealtimeCollection(listOf(RealtimeSubscription("birthdays"))) {
            require(requireUserId() == uid) { "Please sign in to view birthdays." }
            val rows = client.select(
                "birthdays",
                filters = mapOf("hidden" to "eq.false"),
                order = "month.asc,day.asc",
                limit = 1000
            )
            buildList {
                for (index in 0 until rows.length()) {
                    val row = rows.optJSONObject(index) ?: continue
                    val payload = row.optJSONObject("payload") ?: JSONObject()
                    add(
                        BirthdayRecord(
                            id = row.optString("user_id"),
                            userId = row.optString("user_id"),
                            empyrScreenName = payload.optString("empyrScreenName"),
                            avatarInitials = payload.optString("avatarInitials", "EM"),
                            photoData = payload.optString("photoData").takeIf { it.isNotBlank() },
                            month = row.optLong("month", 1L),
                            day = row.optLong("day", 1L),
                            hidden = row.optBoolean("hidden", false),
                            createdAt = row.optString("created_at").toTimestampOrNull(),
                            updatedAt = row.optString("updated_at").toTimestampOrNull()
                        )
                    )
                }
            }.sortedWith(compareBy({ it.month }, { it.day }))
        }
    }

    fun observeBirthdayGreetings(recipientUid: String): Flow<List<BirthdayGreeting>> {
        val client = SupabaseRestClient(auth)
        return observeRealtimeCollection(
            listOf(RealtimeSubscription("birthday_greetings", "recipient_uid=eq.$recipientUid"))
        ) {
            val ownerUid = requireUserId()
            require(ownerUid == recipientUid) { "You can only view your own birthday greetings." }
            val rows = client.select(
                "birthday_greetings",
                filters = mapOf("recipient_uid" to "eq.$recipientUid"),
                order = "created_at.desc",
                limit = 500
            )
            buildList {
                for (index in 0 until rows.length()) {
                    val row = rows.optJSONObject(index) ?: continue
                    val payload = row.optJSONObject("payload") ?: JSONObject()
                    add(
                        BirthdayGreeting(
                            id = row.optString("id"),
                            recipientUid = row.optString("recipient_uid"),
                            senderUid = row.optString("sender_uid"),
                            senderScreenName = payload.optString("senderScreenName"),
                            message = payload.optString("message"),
                            year = payload.optLong("year", 2026L),
                            createdAt = row.optString("created_at").toTimestampOrNull()
                        )
                    )
                }
            }
        }
    }

    suspend fun upsertOwnBirthday(
        screenName: String,
        initials: String,
        month: Long,
        day: Long,
        hidden: Boolean
    ): Result<Unit> {
        val uid = requireUserId()
        return try {
            val safeMonth = month.coerceIn(1L, 12L)
            val safeDay = day.coerceIn(1L, 31L)
            val safeName = screenName.trim().take(100)
            val safeInitials = initials.trim().take(4).ifBlank { "EM" }
            SupabaseRestClient(auth).upsert(
                "birthdays",
                JSONObject()
                    .put("user_id", uid)
                    .put("month", safeMonth)
                    .put("day", safeDay)
                    .put("hidden", hidden)
                    .put(
                        "payload",
                        JSONObject()
                            .put("empyrScreenName", safeName)
                            .put("avatarInitials", safeInitials)
                            .put("birthdayMonth", safeMonth)
                            .put("birthdayDay", safeDay)
                            .put("hideBirthday", hidden)
                    ),
                onConflict = "user_id"
            )
            val sync = SupabaseProfileSync.sync(
                auth,
                JSONObject()
                    .put("displayName", safeName)
                    .put("empyrScreenName", safeName)
                    .put("avatarInitials", safeInitials)
                    .put("birthdayMonth", safeMonth)
                    .put("birthdayDay", safeDay)
                    .put("hideBirthday", hidden)
            )
            if (sync.isFailure) return Result.failure(sync.exceptionOrNull()!!)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendBirthdayGreeting(
        recipientUid: String,
        recipientScreenName: String,
        senderScreenName: String,
        senderInitials: String,
        senderPhotoData: String?,
        message: String,
        year: Long
    ): Result<Unit> {
        val uid = requireUserId()
        val greetingId = "bg_${shortId()}"
        val postId = "post_${shortId()}"
        val cleanRecipientName = recipientScreenName.trim().take(100)
        val cleanSenderName = senderScreenName.trim().take(100)
        val cleanMessage = message.trim().ifBlank { "Happy Birthday from EMPYR INTERNATIONAL!" }.take(400)
        val client = SupabaseRestClient(auth)
        var postCreated = false
        return try {
            require(recipientUid.isNotBlank()) { "Birthday recipient is required." }
            require(cleanRecipientName.isNotBlank()) { "Birthday recipient name is unavailable." }

            // Publish the wish as a normal feed post authored by the sender.
            client.insert(
                "community_posts",
                JSONObject()
                    .put("id", postId)
                    .put("author_uid", uid)
                    .put("status", "PUBLISHED")
                    .put(
                        "payload",
                        JSONObject()
                            .put("authorUid", uid)
                            .put("authorScreenName", cleanSenderName)
                            .put("authorInitials", senderInitials.trim().take(4).ifBlank { "EM" })
                            .put("authorPhotoData", senderPhotoData ?: JSONObject.NULL)
                            .put("caption", "Birthday Wish\nTo: $cleanRecipientName\n$cleanMessage")
                            .put("postType", "BIRTHDAY_WISH")
                            .put("recipientUid", recipientUid)
                            .put("recipientScreenName", cleanRecipientName)
                            .put("imageIds", org.json.JSONArray())
                            .put("aspectRatio", 1.0)
                            .put("likesCount", 0)
                            .put("commentsCount", 0)
                            .put("viewsCount", 0)
                            .put("reactions", JSONObject())
                    )
            )
            postCreated = true

            // Keep the birthday greeting record so the existing recipient notification
            // pipeline can alert the celebrant; include the exact feed post ID for routing.
            client.insert(
                "birthday_greetings",
                JSONObject()
                    .put("id", greetingId)
                    .put("sender_uid", uid)
                    .put("recipient_uid", recipientUid)
                    .put(
                        "payload",
                        JSONObject()
                            .put("senderScreenName", cleanSenderName)
                            .put("message", cleanMessage)
                            .put("recipientScreenName", cleanRecipientName)
                            .put("postId", postId)
                            .put("year", year)
                    )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            if (postCreated) runCatching {
                client.delete("community_posts", mapOf("id" to "eq.$postId", "author_uid" to "eq.$uid"))
            }
            throw e
        } catch (e: Exception) {
            if (postCreated) runCatching {
                client.delete("community_posts", mapOf("id" to "eq.$postId", "author_uid" to "eq.$uid"))
            }
            Result.failure(e)
        }
    }

    // --- EMPYR COMMUNITY PHOTO FEED ---

    fun observeCommunityPosts(uid: String): Flow<List<CommunityPost>> {
        val client = SupabaseRestClient(auth)
        return observeRealtimeCollection(
            listOf(
                RealtimeSubscription("community_posts", "status=eq.PUBLISHED"),
                RealtimeSubscription("community_post_likes", "user_id=eq.$uid")
            )
        ) {
            val ownerUid = requireUserId()
            require(ownerUid == uid) { "Please sign in to view the community feed." }
            val rows = client.select(
                "community_posts",
                filters = mapOf("status" to "eq.PUBLISHED"),
                order = "created_at.desc",
                limit = 500
            )
            val likedRows = client.select(
                "community_post_likes",
                filters = mapOf("user_id" to "eq.$uid"),
                select = "post_id",
                limit = 1000
            )
            val likedPostIds = buildSet {
                for (likeIndex in 0 until likedRows.length()) {
                    likedRows.optJSONObject(likeIndex)?.optString("post_id")
                        ?.takeIf { it.isNotBlank() }?.let(::add)
                }
            }
            buildList {
                for (index in 0 until rows.length()) {
                    val row = rows.optJSONObject(index) ?: continue
                    val payload = row.optJSONObject("payload") ?: JSONObject()
                    val imageIdsJson = payload.optJSONArray("imageIds") ?: org.json.JSONArray()
                    val imageIds = buildList {
                        for (imageIndex in 0 until imageIdsJson.length()) {
                            imageIdsJson.optString(imageIndex).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                    add(
                        CommunityPost(
                            id = row.optString("id"),
                            authorUid = row.optString("author_uid"),
                            authorScreenName = payload.optString("authorScreenName"),
                            authorInitials = payload.optString("authorInitials", "EM"),
                            authorPhotoData = payload.optString("authorPhotoData").takeIf { it.isNotBlank() },
                            caption = payload.optString("caption"),
                            imageIds = imageIds,
                            aspectRatio = payload.optDouble("aspectRatio", 1.0),
                            likesCount = payload.optLong("likesCount", 0L),
                            isLikedByCurrentUser = row.optString("id") in likedPostIds,
                            commentsCount = payload.optLong("commentsCount", 0L),
                            viewsCount = payload.optLong("viewsCount", 0L),
                            reactions = payload.optJSONObject("reactions").toStringMap(),
                            status = row.optString("status", "PUBLISHED"),
                            createdAt = row.optString("created_at").toTimestampOrNull(),
                            updatedAt = row.optString("updated_at").toTimestampOrNull()
                        )
                    )
                }
            }
        }
    }

    suspend fun fetchCommunityImage(imageId: String): CommunityImage? {
        return try {
            val rows = SupabaseRestClient(auth).select(
                "community_images",
                filters = mapOf("id" to "eq.$imageId"),
                limit = 1
            )
            val row = rows.optJSONObject(0) ?: return null
            val payload = row.optJSONObject("payload") ?: JSONObject()
            CommunityImage(
                id = row.optString("id"),
                ownerUid = row.optString("owner_uid"),
                imageBase64 = payload.optString("imageBase64"),
                aspectRatio = payload.optDouble("aspectRatio", 1.0),
                createdAt = row.optString("created_at").toTimestampOrNull()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun createCommunityPost(
        authorScreenName: String,
        authorInitials: String,
        authorPhotoData: String?,
        caption: String,
        images: List<Pair<String, Float>>,
        onProgress: (Int) -> Unit = {}
    ): Result<CommunityPost> {
        val uid = requireUserId()
        val postId = "post_${shortId()}"
        val client = SupabaseRestClient(auth)
        val uploadedImageIds = mutableListOf<String>()
        return try {
            require(caption.isNotBlank() || images.isNotEmpty()) { "Write a message or select at least one photo." }
            onProgress(1)
            images.take(5).forEachIndexed { index, (base64, ratio) ->
                require(base64.isNotBlank()) { "One of the selected photos is empty." }
                val imageId = "img_${shortId()}"
                val safeRatio = ratio.toDouble().coerceIn(0.4, 3.0)
                client.insert(
                    "community_images",
                    JSONObject()
                        .put("id", imageId)
                        .put("owner_uid", uid)
                        .put(
                            "payload",
                            JSONObject()
                                .put("ownerUid", uid)
                                .put("imageBase64", base64)
                                .put("aspectRatio", safeRatio)
                        ),
                    onProgress = { itemProgress ->
                        val overall = (((index + itemProgress / 100.0) / images.take(5).size) * 95.0)
                            .toInt().coerceIn(1, 95)
                        onProgress(overall)
                    }
                )
                uploadedImageIds.add(imageId)
            }
            if (images.isEmpty()) onProgress(35)
            val firstRatio = images.firstOrNull()?.second?.toDouble()?.coerceIn(0.4, 3.0) ?: 1.0
            client.insert(
                "community_posts",
                JSONObject()
                    .put("id", postId)
                    .put("author_uid", uid)
                    .put("status", "PUBLISHED")
                    .put(
                        "payload",
                        JSONObject()
                            .put("authorUid", uid)
                            .put("authorScreenName", authorScreenName.trim().take(100))
                            .put("authorInitials", authorInitials.trim().take(4).ifBlank { "EM" })
                            .put("authorPhotoData", authorPhotoData ?: JSONObject.NULL)
                            .put("caption", caption.trim().take(1500))
                            .put("imageIds", org.json.JSONArray(uploadedImageIds))
                            .put("aspectRatio", firstRatio)
                            .put("likesCount", 0)
                            .put("commentsCount", 0)
                            .put("viewsCount", 0)
                    ),
                onProgress = { percent ->
                    onProgress(35 + (percent * 65 / 100).coerceIn(1, 65))
                }
            )
            onProgress(100)
            Result.success(
                CommunityPost(
                    id = postId,
                    authorUid = uid,
                    authorScreenName = authorScreenName.trim().take(100),
                    authorInitials = authorInitials.trim().take(4).ifBlank { "EM" },
                    authorPhotoData = authorPhotoData,
                    caption = caption.trim().take(1500),
                    imageIds = uploadedImageIds.toList(),
                    aspectRatio = firstRatio,
                    createdAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            uploadedImageIds.forEach { imageId ->
                runCatching { client.delete("community_images", mapOf("id" to "eq.$imageId")) }
            }
            throw e
        } catch (e: Exception) {
            uploadedImageIds.forEach { imageId ->
                runCatching { client.delete("community_images", mapOf("id" to "eq.$imageId")) }
            }
            Result.failure(e)
        }
    }

    suspend fun updatePostCaption(postId: String, caption: String): Result<Unit> {
        val uid = requireUserId()
        return try {
            require(postId.isNotBlank()) { "Post not found." }
            val client = SupabaseRestClient(auth)
            val rows = client.select("community_posts", mapOf("id" to "eq.$postId", "author_uid" to "eq.$uid"), limit = 1)
            val row = rows.optJSONObject(0) ?: throw IllegalStateException("You can only edit your own post.")
            val payload = row.optJSONObject("payload") ?: JSONObject()
            payload.put("caption", caption.trim().take(1500))
            val updated = client.update(
                "community_posts",
                mapOf("id" to "eq.$postId", "author_uid" to "eq.$uid"),
                JSONObject().put("payload", payload).put("updated_at", java.time.Instant.now().toString())
            )
            if (updated.length() == 0) throw IllegalStateException("The post could not be updated.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCommunityPost(postId: String): Result<Unit> {
        val uid = requireUserId()
        return try {
            val deleted = SupabaseRestClient(auth).delete(
                "community_posts",
                mapOf("id" to "eq.$postId", "author_uid" to "eq.$uid")
            )
            if (deleted.length() == 0) throw IllegalStateException("You can only delete your own post.")
            // The database delete trigger removes unreferenced images atomically with this row.
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    suspend fun toggleCommunityPostReaction(postId: String, emoji: String): Result<Unit> =
        toggleCommunityReaction("toggle_empyr_community_post_reaction", "p_post_id", postId, emoji)

    suspend fun toggleCommunityCommentReaction(commentId: String, emoji: String): Result<Unit> =
        toggleCommunityReaction("toggle_empyr_community_comment_reaction", "p_comment_id", commentId, emoji)

    private suspend fun toggleCommunityReaction(functionName: String, idParameter: String, itemId: String, emoji: String): Result<Unit> {
        requireUserId()
        if (itemId.isBlank() || emoji.isBlank() || emoji.length > 64 || emoji.any { it.isWhitespace() }) {
            return Result.failure(IllegalArgumentException("Please choose a valid emoji reaction."))
        }
        return try {
            SupabaseRestClient(auth).rpc(
                functionName,
                JSONObject().put(idParameter, itemId).put("p_emoji", emoji)
            )
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }

    suspend fun toggleLike(post: CommunityPost): Result<Boolean> {
        requireUserId()
        return try {
            require(post.id.isNotBlank()) { "Post not found." }
            val response = SupabaseRestClient(auth).rpc(
                "toggle_empyr_community_post_like",
                JSONObject().put("p_post_id", post.id)
            )
            Result.success(response.optBoolean("liked"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeComments(uid: String, postId: String): Flow<List<CommunityComment>> {
        require(postId.isNotBlank()) { "Post not found." }
        val client = SupabaseRestClient(auth)
        return observeRealtimeCollection(
            listOf(RealtimeSubscription("community_post_comments", "post_id=eq.$postId"))
        ) {
            require(requireUserId() == uid) { "Please sign in to view comments." }
            val rows = client.select(
                "community_post_comments",
                filters = mapOf("post_id" to "eq.$postId"),
                order = "created_at.asc",
                limit = 500
            )
            buildList {
                for (index in 0 until rows.length()) {
                    val row = rows.optJSONObject(index) ?: continue
                    val payload = row.optJSONObject("payload") ?: JSONObject()
                    add(
                        CommunityComment(
                            id = row.optString("id"),
                            postId = row.optString("post_id"),
                            authorUid = row.optString("author_uid"),
                            authorScreenName = payload.optString("authorScreenName"),
                            authorInitials = payload.optString("authorInitials", "EM"),
                            authorPhotoData = payload.optString("authorPhotoData").takeIf { it.isNotBlank() },
                            body = payload.optString("body"),
                            reactions = payload.optJSONObject("reactions").toStringMap(),
                            createdAt = row.optString("created_at").toTimestampOrNull()
                                ?: payload.optString("createdAt").takeIf { it.isNotBlank() }?.toTimestampOrNull()
                        )
                    )
                }
            }
        }
    }

    suspend fun addComment(post: CommunityPost, authorScreenName: String, authorInitials: String, authorPhotoData: String?, body: String): Result<CommunityComment> {
        val uid = requireUserId()
        val clean = body.trim().take(600)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Comment cannot be empty."))
        val id = "cmt_${shortId()}"
        val createdAt = java.time.Instant.now()
        return try {
            SupabaseRestClient(auth).insert(
                "community_post_comments",
                JSONObject()
                    .put("id", id).put("post_id", post.id).put("author_uid", uid)
                    .put("created_at", createdAt.toString())
                    .put("payload", JSONObject()
                        .put("authorScreenName", authorScreenName.trim().take(100))
                        .put("authorInitials", authorInitials.trim().take(4).ifBlank { "EM" })
                        .put("authorPhotoData", authorPhotoData ?: JSONObject.NULL)
                        .put("body", clean).put("createdAt", createdAt.toString()))
            )
            Result.success(CommunityComment(
                id = id, postId = post.id, authorUid = uid,
                authorScreenName = authorScreenName.trim().take(100),
                authorInitials = authorInitials.trim().take(4).ifBlank { "EM" },
                authorPhotoData = authorPhotoData, body = clean,
                createdAt = com.google.firebase.Timestamp(java.util.Date.from(createdAt))
            ))
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }

    suspend fun editOwnComment(comment: CommunityComment, body: String): Result<Unit> {
        val uid = requireUserId()
        val clean = body.trim().take(600)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Comment cannot be empty."))
        return try {
            require(comment.authorUid == uid) { "You can only edit your own comments." }
            val client = SupabaseRestClient(auth)
            val existingRows = client.select(
                "community_post_comments",
                mapOf("id" to "eq.${comment.id}", "author_uid" to "eq.$uid"),
                limit = 1
            )
            val existingRow = existingRows.optJSONObject(0)
                ?: throw IllegalStateException("You can only edit your own comments.")
            val payload = existingRow.optJSONObject("payload") ?: JSONObject()
            // Update only the body so existing emoji reactions and any future
            // payload fields are preserved when a comment is edited.
            payload.put("body", clean)
            val rows = client.update(
                "community_post_comments",
                mapOf("id" to "eq.${comment.id}", "author_uid" to "eq.$uid"),
                JSONObject().put("payload", payload)
            )
            require(rows.length() > 0) { "Comment could not be updated. Please try again." }
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }

    suspend fun deleteOwnComment(comment: CommunityComment): Result<Unit> {
        val uid = requireUserId()
        return try {
            require(comment.authorUid == uid) { "You can only delete your own comments." }
            val rows = SupabaseRestClient(auth).delete("community_post_comments",
                mapOf("id" to "eq.${comment.id}", "author_uid" to "eq.$uid"))
            require(rows.length() > 0) { "Comment could not be deleted. Please try again." }
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }

    private fun JSONObject?.toStringMap(): Map<String, String> {
        val source = this ?: JSONObject()
        return buildMap {
            val keys = source.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = source.optString(key)
                if (key.isNotBlank() && value.isNotBlank() && !value.equals("null", ignoreCase = true)) put(key, value)
            }
        }
    }

    // --- PRIVATE MESSAGING (APPROVED MEMBERS ONLY; ENFORCED BY RULES) ---

    fun observeConversations(uid: String): Flow<List<Conversation>> = kotlinx.coroutines.flow.channelFlow {
        require(requireUserId() == uid) { "Please sign in to view conversations." }
        val client = SupabaseRestClient(auth)
        val realtimeConnected = kotlinx.coroutines.flow.MutableStateFlow(false)

        suspend fun loadConversations(): List<Conversation> {
            val participantRows = client.select(
                "conversation_participants",
                mapOf("user_id" to "eq.$uid"),
                limit = 1000
            )
            val participantById = buildMap {
                for (i in 0 until participantRows.length()) {
                    val row = participantRows.optJSONObject(i) ?: continue
                    val id = row.optString("conversation_id")
                    if (id.isNotBlank()) put(id, row)
                }
            }
            val ids = participantById.keys.toList()
            if (ids.isEmpty()) return emptyList()
            val rows = client.select(
                "conversations",
                filters = mapOf("id" to "in.(${ids.joinToString(",")})"),
                order = "last_message_at.desc",
                limit = 1000
            )
            return buildList {
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val p = row.optJSONObject("payload") ?: JSONObject()
                    val participant = participantById[row.optString("id")] ?: continue
                    fun stringList(key: String): List<String> {
                        val array = p.optJSONArray(key) ?: org.json.JSONArray()
                        return buildList {
                            for (j in 0 until array.length()) {
                                array.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                            }
                        }
                    }
                    fun stringMap(key: String): Map<String, String> {
                        val obj = p.optJSONObject(key) ?: JSONObject()
                        return buildMap {
                            val keys = obj.keys()
                            while (keys.hasNext()) {
                                val keyName = keys.next()
                                put(keyName, obj.optString(keyName))
                            }
                        }
                    }
                    fun longMap(key: String): Map<String, Long> {
                        val obj = p.optJSONObject(key) ?: JSONObject()
                        return buildMap {
                            val keys = obj.keys()
                            while (keys.hasNext()) {
                                val keyName = keys.next()
                                put(keyName, obj.optLong(keyName))
                            }
                        }
                    }
                    // The participant row is the sole source of truth for this account's deletion state.
                    // Ignore legacy shared payload.deletedFor values so one member cannot hide a chat for another.
                    val deleted = mutableSetOf<String>()
                    val archived = stringList("archivedFor").toMutableSet()
                    val pinned = stringList("pinnedFor").toMutableSet()
                    if (participant.optBoolean("deleted_for")) deleted.add(uid) else deleted.remove(uid)
                    if (participant.optBoolean("archived")) archived.add(uid) else archived.remove(uid)
                    if (participant.optBoolean("pinned")) pinned.add(uid) else pinned.remove(uid)
                    val unread = longMap("unreadCounts").toMutableMap()
                    if (!unread.containsKey(uid)) unread[uid] = participant.optLong("unread_count", 0L)
                    val lastMessageAtRaw = row.optString("last_message_at")
                    val historyVisibleFromRaw = participant.optString("history_visible_from")
                        .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                    val lastMessageIsBeforeReset = historyVisibleFromRaw != null &&
                        lastMessageAtRaw.toInstantOrNull()?.let { lastMessageInstant ->
                            historyVisibleFromRaw.toInstantOrNull()?.let { historyCutoff ->
                                !lastMessageInstant.isAfter(historyCutoff)
                            }
                        } == true
                    add(Conversation(
                        id = row.optString("id"), isGroup = row.optBoolean("is_group", p.optBoolean("isGroup", false)),
                        groupName = p.optString("groupName").takeIf { it.isNotBlank() },
                        groupPhotoData = p.optString("groupPhotoData").takeIf { it.isNotBlank() },
                        createdByUid = row.optString("created_by_uid").takeIf { it.isNotBlank() },
                        participantUids = stringList("participantUids"), participantNames = stringMap("participantNames"),
                        participantInitials = stringMap("participantInitials"), participantPhotos = stringMap("participantPhotos"),
                        lastMessage = if (lastMessageIsBeforeReset) "" else (
                            p.optJSONObject("lastMessageByUid")
                                ?.optString(uid)
                                ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                ?: p.optString("lastMessage")
                        ),
                        lastSenderUid = if (lastMessageIsBeforeReset) "" else p.optString("lastSenderUid"),
                        unreadCounts = unread, readAtByUid = stringMap("readAtByUid"), deletedFor = deleted.toList(), archivedFor = archived.toList(), pinnedFor = pinned.toList(),
                        lastMessageAt = if (lastMessageIsBeforeReset) null else lastMessageAtRaw.toTimestampOrNull(),
                        createdAt = row.optString("created_at").toTimestampOrNull(),
                        updatedAt = row.optString("updated_at").toTimestampOrNull()
                    ))
                }
            }.filter { conversation ->
                uid !in conversation.deletedFor &&
                    (conversation.lastMessage.isNotBlank() && conversation.lastSenderUid.isNotBlank())
            }
                // Collapse legacy duplicate direct threads for the same pair. The direct-chat
                // opener selects the oldest canonical conversation, so keep that same row here.
                .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                .distinctBy { conversation ->
                    if (!conversation.isGroup && conversation.participantUids.size == 2) {
                        conversation.participantUids.sorted().joinToString("|")
                    } else conversation.id
                }
                .sortedWith(compareByDescending<Conversation> { uid in it.pinnedFor }
                    .thenByDescending { it.lastMessageAt?.seconds ?: it.updatedAt?.seconds ?: 0L })
        }

        var pendingReload: kotlinx.coroutines.Job? = null
        fun scheduleConversationReload() {
            pendingReload?.cancel()
            pendingReload = launch {
                // Refresh immediately on the realtime event; do not wait for a polling
                // interval or an artificial debounce before updating the inbox preview.
                send(loadConversations())
            }
        }
        send(loadConversations())
        val realtimeJob = launch {
            realtimeClient.observeChanges(
                listOf(
                    RealtimeSubscription("conversations"),
                    RealtimeSubscription("conversation_participants", "user_id=eq.$uid"),
                    // Message INSERT events must also refresh the inbox preview. RLS
                    // limits visible rows to conversations the current member can access.
                    RealtimeSubscription("chat_messages")
                )
            ).collect { signal ->
                when (signal) {
                    RealtimeSignal.Connected -> {
                        realtimeConnected.value = true
                        scheduleConversationReload()
                    }
                    RealtimeSignal.Changed -> scheduleConversationReload()
                    RealtimeSignal.Disconnected -> realtimeConnected.value = false
                }
            }
        }
        val fallbackJob = launch {
            while (isActive) {
                kotlinx.coroutines.delay(15_000L)
                if (!realtimeConnected.value) send(loadConversations())
            }
        }
        try {
            kotlinx.coroutines.awaitCancellation()
        } finally {
            realtimeJob.cancel()
            fallbackJob.cancel()
            pendingReload?.cancel()
        }
    }
    private fun parseChatMessageRows(rows: org.json.JSONArray, participantNames: JSONObject, currentUserUid: String = ""): List<ChatMessage> {
        fun cleanOptional(value: String): String? =
            value.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        return buildList {
            for (i in rows.length() - 1 downTo 0) {
                val row = rows.optJSONObject(i) ?: continue
                val p = row.optJSONObject("payload") ?: JSONObject()
                val participantArray = p.optJSONArray("participantUids") ?: org.json.JSONArray()
                val participants = buildList {
                    for (j in 0 until participantArray.length()) {
                        participantArray.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
                val senderUid = row.optString("sender_uid")
                val senderName = cleanOptional(p.optString("senderScreenName"))
                    ?: cleanOptional(participantNames.optString(senderUid))
                    ?: "Member"
                add(ChatMessage(
                    id = row.optString("id"), conversationId = row.optString("conversation_id"),
                    participantUids = participants, senderUid = senderUid,
                    senderScreenName = senderName,
                    body = p.optJSONObject("displayTextByUid")
                        ?.optString(currentUserUid)
                        ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                        ?: row.optString("body"),
                    isSystemEvent = p.optString("messageType").equals("SYSTEM", ignoreCase = true),
                    systemEventType = cleanOptional(p.optString("systemEventType")),
                    imageBase64 = cleanOptional(p.optString("imageBase64")),
                    imageGroupId = cleanOptional(p.optString("imageGroupId")),
                    replyToMessageId = cleanOptional(p.optString("replyToMessageId")),
                    replyToSenderUid = cleanOptional(p.optString("replyToSenderUid")),
                    replyToSenderScreenName = cleanOptional(p.optString("replyToSenderScreenName")),
                    replyToBody = cleanOptional(p.optString("replyToBody")),
                    mentionedNames = run {
                        val o = p.optJSONObject("mentionedNames") ?: JSONObject()
                        buildMap {
                            val keys = o.keys()
                            while (keys.hasNext()) {
                                val key = keys.next()
                                val name = o.optString(key)
                                if (name.isNotBlank() && !name.equals("null", ignoreCase = true)) put(key, name)
                            }
                        }
                    },
                    reactions = run {
                        val o = p.optJSONObject("reactions") ?: JSONObject()
                        buildMap {
                            val keys = o.keys()
                            while (keys.hasNext()) {
                                val key = keys.next()
                                val emoji = o.optString(key)
                                if (key.isNotBlank() && emoji.isNotBlank() && !emoji.equals("null", ignoreCase = true)) put(key, emoji)
                            }
                        }
                    },
                    isPinned = p.optBoolean("isPinned", false),
                    pinnedByUid = cleanOptional(p.optString("pinnedByUid")),
                    createdAt = row.optString("created_at").toTimestampOrNull(),
                    editedAt = row.optString("edited_at").toTimestampOrNull()
                ))
            }
        }
    }

    suspend fun fetchOlderMessages(uid: String, convId: String, beforeCreatedAt: String): List<ChatMessage> {
        require(requireUserId() == uid) { "Please sign in to view messages." }
        require(convId.matches(Regex("^[a-zA-Z0-9_-]{1,128}$"))) { "Conversation not found." }
        require(beforeCreatedAt.isNotBlank() && beforeCreatedAt.length <= 64) { "Invalid message cursor." }
        val client = SupabaseRestClient(auth)
        val conversation = client.select(
            "conversations",
            mapOf("id" to "eq.$convId"),
            select = "id,payload",
            limit = 1
        ).optJSONObject(0) ?: return emptyList()
        val payload = conversation.optJSONObject("payload") ?: JSONObject()
        val participantNames = payload.optJSONObject("participantNames") ?: JSONObject()
        // A removed group member keeps their participant record so they can read
        // messages from their membership periods. The message-level RLS policy
        // decides which individual messages are visible; current membership alone
        // must not block access to pre-removal history.
        val participant = client.select(
            "conversation_participants",
            mapOf("conversation_id" to "eq.$convId", "user_id" to "eq.$uid"),
            select = "history_visible_from",
            limit = 1
        ).optJSONObject(0) ?: return emptyList()
        val historyVisibleFrom = participant.optString("history_visible_from")
            .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        val rows = client.select(
            "chat_messages",
            buildMap {
                put("conversation_id", "eq.$convId")
                put("created_at", "lt.$beforeCreatedAt")
                historyVisibleFrom?.let { put("and", "(created_at.gte.$it)") }
            },
            order = "created_at.desc",
            limit = 100
        )
        return parseChatMessageRows(rows, participantNames, uid)
    }

    fun observeMessages(uid: String, convId: String): Flow<List<ChatMessage>> = kotlinx.coroutines.flow.channelFlow {
        val client = SupabaseRestClient(auth)
        val realtimeConnected = kotlinx.coroutines.flow.MutableStateFlow(false)

        suspend fun loadMessages(): List<ChatMessage> {
            val conversation = client.select("conversations", mapOf("id" to "eq.$convId"), select = "id,payload", limit = 1)
            if (conversation.length() == 0) return emptyList()
            val conversationPayload = conversation.optJSONObject(0)?.optJSONObject("payload") ?: JSONObject()
            val participantNames = conversationPayload.optJSONObject("participantNames") ?: JSONObject()
            val participant = client.select(
                "conversation_participants",
                mapOf("conversation_id" to "eq.$convId", "user_id" to "eq.$uid"),
                select = "history_visible_from",
                limit = 1
            ).optJSONObject(0)
            val historyVisibleFrom = participant?.optString("history_visible_from")
                ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            val rows = client.select(
                "chat_messages",
                buildMap {
                    put("conversation_id", "eq.$convId")
                    historyVisibleFrom?.let { put("created_at", "gte.$it") }
                },
                order = "created_at.desc",
                limit = 40
            )
            return parseChatMessageRows(rows, participantNames, uid)
        }

        // Keep chat loading responsive: opening a thread gets 15 seconds;
        // realtime and fallback refreshes get 10 seconds each.
        suspend fun loadInitialMessagesWithTimeout(): List<ChatMessage> =
            kotlinx.coroutines.withTimeout(15_000L) { loadMessages() }

        suspend fun refreshMessagesWithTimeout(): List<ChatMessage> =
            kotlinx.coroutines.withTimeout(10_000L) { loadMessages() }

        var pendingReload: kotlinx.coroutines.Job? = null
        fun scheduleMessageReload() {
            pendingReload?.cancel()
            pendingReload = launch {
                kotlinx.coroutines.delay(50L)
                try {
                    val messages = refreshMessagesWithTimeout()
                    setMessageLoadError(convId, null)
                    send(messages)
                } catch (timeout: kotlinx.coroutines.TimeoutCancellationException) {
                    setMessageLoadError(convId, IllegalStateException("Loading messages timed out. Please try again."))
                    Log.w("EmpyrMessaging", "Realtime message reload timed out", timeout)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    setMessageLoadError(convId, error)
                    Log.w("EmpyrMessaging", "Realtime message reload failed", error)
                }
            }
        }

        // Subscribe immediately, but keep subscription failures isolated from the
        // initial history load so a Realtime problem cannot cancel the chat screen.
        val realtimeJob = launch {
            try {
                realtimeClient.observeChanges(
                    listOf(
                        RealtimeSubscription("conversations", "id=eq.$convId"),
                        RealtimeSubscription("chat_messages", "conversation_id=eq.$convId")
                    )
                ).collect { signal ->
                    when (signal) {
                        RealtimeSignal.Connected -> {
                            realtimeConnected.value = true
                            scheduleMessageReload()
                        }
                        RealtimeSignal.Changed -> scheduleMessageReload()
                        RealtimeSignal.Disconnected -> realtimeConnected.value = false
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("EmpyrMessaging", "Realtime subscription failed; polling will continue", error)
                realtimeConnected.value = false
            }
        }

        val initialLoadJob = launch {
            try {
                require(requireUserId() == uid) { "Please sign in to view messages." }
                require(convId.matches(Regex("^[a-zA-Z0-9_-]{1,128}$"))) { "Conversation not found." }
                val messages = loadInitialMessagesWithTimeout()
                setMessageLoadError(convId, null)
                send(messages)
            } catch (timeout: kotlinx.coroutines.TimeoutCancellationException) {
                setMessageLoadError(convId, IllegalStateException("Messages took too long to load. Please retry."))
                Log.w("EmpyrMessaging", "Initial message load timed out", timeout)
                send(emptyList())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                setMessageLoadError(convId, error)
                Log.w("EmpyrMessaging", "Initial message load failed", error)
                // Emit a terminal initial snapshot even on failure. This flips the
                // ViewModel's loaded flag so the UI can show the error instead of
                // spinning forever.
                send(emptyList())
            }
        }

        val fallbackJob = launch {
            while (isActive) {
                kotlinx.coroutines.delay(15_000L)
                if (!realtimeConnected.value) {
                    try {
                        val messages = refreshMessagesWithTimeout()
                        setMessageLoadError(convId, null)
                        send(messages)
                    } catch (timeout: kotlinx.coroutines.TimeoutCancellationException) {
                        setMessageLoadError(convId, IllegalStateException("Loading messages timed out. Please try again."))
                        Log.w("EmpyrMessaging", "Message refresh timed out", timeout)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        setMessageLoadError(convId, error)
                        Log.w("EmpyrMessaging", "Message refresh failed", error)
                    }
                }
            }
        }

        try {
            kotlinx.coroutines.awaitCancellation()
        } finally {
            initialLoadJob.cancel()
            realtimeJob.cancel()
            fallbackJob.cancel()
            pendingReload?.cancel()
        }
    }

    suspend fun openOrCreateConversation(
        myUid: String, myScreenName: String, myInitials: String, otherUid: String, otherScreenName: String,
        otherInitials: String, myPhotoData: String? = null, otherPhotoData: String? = null
    ): Result<String> {
        if (otherUid.isBlank() || otherUid == myUid || myUid != auth.currentUser?.uid) {
            return Result.failure(IllegalArgumentException("Select another approved member to message."))
        }
        val uids = listOf(myUid, otherUid).sorted()
        val baseId = "conv_${uids[0].take(16)}_${uids[1].take(16)}"
        return try {
            val client = SupabaseRestClient(auth)
            // Load direct conversations first, then compare participant UIDs locally.
            // PostgREST JSON-array containment filters can miss legacy payloads when their
            // array shape/order differs, which previously caused a second DM row to be created.
            val rows = client.select(
                "conversations",
                filters = mapOf("is_group" to "eq.false"),
                order = "created_at.asc",
                limit = 1000
            )
            val matchingDirectConversations = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
                .filter { row ->
                    val payload = row.optJSONObject("payload") ?: JSONObject()
                    val participants = payload.optJSONArray("participantUids") ?: org.json.JSONArray()
                    val participantSet = (0 until participants.length()).map { participants.optString(it) }.toSet()
                    !row.optBoolean("is_group") && participantSet == uids.toSet()
                }
            // Prefer the original shared conversation ID, so an existing per-user
            // deletion tombstone is resumed instead of creating another inbox thread.
            val existing = matchingDirectConversations.minByOrNull { row ->
                row.optString("created_at").ifBlank { "9999-12-31T23:59:59Z" }
            }
            val conversationId = if (existing != null) {
                existing.optString("id")
            } else {
                val draft = client.select("conversations", mapOf("id" to "eq.$baseId"), limit = 1).optJSONObject(0)
                val p = draft?.optJSONObject("payload") ?: JSONObject()
                val participants = p.optJSONArray("participantUids") ?: org.json.JSONArray()
                val participantSet = (0 until participants.length()).map { participants.optString(it) }.toSet()
                val reusable = draft != null && participantSet == uids.toSet()
                if (draft == null || reusable) baseId else "conv_${uids[0].take(12)}_${uids[1].take(12)}_${shortId()}"
            }
            // Restore only this user's inbox visibility while keeping the shared chat ID/history.
            SupabaseProfileSync.ensureDirectConversation(auth, conversationId, uids).getOrThrow()
            Result.success(conversationId)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }
    private suspend fun ensureConversationDocument(conv: Conversation) {
        val uid = requireUserId()
        val client = SupabaseRestClient(auth)
        val existing = client.select("conversations", mapOf("id" to "eq.${conv.id}"), select = "id", limit = 1)
        if (existing.length() > 0) return
        require(!conv.isGroup && !conv.id.startsWith("grp_")) {
            "This group chat could not be found. Please reopen the group."
        }
        require(conv.participantUids.size == 2 && uid in conv.participantUids) {
            "A valid direct conversation is required."
        }
        SupabaseProfileSync.ensureDirectConversation(
            auth, conv.id, conv.participantUids.distinct()
        ).getOrThrow()
    }
    @Suppress("UNUSED_PARAMETER")
    suspend fun createGroupConversation(
        myUid: String, myScreenName: String, myInitials: String, groupName: String,
        groupPhotoBase64: String?, members: List<DirectoryMember>, myPhotoData: String? = null
    ): Result<String> {
        if (myUid != auth.currentUser?.uid) return Result.failure(IllegalStateException("Please sign in again."))
        val cleanName = groupName.trim().take(60)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Please enter a group chat name."))
        val uids = (listOf(myUid) + members.map { it.ownerUid }.filter { it.isNotBlank() && it != myUid })
            .distinct().sorted()
        if (uids.size < 2) return Result.failure(IllegalArgumentException("Select at least one member for the group chat."))
        val convId = "grp_${shortId()}"
        return try {
            SupabaseProfileSync.createGroupConversation(
                auth, convId, cleanName, groupPhotoBase64, uids
            ).getOrThrow()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    suspend fun openOrCreateSelfConversation(): Result<String> {
        return try {
            val uid = requireUserId()
            val selfIdSuffix = java.security.MessageDigest.getInstance("SHA-256")
                .digest(uid.toByteArray(Charsets.UTF_8))
                .take(16)
                .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }
            val conversationId = "self_$selfIdSuffix"
            SupabaseProfileSync.ensureDirectConversation(auth, conversationId, listOf(uid)).getOrThrow()
            Result.success(conversationId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addGroupMembers(convId: String, members: List<DirectoryMember>): Result<Unit> {
        val uid = requireUserId()
        val additions = members.filter { it.ownerUid.isNotBlank() && it.ownerUid != uid }.distinctBy { it.ownerUid }
        if (additions.isEmpty()) return Result.failure(IllegalArgumentException("Select at least one new member."))
        return SupabaseProfileSync.manageGroupMembers(auth, convId, "ADD", additions.map { it.ownerUid })
    }

    suspend fun removeGroupMember(convId: String, targetUid: String): Result<Unit> {
        val callerUid = requireUserId()
        if (targetUid.isBlank() || targetUid == callerUid) {
            return Result.failure(IllegalArgumentException("Select another member to remove."))
        }
        return SupabaseProfileSync.manageGroupMembers(auth, convId, "REMOVE", listOf(targetUid))
    }
    suspend fun updateGroupDetails(convId: String, groupName: String, groupPhotoBase64: String?): Result<Unit> {
        requireUserId()
        val cleanName = groupName.trim().take(60)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Group name cannot be empty."))
        if ((groupPhotoBase64?.length ?: 0) > 600_000) {
            return Result.failure(IllegalArgumentException("Group photo is too large."))
        }
        return try {
            val args = JSONObject()
                .put("p_conversation_id", convId)
                .put("p_group_name", cleanName)
                .put("p_group_photo_data", groupPhotoBase64?.takeIf { it.isNotBlank() } ?: "")
            val result = SupabaseRestClient(auth).rpc("update_empyr_group_details", args)
            if (!result.optBoolean("ok")) {
                throw IllegalStateException("Group details could not be updated.")
            }
            Result.success(Unit)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }
    suspend fun sendMessage(conv: Conversation, senderScreenName: String, body: String, replyTo: ChatMessage? = null, mentionedNames: Map<String, String> = emptyMap(), messageId: String? = null): Result<Unit> {
        val uid = requireUserId()
        val clean = body.trim().take(2000)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        if (replyTo != null && replyTo.conversationId != conv.id) {
            return Result.failure(IllegalArgumentException("You can only reply to a message in this conversation."))
        }
        val msgId = messageId ?: "msg_${shortId()}"
        return try {
            ensureConversationDocument(conv)
            val messagePayload = JSONObject()
                .put("replyToMessageId", replyTo?.id ?: JSONObject.NULL)
                .put("replyToSenderUid", replyTo?.senderUid ?: JSONObject.NULL)
                .put("replyToSenderScreenName", replyTo?.senderScreenName ?: JSONObject.NULL)
                .put("replyToBody", replyTo?.body?.take(300) ?: JSONObject.NULL)
                .put("mentionedNames", JSONObject().apply {
                    mentionedNames.filter { (targetUid, name) ->
                        targetUid.isNotBlank() && targetUid != uid && name.isNotBlank() && name.length <= 100
                    }.forEach { (targetUid, name) -> put(targetUid, name.take(100)) }
                })
            SupabaseProfileSync.sendEmpyrMessage(
                auth, msgId, conv.id, senderScreenName, clean, messagePayload
            ).getOrThrow()
            // send_empyr_message atomically updates the conversation preview,
            // unread counts, and last_message_at in the same database transaction.
            // Avoid a second REST round-trip on the send path.
            Result.success(Unit)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }
    suspend fun editOwnMessage(convId: String, message: ChatMessage, newBody: String): Result<Unit> {
        val uid = requireUserId()
        val clean = newBody.trim().take(2000)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        if (message.isSystemEvent || message.senderUid != uid || message.imageBase64 != null) {
            return Result.failure(IllegalArgumentException("Only your own text messages can be edited."))
        }
        return try {
            val updated = SupabaseRestClient(auth).update("chat_messages",
                mapOf("id" to "eq.${message.id}", "conversation_id" to "eq.$convId", "sender_uid" to "eq.$uid"),
                JSONObject().put("body", clean).put("edited_at", java.time.Instant.now().toString()))
            if (updated.length() == 0) throw IllegalStateException("Message not found or permission denied.")
            // Rebuild the persisted conversation preview from the newest message.
            // This updates inbox previews for every participant, not only the editor.
            refreshConversationPreview(convId)
            Result.success(Unit)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }
    suspend fun toggleMessageReaction(convId: String, message: ChatMessage, emoji: String): Result<Unit> {
        val uid = requireUserId()
        // The full system emoji picker returns multi-code-point sequences too:
        // flags, skin tones, keycaps, family/gender ZWJ sequences, and more.
        // Avoid a brittle hand-maintained allowlist.
        if (emoji.isBlank() || emoji.length > 64 || emoji.any { it.isWhitespace() }) {
            return Result.failure(IllegalArgumentException("Please choose a valid emoji reaction."))
        }
        if (message.conversationId != convId || message.isSystemEvent) {
            return Result.failure(IllegalArgumentException("This message cannot be reacted to."))
        }
        return try {
            SupabaseRestClient(auth).rpc(
                "toggle_empyr_message_reaction",
                JSONObject()
                    .put("p_conversation_id", convId)
                    .put("p_message_id", message.id)
                    .put("p_emoji", emoji)
            )
            Result.success(Unit)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun toggleMessagePin(convId: String, message: ChatMessage): Result<Unit> {
        requireUserId()
        if (message.conversationId != convId || message.isSystemEvent) {
            return Result.failure(IllegalArgumentException("This message cannot be pinned."))
        }
        return try {
            SupabaseRestClient(auth).rpc(
                "toggle_empyr_message_pin",
                JSONObject()
                    .put("p_conversation_id", convId)
                    .put("p_message_id", message.id)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteOwnMessage(convId: String, message: ChatMessage): Result<Unit> {
        val uid = requireUserId()
        if (message.isSystemEvent || message.senderUid != uid) {
            return Result.failure(IllegalArgumentException("You can only delete your own messages."))
        }
        return try {
            val response = SupabaseRestClient(auth).rpc(
                "delete_empyr_message",
                JSONObject()
                    .put("p_conversation_id", convId)
                    .put("p_message_id", message.id)
            )
            if (!response.optBoolean("ok", false)) {
                throw IllegalStateException("Message could not be deleted. Please try again.")
            }
            refreshConversationPreview(convId)
            Result.success(Unit)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }
    private suspend fun refreshConversationPreview(convId: String) {
        val uid = requireUserId()
        val client = SupabaseRestClient(auth)
        val conversationRow = client.select(
            "conversations", mapOf("id" to "eq.$convId"), select = "id,payload", limit = 1
        ).optJSONObject(0) ?: return
        val payload = conversationRow.optJSONObject("payload") ?: JSONObject()
        val participantNames = payload.optJSONObject("participantNames") ?: JSONObject()
        val latestRows = client.select(
            "chat_messages",
            mapOf("conversation_id" to "eq.$convId"),
            order = "created_at.desc",
            limit = 30
        )
        val latestMessages = parseChatMessageRows(latestRows, participantNames, uid)
        // parseChatMessageRows restores the DESC query into chronological ASC order.
        // The newest message is therefore the last item, not the first.
        val latest = latestMessages.lastOrNull()
        val latestRow = latestRows.optJSONObject(0)
        val latestPayload = latestRow?.optJSONObject("payload") ?: JSONObject()
        val latestAt = latest?.createdAt?.toDate()?.toInstant()?.toString()
        val latestImageGroupId = latest?.imageGroupId
        val latestImageCount = if (!latestImageGroupId.isNullOrBlank()) {
            latestMessages.count { it.imageGroupId == latestImageGroupId }
        } else 0
        val previewBody = if (latest?.imageBase64 != null && latestImageCount > 1) "Photos" else latest?.body ?: ""
        // Keep historical per-user event previews for members who are currently removed.
        // A normal message updates only the current participant set; a system event updates
        // only the participants captured in that event's immutable snapshot.
        val lastMessageByUid = payload.optJSONObject("lastMessageByUid")
            ?.let { JSONObject(it.toString()) } ?: JSONObject()
        if (latestPayload.optString("messageType").equals("SYSTEM", ignoreCase = true)) {
            val displayTextByUid = latestPayload.optJSONObject("displayTextByUid")
            if (displayTextByUid != null) {
                val keys = displayTextByUid.keys()
                while (keys.hasNext()) {
                    val uid = keys.next()
                    lastMessageByUid.put(uid, displayTextByUid.optString(uid))
                }
            }
            payload.put("lastMessage", latestRow?.optString("body").orEmpty())
        } else {
            val currentParticipantUids = payload.optJSONArray("participantUids") ?: org.json.JSONArray()
            for (index in 0 until currentParticipantUids.length()) {
                val uid = currentParticipantUids.optString(index)
                if (uid.isNotBlank()) lastMessageByUid.put(uid, previewBody)
            }
            payload.put("lastMessage", previewBody)
        }
        payload.put("lastMessageByUid", lastMessageByUid)
        payload.put("lastSenderUid", latest?.senderUid ?: "")
        val update = JSONObject()
            .put("payload", payload)
            .put("last_message_at", latestAt ?: JSONObject.NULL)
            .put("updated_at", java.time.Instant.now().toString())
        client.update("conversations", mapOf("id" to "eq.$convId"), update)
    }
    suspend fun sendImageMessages(
        conv: Conversation,
        senderScreenName: String,
        imagesBase64: List<String>,
        imageGroupId: String = "imggrp_${shortId()}",
        messageIds: List<String> = imagesBase64.map { "msg_${shortId()}" }
    ): Result<Unit> {
        if (imagesBase64.isEmpty()) return Result.success(Unit)
        if (messageIds.size != imagesBase64.size) {
            return Result.failure(IllegalArgumentException("Image message IDs do not match the selected photos."))
        }
        for ((index, image) in imagesBase64.withIndex()) {
            val result = sendImageMessage(conv, senderScreenName, image, imageGroupId, messageIds[index])
            if (result.isFailure) return result
        }
        return Result.success(Unit)
    }

    suspend fun sendImageMessage(
        conv: Conversation, senderScreenName: String, imageBase64: String,
        imageGroupId: String? = null, messageId: String? = null
    ): Result<Unit> {
        requireUserId()
        val cleanImage = imageBase64.trim()
        if (cleanImage.isEmpty() || cleanImage.length > 360_000) {
            return Result.failure(IllegalArgumentException("Image is too large. Please choose a smaller image."))
        }
        return try {
            ensureConversationDocument(conv)
            val msgId = messageId ?: "msg_${shortId()}"
            val messagePayload = JSONObject()
                .put("imageBase64", cleanImage)
                .put("imageGroupId", imageGroupId ?: JSONObject.NULL)
            SupabaseProfileSync.sendEmpyrMessage(
                auth, msgId, conv.id, senderScreenName, "Photo", messagePayload
            ).getOrThrow()
            refreshConversationPreview(conv.id)
            Result.success(Unit)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }
    suspend fun setConversationPinned(conv: Conversation, pinned: Boolean): Result<Unit> {
        val uid = requireUserId()
        return updateConversationUserList(conv, "pinnedFor", pinned)
    }

    suspend fun setConversationArchived(conv: Conversation, archived: Boolean): Result<Unit> {
        val uid = requireUserId()
        return updateConversationUserList(conv, "archivedFor", archived)
    }

    private suspend fun updateConversationUserList(conv: Conversation, field: String, enabled: Boolean): Result<Unit> {
        val uid = requireUserId()
        val column = when (field) {
            "pinnedFor" -> "pinned"
            "archivedFor" -> "archived"
            else -> return Result.failure(IllegalArgumentException("Unsupported conversation setting."))
        }
        return try {
            val updated = SupabaseRestClient(auth).update(
                "conversation_participants",
                mapOf("conversation_id" to "eq.${conv.id}", "user_id" to "eq.$uid"),
                JSONObject().put(column, enabled)
            )
            if (updated.length() == 0) throw IllegalStateException("Conversation setting could not be updated.")
            Result.success(Unit)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }
    private val locallyReadThroughMillis = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val readRequestsInFlight = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    suspend fun markConversationRead(
        conv: Conversation,
        latestMessageAt: Timestamp? = conv.lastMessageAt
    ): Result<Unit> {
        val uid = requireUserId()
        val latestMessageMillis = latestMessageAt?.toDate()?.time ?: conv.lastMessageAt?.toDate()?.time
        val serverReadMillis = conv.readAtByUid[uid]?.let { raw ->
            runCatching { java.time.Instant.parse(raw).toEpochMilli() }.getOrNull()
        }
        if (latestMessageMillis != null) {
            if ((serverReadMillis ?: Long.MIN_VALUE) >= latestMessageMillis ||
                (locallyReadThroughMillis[conv.id] ?: Long.MIN_VALUE) >= latestMessageMillis
            ) return Result.success(Unit)
        }
        val requestKey = if (latestMessageMillis != null) "${conv.id}:${latestMessageMillis}" else conv.id
        if (!readRequestsInFlight.add(requestKey)) return Result.success(Unit)
        return try {
            SupabaseProfileSync.markEmpyrConversationRead(auth, conv.id).getOrThrow()
            if (latestMessageMillis != null) {
                locallyReadThroughMillis.merge(conv.id, latestMessageMillis, ::maxOf)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            readRequestsInFlight.remove(requestKey)
        }
    }
    suspend fun hideConversationForSelf(conv: Conversation): Result<Unit> {
        val uid = requireUserId()
        return try {
            // Reset only this member's visible history. Shared message rows remain intact
            // for every other participant; future messages are visible after this cutoff.
            val updated = SupabaseRestClient(auth).update(
                "conversation_participants",
                mapOf("conversation_id" to "eq.${conv.id}", "user_id" to "eq.$uid"),
                JSONObject()
                    .put("deleted_for", true)
                    .put("history_visible_from", java.time.Instant.now().toString())
            )
            if (updated.length() == 0) {
                throw IllegalStateException("Conversation could not be hidden for your account.")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    // --- NOTIFICATIONS ---

    fun observeNotifications(uid: String): Flow<List<EmpyrNotification>> {
        val client = SupabaseRestClient(auth)
        return observeRealtimeCollection(
            listOf(RealtimeSubscription("user_notifications", "user_id=eq.$uid"))
        ) {
            require(requireUserId() == uid) { "Please sign in to view notifications." }
            val rows = client.select(
                "user_notifications",
                mapOf("user_id" to "eq.$uid"),
                order = "created_at.desc",
                limit = 500
            )
            buildList {
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val payload = row.optJSONObject("payload") ?: JSONObject()
                    add(
                        EmpyrNotification(
                            id = row.optString("id"),
                            userId = row.optString("user_id"),
                            title = payload.optString("title"),
                            body = payload.optString("body"),
                            category = row.optString("category", "SYSTEM"),
                            targetRoute = payload.optString("targetRoute", "dashboard"),
                            targetId = payload.optString(
                                "targetId",
                                payload.optString("target_id", row.optString("source_id", ""))
                            ),
                            read = row.optBoolean("read", false),
                            createdAt = row.optString("created_at").toTimestampOrNull()
                        )
                    )
                }
            }
        }
    }
    suspend fun fetchConversation(convId: String): Conversation? {
        val uid = requireUserId()
        val client = SupabaseRestClient(auth)
        val row = client.select("conversations", mapOf("id" to "eq.$convId"), limit = 1).optJSONObject(0)
            ?: return null
        val participant = client.select(
            "conversation_participants",
            mapOf("conversation_id" to "eq.$convId", "user_id" to "eq.$uid"),
            limit = 1
        ).optJSONObject(0) ?: return null
        if (participant.optBoolean("deleted_for")) return null

        val p = row.optJSONObject("payload") ?: JSONObject()
        fun stringList(key: String): List<String> {
            val a = p.optJSONArray(key) ?: org.json.JSONArray()
            return buildList {
                for (i in 0 until a.length()) {
                    a.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }
        fun stringMap(key: String): Map<String, String> {
            val o = p.optJSONObject(key) ?: JSONObject()
            return buildMap {
                val keys = o.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, o.optString(k))
                }
            }
        }
        fun longMap(key: String): Map<String, Long> {
            val o = p.optJSONObject(key) ?: JSONObject()
            return buildMap {
                val keys = o.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, o.optLong(k))
                }
            }
        }

        // Ignore legacy shared deletion arrays; deletion belongs to the current participant row only.
        val deleted = mutableSetOf<String>()
        val archived = stringList("archivedFor").toMutableSet()
        val pinned = stringList("pinnedFor").toMutableSet()
        if (participant.optBoolean("deleted_for")) deleted.add(uid)
        if (participant.optBoolean("archived")) archived.add(uid)
        if (participant.optBoolean("pinned")) pinned.add(uid)
        val unread = longMap("unreadCounts").toMutableMap()
        if (!unread.containsKey(uid)) unread[uid] = participant.optLong("unread_count", 0L)

        return Conversation(
            id = row.optString("id"),
            isGroup = row.optBoolean("is_group", p.optBoolean("isGroup", false)),
            groupName = p.optString("groupName").takeIf { it.isNotBlank() },
            groupPhotoData = p.optString("groupPhotoData").takeIf { it.isNotBlank() },
            createdByUid = row.optString("created_by_uid").takeIf { it.isNotBlank() },
            participantUids = stringList("participantUids"),
            participantNames = stringMap("participantNames"),
            participantInitials = stringMap("participantInitials"),
            participantPhotos = stringMap("participantPhotos"),
            lastMessage = p.optJSONObject("lastMessageByUid")
                ?.optString(uid)
                ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                ?: p.optString("lastMessage"),
            lastSenderUid = p.optString("lastSenderUid"),
            unreadCounts = unread,
            readAtByUid = stringMap("readAtByUid"),
            deletedFor = deleted.toList(),
            archivedFor = archived.toList(),
            pinnedFor = pinned.toList(),
            lastMessageAt = row.optString("last_message_at").toTimestampOrNull(),
            createdAt = row.optString("created_at").toTimestampOrNull(),
            updatedAt = row.optString("updated_at").toTimestampOrNull()
        )
    }
    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        val uid = requireUserId()
        return try {
            val updated = SupabaseRestClient(auth).update(
                "user_notifications",
                mapOf("id" to "eq.$notifId", "user_id" to "eq.$uid"),
                JSONObject().put("read", true)
            )
            if (updated.length() == 0) throw IllegalStateException("Notification not found or permission denied.")
            Result.success(Unit)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }
    // --- OFFICIAL DOWNLOAD PORTAL CONFIGURATION (ADMIN-ONLY WRITE) ---

    fun observeDownloadPortalConfig(): Flow<DownloadPortalConfig> {
        val client = SupabaseRestClient(auth)
        return observeRealtimeCollection(
            listOf(RealtimeSubscription("app_config", "id=eq.downloadPortal"))
        ) {
            val row = client.select("app_config", mapOf("id" to "eq.downloadPortal"), limit = 1).optJSONObject(0)
            val payload = row?.optJSONObject("payload") ?: JSONObject()
            DownloadPortalConfig(
                id = "downloadPortal",
                latestVersion = payload.optString("latestVersion", "1.0"),
                releaseDate = payload.optString("releaseDate", "December 2026"),
                releaseNotes = payload.optString("releaseNotes", DownloadPortalConfig().releaseNotes),
                minRequirements = payload.optString("minRequirements", "Android 7.0 (API 24) or higher"),
                androidStatus = payload.optString("androidStatus", "APK"),
                androidUrl = payload.optString("androidUrl", DEFAULT_ANDROID_APK_URL),
                iosStatus = payload.optString("iosStatus", "COMING_SOON"),
                iosUrl = payload.optString("iosUrl"),
                webStatus = payload.optString("webStatus", "COMING_SOON"),
                webUrl = payload.optString("webUrl"),
                updatedAt = row?.optString("updated_at")?.toTimestampOrNull()
            )
        }
    }
    suspend fun saveDownloadPortalConfig(config: DownloadPortalConfig): Result<Unit> {
        requireUserId()
        fun validateUrl(raw: String, label: String): String {
            val clean = raw.trim().take(500)
            require(clean.isEmpty() || clean.startsWith("https://")) { "$label must be empty or start with https://" }
            return clean
        }
        return try {
            val payload = JSONObject()
                .put("latestVersion", config.latestVersion.trim().ifBlank { "1.0" }.take(40))
                .put("releaseDate", config.releaseDate.trim().take(60))
                .put("releaseNotes", config.releaseNotes.trim().take(3000))
                .put("minRequirements", config.minRequirements.trim().take(300))
                .put("androidStatus", if (config.androidStatus in listOf("APK", "PLAY_STORE", "COMING_SOON")) config.androidStatus else "APK")
                .put("androidUrl", validateUrl(config.androidUrl, "Android URL"))
                .put("iosStatus", if (config.iosStatus in listOf("COMING_SOON", "PUBLISHED")) config.iosStatus else "COMING_SOON")
                .put("iosUrl", validateUrl(config.iosUrl, "iOS URL"))
                .put("webStatus", if (config.webStatus in listOf("COMING_SOON", "PUBLISHED")) config.webStatus else "COMING_SOON")
                .put("webUrl", validateUrl(config.webUrl, "Web URL"))
            SupabaseRestClient(auth).upsert(
                "app_config",
                JSONObject().put("id", "downloadPortal").put("payload", payload)
                    .put("updated_at", java.time.Instant.now().toString()),
                onConflict = "id"
            )
            Result.success(Unit)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }}
