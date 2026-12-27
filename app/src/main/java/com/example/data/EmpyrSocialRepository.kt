package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import org.json.JSONObject

/**
 * Modular repository extension for EMPYR CONNECT social & productivity features:
 * Mood Check, Birthdays, Community Photo Feed, Private Messaging, QR Verification,
 * Notifications, and Member Preferences.
 */
class EmpyrSocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in to continue.")

    private fun shortId(): String = UUID.randomUUID().toString().replace("-", "").take(16)

    private fun <T> Flow<T>.logErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- FREE-PLAN ADMIN MEMBER ACCESS REVOCATION ---
    // No Cloud Functions or privileged backend is required. Admin-only Firestore
    // rules authorize the cleanup. Private conversations are intentionally untouched.
    // The Firebase Auth identity is retained; the profile is marked SUSPENDED so the
    // account no longer qualifies as an approved member.
    suspend fun adminDeleteMember(targetUid: String): Result<Unit> {
        val callerUid = requireUserId()
        if (targetUid.isBlank() || targetUid == callerUid ||
            !targetUid.matches(Regex("^[a-zA-Z0-9_-]{1,128}$"))) {
            return Result.failure(IllegalArgumentException("A valid different member account must be selected."))
        }

        return try {
            val targetRef = db.collection("users").document(targetUid)
            val targetSnapshot = targetRef.get().await()
            if (!targetSnapshot.exists()) {
                return Result.failure(IllegalArgumentException("The selected member profile could not be found."))
            }

            val targetRole = targetSnapshot.getString("role").orEmpty()
            val targetEmail = targetSnapshot.getString("email").orEmpty()
            val adminRecord = db.collection("admins").document(targetUid).get().await()
            if (targetRole.equals("ADMIN", ignoreCase = true) || adminRecord.exists()) {
                return Result.failure(IllegalArgumentException("Administrator accounts cannot be removed through member management."))
            }
            if (targetEmail.equals("darylaxl28@gmail.com", ignoreCase = true)) {
                return Result.failure(IllegalArgumentException("The primary administrator account is protected."))
            }

            // Revoke member access first. isApprovedMember() checks this profile status.
            targetRef.update(
                mapOf(
                    "membershipStatus" to "SUSPENDED",
                    "verificationToken" to null,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            suspend fun deleteQuery(query: Query) {
                val snapshot = query.get().await()
                snapshot.documents.chunked(450).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }

            // Remove public and member-linked records covered by existing admin rules.
            deleteQuery(db.collection("directory").whereEqualTo("ownerUid", targetUid))
            deleteQuery(db.collection("verificationTokens").whereEqualTo("userId", targetUid))
            deleteQuery(db.collection("eventRegistrations").whereEqualTo("userId", targetUid))
            deleteQuery(db.collection("notifications").whereEqualTo("userId", targetUid))
            deleteQuery(db.collection("birthdayGreetings").whereEqualTo("senderUid", targetUid))
            deleteQuery(db.collection("birthdayGreetings").whereEqualTo("recipientUid", targetUid))

            // Usernames cannot be listed by clients; use the username on the profile.
            targetSnapshot.getString("username")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let { username ->
                    db.collection("usernames").document(username).delete().await()
                }

            db.collection("birthdays").document(targetUid).delete().await()

            // Clean the member's private subcollections using the existing admin rules.
            deleteQuery(targetRef.collection("moods"))
            deleteQuery(targetRef.collection("preferences"))
            deleteQuery(targetRef.collection("fcmTokens"))

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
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

    fun observePreferences(uid: String): Flow<UserPreferences?> = flow {
        val ownerUid = requireUserId()
        require(ownerUid == uid) { "You can only view your own preferences." }
        val client = SupabaseRestClient(auth)
        while (true) {
            val rows = client.select("user_preferences", mapOf("user_id" to "eq.$uid"), limit = 1)
            val row = rows.optJSONObject(0)
            val payload = row?.optJSONObject("payload")
            emit(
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
            )
            kotlinx.coroutines.delay(15_000)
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

    suspend fun fetchVerificationToken(token: String): Result<VerificationTokenRecord?> {
        val clean = token.trim().removePrefix("empyrconnect://verify/").trim()
        if (clean.isBlank()) return Result.success(null)
        val path = "verificationTokens/$clean"
        return try {
            val snap = db.collection("verificationTokens").document(clean).get().await()
            val rec = if (snap.exists()) {
                snap.toObject(VerificationTokenRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(rec)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun syncVerificationTokenForUser(profile: UserProfile): Result<String> {
        val uid = profile.userId.ifBlank { requireUserId() }
        val token = profile.verificationToken?.takeIf { it.isNotBlank() }
            ?: "tok_${uid.take(12).replace(Regex("[^a-zA-Z0-9]"), "")}_${shortId().take(8)}"
        val path = "verificationTokens/$token"
        return try {
            val ref = db.collection("verificationTokens").document(token)
            val existing = ref.get().await()
            val isValid = profile.isApprovedMember
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "empyrScreenName" to profile.publicScreenName.take(100),
                        "memberId" to profile.memberId.take(40),
                        "membershipStatus" to profile.membershipStatus,
                        "starshipName" to OFFICIAL_STARSHIP_NAME,
                        "position" to profile.position.ifBlank { "Member" }.take(100),
                        "avatarInitials" to profile.avatarInitials.ifBlank { "EM" }.take(4),
                        "valid" to isValid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "token" to token,
                        "userId" to uid,
                        "empyrScreenName" to profile.publicScreenName.take(100),
                        "memberId" to profile.memberId.take(40),
                        "membershipStatus" to profile.membershipStatus,
                        "starshipName" to OFFICIAL_STARSHIP_NAME,
                        "position" to profile.position.ifBlank { "Member" }.take(100),
                        "avatarInitials" to profile.avatarInitials.ifBlank { "EM" }.take(4),
                        "valid" to isValid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (profile.verificationToken.isNullOrBlank()) {
                db.collection("users").document(uid).update(
                    mapOf(
                        "verificationToken" to token,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun String.toTimestampOrNull(): com.google.firebase.Timestamp? =
        takeIf { it.isNotBlank() }?.let {
            runCatching {
                com.google.firebase.Timestamp(java.util.Date.from(java.time.Instant.parse(it)))
            }.getOrNull()
        }

    // --- BIRTHDAYS ---

    fun observeBirthdays(uid: String): Flow<List<BirthdayRecord>> = flow {
        val client = SupabaseRestClient(auth)
        while (true) {
            val rows = client.select(
                "birthdays",
                filters = mapOf("hidden" to "eq.false"),
                order = "month.asc,day.asc",
                limit = 1000
            )
            val records = buildList {
                for (index in 0 until rows.length()) {
                    val row = rows.optJSONObject(index) ?: continue
                    val payload = row.optJSONObject("payload") ?: JSONObject()
                    val createdAt = row.optString("created_at").toTimestampOrNull()
                    val updatedAt = row.optString("updated_at").toTimestampOrNull()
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
                            createdAt = createdAt,
                            updatedAt = updatedAt
                        )
                    )
                }
            }.sortedWith(compareBy({ it.month }, { it.day }))
            emit(records)
            kotlinx.coroutines.delay(15_000)
        }
    }

    fun observeBirthdayGreetings(recipientUid: String): Flow<List<BirthdayGreeting>> = flow {
        val ownerUid = requireUserId()
        require(ownerUid == recipientUid) { "You can only view your own birthday greetings." }
        val client = SupabaseRestClient(auth)
        while (true) {
            val rows = client.select(
                "birthday_greetings",
                filters = mapOf("recipient_uid" to "eq.$recipientUid"),
                order = "created_at.desc",
                limit = 500
            )
            val greetings = buildList {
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
            emit(greetings)
            kotlinx.coroutines.delay(15_000)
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
        senderScreenName: String,
        message: String,
        year: Long
    ): Result<Unit> {
        val uid = requireUserId()
        val id = "bg_${shortId()}"
        return try {
            require(recipientUid.isNotBlank()) { "Birthday recipient is required." }
            SupabaseRestClient(auth).insert(
                "birthday_greetings",
                JSONObject()
                    .put("id", id)
                    .put("sender_uid", uid)
                    .put("recipient_uid", recipientUid)
                    .put(
                        "payload",
                        JSONObject()
                            .put("senderScreenName", senderScreenName.trim().take(100))
                            .put("message", message.trim().ifBlank { "Happy Birthday from EMPYR INTERNATIONAL!" }.take(400))
                            .put("year", year)
                    )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- EMPYR COMMUNITY PHOTO FEED ---

    fun observeCommunityPosts(uid: String): Flow<List<CommunityPost>> = flow {
        val ownerUid = requireUserId()
        require(ownerUid == uid) { "Please sign in to view the community feed." }
        val client = SupabaseRestClient(auth)
        while (true) {
            val rows = client.select(
                "community_posts",
                filters = mapOf("status" to "eq.PUBLISHED"),
                order = "created_at.desc",
                limit = 500
            )
            val posts = buildList {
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
                            commentsCount = payload.optLong("commentsCount", 0L),
                            viewsCount = payload.optLong("viewsCount", 0L),
                            status = row.optString("status", "PUBLISHED"),
                            createdAt = row.optString("created_at").toTimestampOrNull(),
                            updatedAt = row.optString("updated_at").toTimestampOrNull()
                        )
                    )
                }
            }
            emit(posts)
            kotlinx.coroutines.delay(15_000)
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
        caption: String,
        images: List<Pair<String, Float>>
    ): Result<Unit> {
        val uid = requireUserId()
        val postId = "post_${shortId()}"
        val client = SupabaseRestClient(auth)
        val uploadedImageIds = mutableListOf<String>()
        return try {
            require(caption.isNotBlank() || images.isNotEmpty()) { "Write a message or select at least one photo." }
            images.take(5).forEach { (base64, ratio) ->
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
                        )
                )
                uploadedImageIds.add(imageId)
            }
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
                            .put("caption", caption.trim().take(1500))
                            .put("imageIds", org.json.JSONArray(uploadedImageIds))
                            .put("aspectRatio", firstRatio)
                            .put("likesCount", 0)
                            .put("commentsCount", 0)
                            .put("viewsCount", 0)
                    )
            )
            Result.success(Unit)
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
            val client = SupabaseRestClient(auth)
            val rows = client.select(
                "community_posts",
                mapOf("id" to "eq.$postId", "author_uid" to "eq.$uid"),
                limit = 1
            )
            val row = rows.optJSONObject(0)
                ?: throw IllegalStateException("You can only delete your own post.")
            val payload = row.optJSONObject("payload") ?: JSONObject()
            val imageIds = payload.optJSONArray("imageIds") ?: org.json.JSONArray()
            for (index in 0 until imageIds.length()) {
                val imageId = imageIds.optString(index)
                if (imageId.isNotBlank()) {
                    client.delete(
                        "community_images",
                        mapOf("id" to "eq.$imageId", "owner_uid" to "eq.$uid")
                    )
                }
            }
            val deleted = client.delete(
                "community_posts",
                mapOf("id" to "eq.$postId", "author_uid" to "eq.$uid")
            )
            if (deleted.length() == 0) throw IllegalStateException("The post could not be deleted.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleLike(post: CommunityPost): Result<Boolean> {
        val uid = requireUserId()
        return try {
            require(post.id.isNotBlank()) { "Post not found." }
            val client = SupabaseRestClient(auth)
            val filters = mapOf("post_id" to "eq.${post.id}", "user_id" to "eq.$uid")
            val existing = client.select("community_post_likes", filters, limit = 1)
            val liked = if (existing.length() > 0) {
                val deleted = client.delete("community_post_likes", filters)
                if (deleted.length() == 0) throw IllegalStateException("Your like could not be removed.")
                false
            } else {
                client.insert(
                    "community_post_likes",
                    JSONObject()
                        .put("post_id", post.id)
                        .put("user_id", uid)
                        .put("payload", JSONObject().put("userId", uid))
                )
                true
            }
            Result.success(liked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeComments(uid: String, postId: String): Flow<List<CommunityComment>> = flow {
        require(requireUserId() == uid) { "Please sign in to view comments." }
        require(postId.isNotBlank()) { "Post not found." }
        val client = SupabaseRestClient(auth)
        while (true) {
            val rows = client.select(
                "community_post_comments",
                filters = mapOf("post_id" to "eq.$postId"),
                order = "created_at.asc",
                limit = 500
            )
            val comments = buildList {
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
                            body = payload.optString("body"),
                            createdAt = row.optString("created_at").toTimestampOrNull()
                        )
                    )
                }
            }
            emit(comments)
            kotlinx.coroutines.delay(15_000)
        }
    }

    suspend fun addComment(post: CommunityPost, authorScreenName: String, authorInitials: String, body: String): Result<Unit> {
        val uid = requireUserId()
        val clean = body.trim().take(600)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Comment cannot be empty."))
        val id = "cmt_${shortId()}"
        return try {
            SupabaseRestClient(auth).insert(
                "community_post_comments",
                JSONObject()
                    .put("id", id)
                    .put("post_id", post.id)
                    .put("author_uid", uid)
                    .put(
                        "payload",
                        JSONObject()
                            .put("authorScreenName", authorScreenName.trim().take(100))
                            .put("authorInitials", authorInitials.trim().take(4).ifBlank { "EM" })
                            .put("body", clean)
                    )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- PRIVATE MESSAGING (APPROVED MEMBERS ONLY; ENFORCED BY RULES) ---

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { uid !in it.deletedFor && it.lastMessage.isNotBlank() && it.lastSenderUid.isNotBlank() }
                        .sortedWith(compareByDescending<Conversation> { uid in it.pinnedFor }.thenByDescending { it.lastMessageAt?.seconds ?: it.updatedAt?.seconds ?: 0L })
                }
                .logErrors(OperationType.LIST, path, uid)
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeMessages(uid: String, convId: String): Flow<List<ChatMessage>> = flow {
        val path = "conversations/$convId/messages"
        emitAll(
            db.collection("conversations").document(convId).snapshots()
                .flatMapLatest { conversationSnapshot ->
                    if (!conversationSnapshot.exists()) {
                        flowOf(emptyList<ChatMessage>())
                    } else {
                        db.collection("conversations").document(convId).collection("messages")
                            .whereArrayContains("participantUids", uid)
                            .snapshots()
                            .map { snap ->
                                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                            }
                    }
                }
                .logErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun openOrCreateConversation(
        myUid: String,
        myScreenName: String,
        myInitials: String,
        otherUid: String,
        otherScreenName: String,
        otherInitials: String,
        myPhotoData: String? = null,
        otherPhotoData: String? = null
    ): Result<String> {
        if (otherUid.isBlank() || otherUid == myUid) {
            return Result.failure(IllegalArgumentException("Select another approved member to message."))
        }
        val uids = listOf(myUid, otherUid).sorted()
        val baseId = "conv_${uids[0].take(16)}_${uids[1].take(16)}"
        return try {
            // Only reuse conversations that already contain a real message.
            // Merely opening a DM must not create a Firestore record visible to the recipient.
            val existing = db.collection("conversations")
                .whereArrayContains("participantUids", myUid)
                .get().await()
                .toObjects(Conversation::class.java)
                .firstOrNull { conversation ->
                    val isGroupConversation = conversation.isGroup ||
                        conversation.id.startsWith("grp_") ||
                        !conversation.groupName.isNullOrBlank()
                    !isGroupConversation &&
                        conversation.participantUids.toSet() == uids.toSet() &&
                        myUid !in conversation.deletedFor &&
                        conversation.lastMessage.isNotBlank() &&
                        conversation.lastSenderUid.isNotBlank()
                }

            if (existing != null) {
                Result.success(existing.id)
            } else {
                // Reuse an old empty draft document only for this exact pair. It is
                // hidden from inboxes until the first message is sent.
                val baseRef = db.collection("conversations").document(baseId)
                val baseSnap = baseRef.get().await()
                val existingUids = (baseSnap.get("participantUids") as? List<*>)?.filterIsInstance<String>()?.toSet()
                val baseDeletedFor = (baseSnap.get("deletedFor") as? List<*>)?.filterIsInstance<String>().orEmpty()
                val reusableEmptyDraft = baseSnap.exists() &&
                    existingUids == uids.toSet() &&
                    baseSnap.getString("lastMessage").isNullOrBlank() &&
                    myUid !in baseDeletedFor
                val convId = if (!baseSnap.exists() || reusableEmptyDraft) {
                    baseId
                } else {
                    "conv_${uids[0].take(12)}_${uids[1].take(12)}_${shortId()}"
                }
                Result.success(convId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "conversations/$baseId")
            Result.failure(e)
        }
    }

    private suspend fun ensureConversationDocument(conv: Conversation) {
        val ref = db.collection("conversations").document(conv.id)
        val snapshot = ref.get().await()
        if (!snapshot.exists()) {
            ref.set(
                mapOf(
                    "isGroup" to conv.isGroup,
                    "groupName" to conv.groupName,
                    "groupPhotoData" to conv.groupPhotoData,
                    "createdByUid" to conv.createdByUid,
                    "participantUids" to conv.participantUids,
                    "participantNames" to conv.participantNames,
                    "participantInitials" to conv.participantInitials,
                    "participantPhotos" to conv.participantPhotos,
                    "lastMessage" to "",
                    "lastSenderUid" to "",
                    "unreadCounts" to conv.participantUids.associateWith { 0L },
                    "deletedFor" to emptyList<String>(),
                    "archivedFor" to emptyList<String>(),
                    "pinnedFor" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun createGroupConversation(
        myUid: String,
        myScreenName: String,
        myInitials: String,
        groupName: String,
        groupPhotoBase64: String?,
        members: List<DirectoryMember>,
        myPhotoData: String? = null
    ): Result<String> {
        val cleanName = groupName.trim().take(60)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Please enter a group chat name."))
        val distinctMembers = members.filter { it.ownerUid.isNotBlank() && it.ownerUid != myUid }.distinctBy { it.ownerUid }
        if (distinctMembers.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one member for the group chat."))
        }
        val uids = (listOf(myUid) + distinctMembers.map { it.ownerUid }).distinct().sorted()
        val names = mutableMapOf(myUid to myScreenName.take(100))
        val initials = mutableMapOf(myUid to myInitials.take(4))
        val unread = mutableMapOf(myUid to 0L)
        val photos = mutableMapOf<String, String>(myUid to myPhotoData.orEmpty())
        distinctMembers.forEach { m ->
            names[m.ownerUid] = m.publicScreenName.take(100)
            initials[m.ownerUid] = m.avatarInitials.ifBlank { "EM" }.take(4)
            photos[m.ownerUid] = m.photoData.orEmpty()
            unread[m.ownerUid] = 0L
        }
        val convId = "grp_${shortId()}"
        val path = "conversations/$convId"
        return try {
            val payload = mutableMapOf<String, Any?>(
                "isGroup" to true,
                "groupName" to cleanName,
                "createdByUid" to myUid,
                "participantUids" to uids,
                "participantNames" to names,
                "participantInitials" to initials,
                "participantPhotos" to photos,
                "lastMessage" to "$myScreenName created the group \"$cleanName\"",
                "lastSenderUid" to myUid,
                "unreadCounts" to unread,
                "deletedFor" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!groupPhotoBase64.isNullOrBlank()) {
                payload["groupPhotoData"] = groupPhotoBase64
            }
            db.collection("conversations").document(convId).set(payload).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addGroupMembers(
        convId: String,
        members: List<DirectoryMember>
    ): Result<Unit> {
        val uid = requireUserId()
        val additions = members.filter { it.ownerUid.isNotBlank() && it.ownerUid != uid }
            .distinctBy { it.ownerUid }
        if (additions.isEmpty()) return Result.failure(IllegalArgumentException("Select at least one new member."))
        val ref = db.collection("conversations").document(convId)
        return try {
            db.runTransaction { transaction ->
                val snapshot = transaction.get(ref)
                val conversation = snapshot.toObject(Conversation::class.java)
                    ?: throw IllegalStateException("This group chat could not be found.")
                if (!conversation.isGroup && !convId.startsWith("grp_") && conversation.groupName.isNullOrBlank()) {
                    throw IllegalArgumentException("Members can only be added to group chats.")
                }
                if (uid !in conversation.participantUids) {
                    throw IllegalStateException("You must be a member of this group to add people.")
                }
                val newMembers = additions.filter { it.ownerUid !in conversation.participantUids }
                if (newMembers.isEmpty()) {
                    throw IllegalArgumentException("All selected members are already in this group.")
                }
                val uids = (conversation.participantUids + newMembers.map { it.ownerUid }).distinct()
                val names = conversation.participantNames.toMutableMap()
                val initials = conversation.participantInitials.toMutableMap()
                val photos = conversation.participantPhotos.toMutableMap()
                val unread = conversation.unreadCounts.toMutableMap()
                newMembers.forEach { member ->
                    names[member.ownerUid] = member.publicScreenName.take(100)
                    initials[member.ownerUid] = member.avatarInitials.ifBlank { "EM" }.take(4)
                    photos[member.ownerUid] = member.photoData.orEmpty()
                    unread[member.ownerUid] = 0L
                }
                transaction.update(ref, mapOf(
                    "participantUids" to uids,
                    "participantNames" to names,
                    "participantInitials" to initials,
                    "participantPhotos" to photos,
                    "unreadCounts" to unread,
                    "deletedFor" to (conversation.deletedFor - newMembers.map { it.ownerUid }.toSet()),
                    "lastMessage" to "${newMembers.size} member${if (newMembers.size == 1) "" else "s"} added",
                    "lastSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$convId")
            Result.failure(e)
        }
    }


    suspend fun removeGroupMember(convId: String, targetUid: String): Result<Unit> {
        val callerUid = requireUserId()
        if (targetUid.isBlank() || targetUid == callerUid) {
            return Result.failure(IllegalArgumentException("Select another member to remove."))
        }
        val ref = db.collection("conversations").document(convId)
        return try {
            db.runTransaction { transaction ->
                val snapshot = transaction.get(ref)
                val conversation = snapshot.toObject(Conversation::class.java)
                    ?: throw IllegalStateException("This group chat could not be found.")
                if (!conversation.isGroup && !convId.startsWith("grp_") && conversation.groupName.isNullOrBlank()) {
                    throw IllegalArgumentException("Members can only be removed from group chats.")
                }
                if (callerUid !in conversation.participantUids) {
                    throw IllegalStateException("You must be a member of this group to remove people.")
                }
                if (targetUid !in conversation.participantUids) {
                    throw IllegalArgumentException("That member is no longer in this group.")
                }
                transaction.update(ref, mapOf(
                    "participantUids" to (conversation.participantUids - targetUid),
                    "participantNames" to (conversation.participantNames - targetUid),
                    "participantInitials" to (conversation.participantInitials - targetUid),
                    "participantPhotos" to (conversation.participantPhotos - targetUid),
                    "unreadCounts" to (conversation.unreadCounts - targetUid),
                    "lastMessage" to "A member was removed from the group",
                    "lastSenderUid" to callerUid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun updateGroupDetails(
        convId: String,
        groupName: String,
        groupPhotoBase64: String?
    ): Result<Unit> {
        requireUserId()
        val cleanName = groupName.trim().take(60)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Group name cannot be empty."))
        val path = "conversations/$convId"
        return try {
            val updates = mutableMapOf<String, Any?>(
                "groupName" to cleanName,
                "groupPhotoData" to (groupPhotoBase64?.takeIf { it.isNotBlank() } ?: ""),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("conversations").document(convId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(conv: Conversation, senderScreenName: String, body: String, replyTo: ChatMessage? = null): Result<Unit> {
        val uid = requireUserId()
        val clean = body.trim().take(2000)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        if (replyTo != null && (replyTo.senderUid == uid || replyTo.conversationId != conv.id)) return Result.failure(IllegalArgumentException("You can only reply to another member's message in this conversation."))
        val msgId = "msg_${shortId()}"
        val path = "conversations/${conv.id}/messages/$msgId"
        return try {
            ensureConversationDocument(conv)
            db.collection("conversations").document(conv.id).collection("messages").document(msgId).set(
                mapOf(
                    "conversationId" to conv.id,
                    "participantUids" to conv.participantUids,
                    "senderUid" to uid,
                    "senderScreenName" to senderScreenName.take(100),
                    "body" to clean,
                    "replyToMessageId" to replyTo?.id,
                    "replyToSenderUid" to replyTo?.senderUid,
                    "replyToSenderScreenName" to replyTo?.senderScreenName,
                    "replyToBody" to replyTo?.body?.take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val newUnread = conv.unreadCounts.toMutableMap()
            conv.participantUids.forEach { participantId ->
                if (participantId == uid) {
                    newUnread[participantId] = 0L
                } else {
                    newUnread[participantId] = (newUnread[participantId] ?: 0L) + 1L
                }
            }
            val preview = if (conv.isGroup) "${senderScreenName.take(24)}: ${clean.take(150)}" else clean.take(180)
            db.collection("conversations").document(conv.id).update(
                mapOf(
                    "lastMessage" to preview,
                    "lastSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to newUnread,
                    "deletedFor" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun editOwnMessage(convId: String, message: ChatMessage, newBody: String): Result<Unit> {
        val uid = requireUserId()
        val clean = newBody.trim().take(2000)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        if (message.senderUid != uid || message.imageBase64 != null) return Result.failure(IllegalArgumentException("Only your own text messages can be edited."))
        return try {
            db.collection("conversations").document(convId).collection("messages").document(message.id)
                .update(mapOf("body" to clean, "editedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$convId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteOwnMessage(convId: String, message: ChatMessage): Result<Unit> {
        val uid = requireUserId()
        if (message.senderUid != uid) return Result.failure(IllegalArgumentException("You can only delete your own messages."))
        return try {
            db.collection("conversations").document(convId).collection("messages").document(message.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "conversations/$convId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun sendImageMessages(
        conv: Conversation,
        senderScreenName: String,
        imagesBase64: List<String>
    ): Result<Unit> {
        if (imagesBase64.isEmpty()) return Result.success(Unit)
        val imageGroupId = "imggrp_${shortId()}"
        for (image in imagesBase64) {
            val result = sendImageMessage(conv, senderScreenName, image, imageGroupId)
            if (result.isFailure) return result
        }
        return Result.success(Unit)
    }

    suspend fun sendImageMessage(conv: Conversation, senderScreenName: String, imageBase64: String, imageGroupId: String? = null): Result<Unit> {
        val uid = requireUserId()
        val cleanImage = imageBase64.trim()
        if (cleanImage.isEmpty() || cleanImage.length > 360_000) {
            return Result.failure(IllegalArgumentException("Image is too large. Please choose a smaller image."))
        }
        val msgId = "msg_${shortId()}"
        val path = "conversations/${conv.id}/messages/$msgId"
        return try {
            ensureConversationDocument(conv)
            val messageData = mapOf(
                "conversationId" to conv.id,
                "participantUids" to conv.participantUids,
                "senderUid" to uid,
                "senderScreenName" to senderScreenName.take(100),
                "body" to "Photo",
                "imageBase64" to cleanImage,
                "createdAt" to FieldValue.serverTimestamp()
            ) + (imageGroupId?.let { mapOf("imageGroupId" to it) } ?: emptyMap())
            db.collection("conversations").document(conv.id).collection("messages").document(msgId).set(messageData).await()
            val conversationRef = db.collection("conversations").document(conv.id)
            db.runTransaction { transaction ->
                val current = transaction.get(conversationRef)
                val currentUnread = (current.get("unreadCounts") as? Map<String, Long>).orEmpty().toMutableMap()
                conv.participantUids.forEach { participantId ->
                    currentUnread[participantId] = if (participantId == uid) 0L else (currentUnread[participantId] ?: 0L) + 1L
                }
                transaction.update(
                    conversationRef,
                    mapOf(
                        "lastMessage" to if (conv.isGroup) "${senderScreenName.take(24)}: Photo" else "Photo",
                        "lastSenderUid" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to currentUnread,
                        "deletedFor" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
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
        return try {
            val ref = db.collection("conversations").document(conv.id)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(ref)
                val current = (snapshot.get(field) as? List<String>).orEmpty()
                val updated = if (enabled) (current + uid).distinct() else current - uid
                transaction.update(ref, mapOf(field to updated, "updatedAt" to FieldValue.serverTimestamp()))
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/${conv.id}")
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conv: Conversation): Result<Unit> {
        val uid = requireUserId()
        if ((conv.unreadCounts[uid] ?: 0L) == 0L) return Result.success(Unit)
        return try {
            val newUnread = conv.unreadCounts.toMutableMap()
            newUnread[uid] = 0L
            db.collection("conversations").document(conv.id).update(
                mapOf("unreadCounts" to newUnread, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun hideConversationForSelf(conv: Conversation): Result<Unit> {
        val uid = requireUserId()
        return try {
            val updated = (conv.deletedFor + uid).distinct()
            db.collection("conversations").document(conv.id).update(
                mapOf("deletedFor" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/${conv.id}")
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---

    fun observeNotifications(uid: String): Flow<List<EmpyrNotification>> = flow {
        require(requireUserId() == uid) { "Please sign in to view notifications." }
        val client = SupabaseRestClient(auth)
        while (true) {
            val rows = client.select("user_notifications", mapOf("user_id" to "eq.$uid"), order = "created_at.desc", limit = 500)
            emit(buildList {
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val p = row.optJSONObject("payload") ?: JSONObject()
                    add(EmpyrNotification(
                        id = row.optString("id"), userId = row.optString("user_id"),
                        title = p.optString("title"), body = p.optString("body"),
                        category = row.optString("category", "SYSTEM"),
                        targetRoute = p.optString("targetRoute", "dashboard"),
                        read = row.optBoolean("read", false),
                        createdAt = row.optString("created_at").toTimestampOrNull()
                    ))
                }
            })
            kotlinx.coroutines.delay(15_000)
        }
    }
    suspend fun fetchConversation(convId: String): Conversation? {
        return try {
            val snap = db.collection("conversations").document(convId).get().await()
            if (snap.exists()) snap.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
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

    fun observeDownloadPortalConfig(): Flow<DownloadPortalConfig> = flow {
        val client = SupabaseRestClient(auth)
        while (true) {
            val row = client.select("app_config", mapOf("id" to "eq.downloadPortal"), limit = 1).optJSONObject(0)
            val p = row?.optJSONObject("payload") ?: JSONObject()
            emit(DownloadPortalConfig(
                id = "downloadPortal",
                latestVersion = p.optString("latestVersion", "1.0"),
                releaseDate = p.optString("releaseDate", "December 2026"),
                releaseNotes = p.optString("releaseNotes", DownloadPortalConfig().releaseNotes),
                minRequirements = p.optString("minRequirements", "Android 7.0 (API 24) or higher"),
                androidStatus = p.optString("androidStatus", "APK"),
                androidUrl = p.optString("androidUrl", DEFAULT_ANDROID_APK_URL),
                iosStatus = p.optString("iosStatus", "COMING_SOON"),
                iosUrl = p.optString("iosUrl"),
                webStatus = p.optString("webStatus", "COMING_SOON"),
                webUrl = p.optString("webUrl"),
                updatedAt = row?.optString("updated_at")?.toTimestampOrNull()
            ))
            kotlinx.coroutines.delay(15_000)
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
