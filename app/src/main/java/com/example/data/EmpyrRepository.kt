package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class EmpyrRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Authentication required before accessing EMPYR CONNECT data.")

    private fun isBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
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

    // --- SUPABASE DATA STREAMS ---
    // Firebase remains the identity provider. Supabase RLS is the authorization boundary.
    // These flows currently poll; native Supabase Realtime subscriptions are a separate remaining task.
    private fun rowTimestamp(row: JSONObject, key: String): com.google.firebase.Timestamp? =
        runCatching {
            val raw = row.optString(key).takeIf { it.isNotBlank() } ?: return null
            com.google.firebase.Timestamp(java.util.Date.from(java.time.Instant.parse(raw)))
        }.getOrNull()

    private fun rowPayload(row: JSONObject): JSONObject = row.optJSONObject("payload") ?: JSONObject()

    private fun profileFromRow(row: JSONObject): UserProfile {
        val p = rowPayload(row)
        val uid = row.optString("user_id")
        return UserProfile(
            id = uid, userId = uid, displayName = p.optString("displayName"),
            fullName = p.optString("fullName").takeIf { it.isNotBlank() },
            fullNameEditUsed = p.optBoolean("fullNameEditUsed", false),
            empyrScreenName = p.optString("empyrScreenName").takeIf { it.isNotBlank() },
            username = p.optString("username").takeIf { it.isNotBlank() },
            memberId = p.optString("memberId", "EMP-2026-0000"),
            role = row.optString("role", "MEMBER"),
            membershipStatus = row.optString("membership_status", "PENDING"),
            tier = row.optString("tier", "APPLICANT"),
            starshipId = p.optString("starshipId", OFFICIAL_STARSHIP_ID),
            starshipName = p.optString("starshipName", OFFICIAL_STARSHIP_NAME),
            position = p.optString("position", "Member Candidate"), bio = p.optString("bio"),
            joinedYear = p.optLong("joinedYear", 2026L), avatarInitials = p.optString("avatarInitials", "EM"),
            photoData = p.optString("photoData").takeIf { it.isNotBlank() },
            email = p.optString("email").takeIf { it.isNotBlank() },
            phone = p.optString("phone").takeIf { it.isNotBlank() },
            birthdayMonth = if (p.has("birthdayMonth")) p.optLong("birthdayMonth") else null,
            birthdayDay = if (p.has("birthdayDay")) p.optLong("birthdayDay") else null,
            birthdayYear = if (p.has("birthdayYear")) p.optLong("birthdayYear") else null,
            hideBirthday = if (p.has("hideBirthday")) p.optBoolean("hideBirthday") else null,
            themeMode = p.optString("themeMode").takeIf { it.isNotBlank() },
            timeZoneId = p.optString("timeZoneId").takeIf { it.isNotBlank() },
            country = p.optString("country").takeIf { it.isNotBlank() },
            verificationToken = p.optString("verificationToken").takeIf { it.isNotBlank() },
            profileCompleted = if (p.has("profileCompleted")) p.optBoolean("profileCompleted") else null,
            createdAt = rowTimestamp(row, "created_at"), updatedAt = rowTimestamp(row, "updated_at")
        )
    }

    fun observeCurrentUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(requireUserId() == uid) { "Please sign in to view your profile." }
        val client = SupabaseRestClient(auth)
        while (true) {
            val rows = client.select("member_profiles", mapOf("user_id" to "eq.$uid"), limit = 1)
            emit(rows.optJSONObject(0)?.let(::profileFromRow))
            kotlinx.coroutines.delay(15_000)
        }
    }

    fun observeIsAdminDoc(uid: String): Flow<Boolean> = flow {
        require(requireUserId() == uid) { "Please sign in to verify administrator access." }
        val client = SupabaseRestClient(auth)
        while (true) {
            emit(client.select("admins", mapOf("user_id" to "eq.$uid"), limit = 1).length() > 0)
            kotlinx.coroutines.delay(15_000)
        }
    }

    fun observeAllUsers(uid: String): Flow<List<UserProfile>> = flow {
        require(requireUserId() == uid) { "Please sign in to view members." }
        val client = SupabaseRestClient(auth)
        while (true) {
            val rows = client.select("member_profiles", order = "updated_at.desc", limit = 1000)
            val users = buildList {
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    if (row.optString("user_id").isNotBlank()) add(profileFromRow(row))
                }
            }.sortedBy { it.displayName.lowercase() }
            emit(users)
            kotlinx.coroutines.delay(15_000)
        }
    }

    fun observeDirectory(uid: String, asAdmin: Boolean): Flow<List<DirectoryMember>> = flow {
        require(requireUserId() == uid)
        val client = SupabaseRestClient(auth)
        while (true) {
            val filters = if (asAdmin) emptyMap() else mapOf("directory_status" to "eq.PUBLISHED")
            val rows = client.select("directory_members", filters, order = "created_at.desc", limit = 1000)
            emit(buildList {
                for (i in 0 until rows.length()) {
                    val r = rows.optJSONObject(i) ?: continue; val p = rowPayload(r)
                    add(DirectoryMember(
                        id=r.optString("id"), ownerUid=r.optString("owner_uid"), fullName=p.optString("fullName"),
                        empyrScreenName=p.optString("empyrScreenName").takeIf { it.isNotBlank() }, memberId=p.optString("memberId"),
                        position=p.optString("position"), starshipId=p.optString("starshipId", OFFICIAL_STARSHIP_ID),
                        starshipName=p.optString("starshipName", OFFICIAL_STARSHIP_NAME), division=p.optString("division", "Member"),
                        tier=p.optString("tier", "MEMBER"), status=r.optString("status", "ACTIVE"),
                        directoryStatus=r.optString("directory_status", "PUBLISHED"), joinedYear=p.optLong("joinedYear", 2026L),
                        awardsCount=p.optLong("awardsCount", 0L), bio=p.optString("bio"), avatarInitials=p.optString("avatarInitials", "EM"),
                        photoData=p.optString("photoData").takeIf { it.isNotBlank() },
                        createdAt=rowTimestamp(r,"created_at"), updatedAt=rowTimestamp(r,"updated_at")
                    ))
                }
            }.sortedBy { it.fullName.lowercase() })
            kotlinx.coroutines.delay(15_000)
        }
    }

    fun observeStarships(uid: String, asAdmin: Boolean): Flow<List<Starship>> = flow {
        require(requireUserId() == uid)
        val client = SupabaseRestClient(auth)
        while (true) {
            val filters = if (asAdmin) emptyMap() else mapOf("status" to "in.(ACTIVE,CHARTERING)")
            val rows = client.select("starships", filters, order = "code.asc", limit = 500)
            emit(buildList {
                for (i in 0 until rows.length()) {
                    val r = rows.optJSONObject(i) ?: continue; val p = rowPayload(r)
                    add(Starship(
                        id=r.optString("id"), name=p.optString("name", OFFICIAL_STARSHIP_NAME),
                        code=r.optString("code", p.optString("code","EMP-01")), region=p.optString("region","International"),
                        motto=p.optString("motto","TOGETHER WE RISE."), description=p.optString("description"),
                        commanderName=p.optString("commanderName"), memberCount=p.optLong("memberCount",0L),
                        foundedYear=p.optLong("foundedYear",2021L), specialty=p.optString("specialty"),
                        headquarters=p.optString("headquarters","International"), status=r.optString("status","ACTIVE"),
                        createdAt=rowTimestamp(r,"created_at"), updatedAt=rowTimestamp(r,"updated_at")
                    ))
                }
            }.sortedBy { it.code })
            kotlinx.coroutines.delay(15_000)
        }
    }

    fun observeAnnouncements(uid: String, asAdmin: Boolean): Flow<List<Announcement>> = flow {
        require(requireUserId() == uid)
        val client = SupabaseRestClient(auth)
        while (true) {
            val filters = if (asAdmin) emptyMap() else mapOf("status" to "eq.PUBLISHED")
            val rows = client.select("announcements", filters, order = "created_at.desc", limit = 500)
            emit(buildList {
                for (i in 0 until rows.length()) {
                    val r = rows.optJSONObject(i) ?: continue; val p = rowPayload(r)
                    add(Announcement(
                        id=r.optString("id"), title=p.optString("title"), body=p.optString("body"),
                        category=p.optString("category","EXECUTIVE"), priority=p.optString("priority","STANDARD"),
                        authorName=p.optString("authorName"), authorRole=p.optString("authorRole"), authorUid=r.optString("author_uid"),
                        status=r.optString("status","PUBLISHED"), pinned=r.optBoolean("pinned",false),
                        publishedLabel=p.optString("publishedLabel"), timeLabel=p.optString("timeLabel").takeIf { it.isNotBlank() },
                        attachmentLabel=p.optString("attachmentLabel").takeIf { it.isNotBlank() },
                        createdAt=rowTimestamp(r,"created_at"), updatedAt=rowTimestamp(r,"updated_at")
                    ))
                }
            }.sortedWith(compareByDescending<Announcement>{it.pinned}.thenByDescending{it.createdAt?.seconds ?: 0L}))
            kotlinx.coroutines.delay(15_000)
        }
    }

    fun observeEvents(uid: String, asAdmin: Boolean): Flow<List<EmpyrEvent>> = flow {
        require(requireUserId() == uid)
        val client = SupabaseRestClient(auth)
        while (true) {
            val filters = if (asAdmin) emptyMap() else mapOf("status" to "in.(UPCOMING,COMPLETED)")
            val rows = client.select("events", filters, order = "created_at.desc", limit = 500)
            emit(buildList {
                for (i in 0 until rows.length()) {
                    val r=rows.optJSONObject(i) ?: continue; val p=rowPayload(r)
                    add(EmpyrEvent(
                        id=r.optString("id"), title=p.optString("title"), description=p.optString("description"),
                        dateLabel=p.optString("dateLabel"), timeLabel=p.optString("timeLabel"), location=p.optString("location"),
                        category=p.optString("category","SUMMIT"), starshipId=r.optString("starship_id",p.optString("starshipId",OFFICIAL_STARSHIP_ID)),
                        capacity=r.optLong("capacity",100L), registeredCount=r.optLong("registered_count",0L),
                        dressCode=p.optString("dressCode","Smart Formal"), status=r.optString("status","UPCOMING"),
                        startEpochMillis=if(p.has("startEpochMillis")) p.optLong("startEpochMillis") else null,
                        endEpochMillis=if(p.has("endEpochMillis")) p.optLong("endEpochMillis") else null,
                        originTimeZoneId=p.optString("originTimeZoneId").takeIf{it.isNotBlank()},
                        onlinePlatform=p.optString("onlinePlatform").takeIf{it.isNotBlank()},
                        attachmentLabel=p.optString("attachmentLabel").takeIf{it.isNotBlank()}, photoUrl=p.optString("photoUrl"),
                        createdAt=rowTimestamp(r,"created_at"), updatedAt=rowTimestamp(r,"updated_at")
                    ))
                }
            }.sortedWith(compareBy<EmpyrEvent>{if(it.status=="UPCOMING") 0 else 1}.thenBy{it.dateLabel}))
            kotlinx.coroutines.delay(15_000)
        }
    }

    private fun mapRegistration(r: JSONObject): EventRegistration {
        val p=rowPayload(r)
        return EventRegistration(
            id=r.optString("id"), userId=r.optString("user_id"), eventId=r.optString("event_id"),
            eventTitle=p.optString("eventTitle"), memberName=p.optString("memberName"), memberId=p.optString("memberId"),
            attendanceStatus=r.optString("attendance_status","REGISTERED"),
            createdAt=rowTimestamp(r,"created_at"), updatedAt=rowTimestamp(r,"updated_at")
        )
    }

    fun observeUserRegistrations(uid: String): Flow<List<EventRegistration>> = flow {
        require(requireUserId() == uid); val client=SupabaseRestClient(auth)
        while(true) {
            val rows=client.select("event_registrations",mapOf("user_id" to "eq.$uid"),order="created_at.desc",limit=1000)
            emit(buildList { for(i in 0 until rows.length()){ rows.optJSONObject(i)?.let{add(mapRegistration(it))} } })
            kotlinx.coroutines.delay(15_000)
        }
    }

    fun observeAllRegistrations(uid: String): Flow<List<EventRegistration>> = flow {
        require(requireUserId() == uid); val client=SupabaseRestClient(auth)
        while(true) {
            val rows=client.select("event_registrations",order="updated_at.desc",limit=1000)
            emit(buildList { for(i in 0 until rows.length()){ rows.optJSONObject(i)?.let{add(mapRegistration(it))} } })
            kotlinx.coroutines.delay(15_000)
        }
    }

    fun observeRecognitions(uid: String, asAdmin: Boolean): Flow<List<Recognition>> = flow {
        require(requireUserId() == uid); val client=SupabaseRestClient(auth)
        while(true) {
            val filters=if(asAdmin) emptyMap() else mapOf("status" to "eq.PUBLISHED")
            val rows=client.select("recognitions",filters,order="created_at.desc",limit=500)
            emit(buildList {
                for(i in 0 until rows.length()){
                    val r=rows.optJSONObject(i) ?: continue; val p=rowPayload(r)
                    add(Recognition(
                        id=r.optString("id"), recipientName=p.optString("recipientName"),
                        recipientMemberId=p.optString("recipientMemberId"), starshipName=p.optString("starshipName",OFFICIAL_STARSHIP_NAME),
                        awardTitle=p.optString("awardTitle"), category=p.optString("category","EXCELLENCE"),
                        citation=p.optString("citation"), seasonLabel=p.optString("seasonLabel"), status=r.optString("status","PUBLISHED"),
                        createdAt=rowTimestamp(r,"created_at"), updatedAt=rowTimestamp(r,"updated_at")
                    ))
                }
            })
            kotlinx.coroutines.delay(15_000)
        }
    }

    fun observeResources(uid: String, asAdmin: Boolean): Flow<List<ResourceDocument>> = flow {
        require(requireUserId() == uid); val client=SupabaseRestClient(auth)
        while(true) {
            val filters=if(asAdmin) emptyMap() else mapOf("status" to "eq.PUBLISHED")
            val rows=client.select("resources",filters,order="reference_code.asc",limit=500)
            emit(buildList {
                for(i in 0 until rows.length()){
                    val r=rows.optJSONObject(i) ?: continue; val p=rowPayload(r)
                    add(ResourceDocument(
                        id=r.optString("id"), title=p.optString("title"), description=p.optString("description"),
                        category=p.optString("category","GUIDELINES"), fileType=p.optString("fileType","PDF"),
                        fileSizeLabel=p.optString("fileSizeLabel","1.0 MB"), version=p.optString("version","v1.0"),
                        referenceCode=r.optString("reference_code",p.optString("referenceCode")), downloadUrl=p.optString("downloadUrl"),
                        status=r.optString("status","PUBLISHED"), createdAt=rowTimestamp(r,"created_at"), updatedAt=rowTimestamp(r,"updated_at")
                    ))
                }
            }.sortedBy{it.referenceCode})
            kotlinx.coroutines.delay(15_000)
        }
    }

    // --- PROFILE & ONBOARDING ---

    suspend fun ensureUserProfileExists(displayName: String?, email: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val adminBootstrap = isBootstrappedAdmin()
                val cleanName = displayName?.takeIf { it.isNotBlank() }
                    ?: email?.substringBefore("@")?.replace(".", " ")?.split(" ")
                        ?.joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
                    ?: "EMPYR Member"
                val initials = computeInitials(cleanName)
                val shortCode = uid.take(4).uppercase()
                val token = "tok_${uid.take(10).replace(Regex("[^a-zA-Z0-9]"), "")}_${shortId().take(8)}"
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName.take(100),
                    "fullName" to cleanName.take(100),
                    "empyrScreenName" to cleanName.take(100),
                    "memberId" to if (adminBootstrap) "EMP-2021-0001" else "EMP-2026-$shortCode",
                    "role" to if (adminBootstrap) "ADMIN" else "MEMBER",
                    "membershipStatus" to if (adminBootstrap) "ACTIVE" else "PENDING",
                    "tier" to if (adminBootstrap) "FOUNDER" else "APPLICANT",
                    "starshipId" to OFFICIAL_STARSHIP_ID,
                    "starshipName" to OFFICIAL_STARSHIP_NAME,
                    "position" to if (adminBootstrap) "Director General" else "Member Candidate",
                    "bio" to if (adminBootstrap) {
                        "Executive administrator of EMPYR INTERNATIONAL."
                    } else {
                        "New member applicant awaiting approval."
                    },
                    "joinedYear" to if (adminBootstrap) 2021L else 2026L,
                    "avatarInitials" to initials,
                    "email" to email?.take(160),
                    "verificationToken" to token,
                    "profileCompleted" to adminBootstrap,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                db.collection("verificationTokens").document(token).set(
                    mapOf(
                        "token" to token,
                        "userId" to uid,
                        "empyrScreenName" to cleanName.take(100),
                        "memberId" to if (adminBootstrap) "EMP-2021-0001" else "EMP-2026-$shortCode",
                        "membershipStatus" to if (adminBootstrap) "ACTIVE" else "PENDING",
                        "starshipName" to OFFICIAL_STARSHIP_NAME,
                        "position" to if (adminBootstrap) "Director General" else "Member Candidate",
                        "avatarInitials" to initials,
                        "valid" to adminBootstrap,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureOfficialStarshipExists(commanderName: String): Result<Unit> {
        requireUserId()
        val path = "starships/$OFFICIAL_STARSHIP_ID"
        return try {
            val ref = db.collection("starships").document(OFFICIAL_STARSHIP_ID)
            if (!ref.get().await().exists()) {
                ref.set(
                    mapOf(
                        "name" to OFFICIAL_STARSHIP_NAME,
                        "code" to "EMP-01",
                        "region" to "International",
                        "motto" to "TOGETHER WE RISE.",
                        "description" to "The official and only Starship of EMPYR INTERNATIONAL, uniting every approved member in one global community.",
                        "commanderName" to commanderName.ifBlank { "Administrator" }.take(100),
                        "memberCount" to 1L,
                        "foundedYear" to 2021L,
                        "specialty" to "Community & Leadership",
                        "headquarters" to "International",
                        "status" to "ACTIVE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun completeMemberRegistration(
        fullName: String,
        empyrScreenName: String,
        username: String,
        birthdayMonth: Long?,
        birthdayDay: Long?,
        birthdayYear: Long?,
        hideBirthday: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanFull = fullName.trim().take(100)
            val cleanScreen = empyrScreenName.trim().take(100)
            val cleanUser = username.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "").take(40)
            require(cleanFull.length >= 2) { "Please enter your full name." }
            require(cleanScreen.length >= 2) { "Please enter your EMPYR Screen Name." }
            require(cleanUser.length >= 3) { "Username must be at least 3 characters." }

            val userRef = db.collection("usernames").document(cleanUser)
            val existingUser = userRef.get().await()
            if (existingUser.exists() && existingUser.getString("userId") != uid) {
                return Result.failure(IllegalArgumentException("That username is already taken. Please choose another."))
            }
            if (!existingUser.exists()) {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to cleanUser,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val updates = mutableMapOf<String, Any>(
                "fullName" to cleanFull,
                "empyrScreenName" to cleanScreen,
                "displayName" to cleanScreen,
                "username" to cleanUser,
                "avatarInitials" to computeInitials(cleanScreen),
                "hideBirthday" to hideBirthday,
                "profileCompleted" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (birthdayMonth != null && birthdayDay != null) {
                updates["birthdayMonth"] = birthdayMonth.coerceIn(1L, 12L)
                updates["birthdayDay"] = birthdayDay.coerceIn(1L, 31L)
                if (birthdayYear != null) updates["birthdayYear"] = birthdayYear.coerceIn(1900L, 2026L)
                val bRef = db.collection("birthdays").document(uid)
                val bData = mapOf(
                    "userId" to uid,
                    "empyrScreenName" to cleanScreen,
                    "avatarInitials" to computeInitials(cleanScreen),
                    "month" to birthdayMonth.coerceIn(1L, 12L),
                    "day" to birthdayDay.coerceIn(1L, 31L),
                    "hidden" to hideBirthday,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (bRef.get().await().exists()) {
                    bRef.update(bData - "createdAt").await()
                } else {
                    bRef.set(bData).await()
                }
            }
            db.collection("users").document(uid).update(updates).await()
            val profileSync = JSONObject()
                .put("fullName", cleanFull)
                .put("displayName", cleanScreen)
                .put("empyrScreenName", cleanScreen)
                .put("username", cleanUser)
                .put("hideBirthday", hideBirthday)
            if (birthdayMonth != null && birthdayDay != null) {
                profileSync.put("birthdayMonth", birthdayMonth.coerceIn(1L, 12L))
                profileSync.put("birthdayDay", birthdayDay.coerceIn(1L, 31L))
            }
            if (birthdayYear != null) profileSync.put("birthdayYear", birthdayYear.coerceIn(1900L, 2026L))
            val sync = syncEditableProfile(profileSync)
            if (sync.isFailure && !sync.exceptionOrNull()!!.message.orEmpty().contains("not been migrated")) {
                return Result.failure(sync.exceptionOrNull()!!)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeNameChangeRequests(uid: String, canApprove: Boolean): Flow<List<NameChangeRequest>> = flow {
        require(uid.isNotBlank()) { "Authentication required." }
        val client = SupabaseRestClient(auth)
        while (true) {
            val filters = if (canApprove) {
                mapOf("status" to "eq.PENDING")
            } else {
                mapOf("requester_uid" to "eq.$uid")
            }
            val rows = client.select(
                table = "name_change_requests",
                filters = filters,
                order = "created_at.desc",
                limit = 500
            )
            val requests = buildList {
                for (index in 0 until rows.length()) {
                    val row = rows.optJSONObject(index) ?: continue
                    val created = row.optString("created_at").takeIf { it.isNotBlank() }
                        ?.let { runCatching { com.google.firebase.Timestamp(java.util.Date.from(java.time.Instant.parse(it))) }.getOrNull() }
                    val updated = row.optString("updated_at").takeIf { it.isNotBlank() }
                        ?.let { runCatching { com.google.firebase.Timestamp(java.util.Date.from(java.time.Instant.parse(it))) }.getOrNull() }
                    add(
                        NameChangeRequest(
                            id = row.optString("id"),
                            requesterUid = row.optString("requester_uid"),
                            requesterName = row.optString("requester_name"),
                            field = row.optString("field"),
                            currentValue = row.optString("current_value"),
                            requestedValue = row.optString("requested_value"),
                            status = row.optString("status", "PENDING"),
                            reviewerUid = row.optString("reviewer_uid").takeIf { it.isNotBlank() },
                            reviewerName = row.optString("reviewer_name").takeIf { it.isNotBlank() },
                            createdAt = created,
                            updatedAt = updated
                        )
                    )
                }
            }
            emit(requests)
            kotlinx.coroutines.delay(15_000)
        }
    }

    suspend fun submitOwnNameChange(
        field: String,
        requestedValue: String,
        requesterName: String,
        canEditDirectly: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanValue = requestedValue.trim().take(100)
        if (field !in setOf("FULL_NAME", "EMPYR_SCREEN_NAME")) {
            return Result.failure(IllegalArgumentException("Unsupported name field."))
        }
        if (cleanValue.length < 2) return Result.failure(IllegalArgumentException("Name must be at least 2 characters."))
        val path = "name_change_requests"
        return try {
            if (canEditDirectly) {
                // Keep the existing privileged edit workflow until its full admin profile path is migrated.
                val userRef = db.collection("users").document(uid)
                val user = userRef.get().await()
                require(user.exists()) { "Your member profile could not be found." }
                val currentValue = if (field == "FULL_NAME") user.getString("fullName").orEmpty()
                    else user.getString("empyrScreenName").orEmpty()
                if (currentValue == cleanValue) return Result.success(Unit)
                if (field == "FULL_NAME" && user.getBoolean("fullNameEditUsed") == true) {
                    return Result.failure(IllegalStateException("Your one-time Full Name edit has already been used."))
                }
                val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (field == "FULL_NAME") {
                    updates["fullName"] = cleanValue
                    updates["fullNameEditUsed"] = true
                } else {
                    updates["empyrScreenName"] = cleanValue
                    updates["displayName"] = cleanValue
                    updates["avatarInitials"] = computeInitials(cleanValue)
                }
                userRef.update(updates).await()
                val payload = if (field == "FULL_NAME") JSONObject().put("fullName", cleanValue)
                    .put("fullNameEditUsed", true)
                else JSONObject().put("empyrScreenName", cleanValue).put("displayName", cleanValue)
                    .put("avatarInitials", computeInitials(cleanValue))
                val sync = syncEditableProfile(payload)
                if (sync.isFailure) Log.w("EmpyrRepository", "Admin name change Supabase sync pending", sync.exceptionOrNull())
                return Result.success(Unit)
            }

            val client = SupabaseRestClient(auth)
            val profileRows = client.select(
                table = "member_profiles",
                filters = mapOf("user_id" to "eq.$uid"),
                select = "payload",
                limit = 1
            )
            val profile = profileRows.optJSONObject(0)
                ?: return Result.failure(IllegalStateException("Your member profile has not been migrated yet."))
            val profilePayload = profile.optJSONObject("payload")
                ?: return Result.failure(IllegalStateException("Your member profile data is unavailable."))
            val currentValue = if (field == "FULL_NAME") profilePayload.optString("fullName")
                else profilePayload.optString("empyrScreenName")
            if (currentValue == cleanValue) return Result.success(Unit)
            if (field == "FULL_NAME" && profilePayload.optBoolean("fullNameEditUsed", false)) {
                return Result.failure(IllegalStateException("Your one-time Full Name edit has already been used."))
            }
            val existing = client.select(
                table = "name_change_requests",
                filters = mapOf(
                    "requester_uid" to "eq.$uid",
                    "field" to "eq.$field",
                    "status" to "eq.PENDING"
                ),
                select = "id",
                limit = 1
            )
            if (existing.length() > 0) {
                return Result.failure(IllegalStateException("You already have a pending request for this name."))
            }
            val request = JSONObject()
                .put("id", UUID.randomUUID().toString())
                .put("requester_uid", uid)
                .put("requester_name", requesterName.trim().take(100).ifBlank { "EMPYR Member" })
                .put("field", field)
                .put("current_value", currentValue)
                .put("requested_value", cleanValue)
                .put("status", "PENDING")
                .put("payload", JSONObject())
            client.insert("name_change_requests", request)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("EmpyrRepository", "Supabase name-change request failed", e)
            Result.failure(e)
        }
    }

    suspend fun reviewNameChangeRequest(
        request: NameChangeRequest,
        approve: Boolean,
        reviewerName: String
    ): Result<Unit> {
        if (auth.currentUser?.uid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Not signed in"))
        }
        if (request.id.isBlank() || request.requesterUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid name change request."))
        }
        return SupabaseProfileSync.reviewNameChange(
            auth = auth,
            requestId = request.id,
            approve = approve,
            reviewerName = reviewerName
        )
    }

    suspend fun updateOwnProfile(
        displayName: String,
        bio: String,
        phone: String,
        position: String,
        empyrScreenName: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = mapOf(
                "bio" to bio.trim().take(500),
                "phone" to phone.trim().take(40),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Name and leadership-position changes use their dedicated approval/admin workflows.
            db.collection("users").document(uid).update(updates).await()
            val supabaseSync = syncEditableProfile(
                JSONObject()
                    .put("bio", bio.trim().take(500))
                    .put("phone", phone.trim().take(40))
            )
            if (supabaseSync.isFailure) {
                Log.w("EmpyrRepository", "Profile saved in Firestore but Supabase mirror sync is pending", supabaseSync.exceptionOrNull())
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncEditableProfile(profile: JSONObject): Result<Unit> =
        SupabaseProfileSync.sync(auth, profile)

    suspend fun updateOwnPhoto(photoBase64: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val clean: Any? = photoBase64?.takeIf { it.isNotBlank() }
            if (clean is String) {
                require(clean.length <= 600_000) { "Profile photo is too large. Please pick a smaller photo." }
            }
            val updates = mapOf<String, Any?>(
                "photoData" to clean,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()
            // Directory documents use generated IDs (dir_<uid>), not the raw auth UID.
            val directoryDocs = db.collection("directory").whereEqualTo("ownerUid", uid).get().await()
            directoryDocs.documents.forEach { directoryDoc -> directoryDoc.reference.update(updates).await() }
            val sync = syncEditableProfile(JSONObject().put("photoData", clean ?: JSONObject.NULL))
            if (sync.isFailure) return Result.failure(sync.exceptionOrNull()!!)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- EVENT RSVP & ATTENDANCE ---

    suspend fun rsvpToEvent(event: EmpyrEvent, memberName: String, memberId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val regId = "${event.id}_$uid"
        val regPath = "eventRegistrations/$regId"
        return try {
            require(event.id.isNotBlank()) { "Event ID missing." }
            val regRef = db.collection("eventRegistrations").document(regId)
            val existing = regRef.get().await()
            if (existing.exists()) {
                val prevStatus = existing.getString("attendanceStatus")
                regRef.update(
                    mapOf(
                        "attendanceStatus" to "REGISTERED",
                        "memberName" to memberName.take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (prevStatus == "CANCELLED") {
                    db.collection("events").document(event.id).update(
                        mapOf(
                            "registeredCount" to event.registeredCount + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "eventId" to event.id,
                    "eventTitle" to event.title.take(160),
                    "memberName" to memberName.take(100),
                    "memberId" to memberId.take(40),
                    "attendanceStatus" to "REGISTERED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                regRef.set(payload).await()
                db.collection("events").document(event.id).update(
                    mapOf(
                        "registeredCount" to event.registeredCount + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, regPath)
            Result.failure(e)
        }
    }

    suspend fun checkInEvent(registration: EventRegistration): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "eventRegistrations/${registration.id}"
        return try {
            db.collection("eventRegistrations").document(registration.id).update(
                mapOf(
                    "attendanceStatus" to "CHECKED_IN",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelEventRsvp(event: EmpyrEvent, registration: EventRegistration): Result<Unit> {
        val path = "eventRegistrations/${registration.id}"
        return try {
            db.collection("eventRegistrations").document(registration.id).update(
                mapOf(
                    "attendanceStatus" to "CANCELLED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (event.registeredCount > 0L) {
                db.collection("events").document(event.id).update(
                    mapOf(
                        "registeredCount" to (event.registeredCount - 1L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN OPERATIONS ---

    suspend fun seedSampleDataIfNeeded(adminName: String, force: Boolean = false): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            if (!force) {
                val existing = db.collection("starships").limit(1).get().await()
                if (!existing.isEmpty) {
                    return Result.success(0)
                }
            }
            val batch = db.batch()
            var count = 0
            SampleDataProvider.starships().forEach { (id, data) ->
                batch.set(db.collection("starships").document(id), data)
                count++
            }
            SampleDataProvider.directoryMembers().forEach { (id, data) ->
                batch.set(db.collection("directory").document(id), data)
                count++
            }
            SampleDataProvider.announcements(uid, adminName).forEach { (id, data) ->
                batch.set(db.collection("announcements").document(id), data)
                count++
            }
            SampleDataProvider.events().forEach { (id, data) ->
                batch.set(db.collection("events").document(id), data)
                count++
            }
            SampleDataProvider.recognitions().forEach { (id, data) ->
                batch.set(db.collection("recognitions").document(id), data)
                count++
            }
            SampleDataProvider.resources().forEach { (id, data) ->
                batch.set(db.collection("resources").document(id), data)
                count++
            }
            batch.commit().await()
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "sample_seed")
            Result.failure(e)
        }
    }

    suspend fun adminUpdateMember(
        targetUser: UserProfile,
        status: String,
        tier: String,
        starshipId: String,
        starshipName: String,
        position: String,
        adminName: String,
        role: String = targetUser.role
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "users/${targetUser.userId}"
        return try {
            val screenNameSafe = targetUser.publicScreenName.take(100)
            val shipIdSafe = OFFICIAL_STARSHIP_ID
            val shipNameSafe = OFFICIAL_STARSHIP_NAME
            val isBootstrappedTarget = targetUser.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
            val safeRole = if (isBootstrappedTarget) "ADMIN" else if (role == "ADMIN") "ADMIN" else "MEMBER"
            db.collection("users").document(targetUser.userId).update(
                mapOf(
                    "role" to safeRole,
                    "membershipStatus" to status,
                    "tier" to tier,
                    "starshipId" to shipIdSafe,
                    "starshipName" to shipNameSafe,
                    "position" to position.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            // Sync trusted admins/{uid} roster so Firestore rules grant/revoke full Admin permissions
            val adminRef = db.collection("admins").document(targetUser.userId)
            if (safeRole == "ADMIN") {
                val adminSnap = adminRef.get().await()
                if (adminSnap.exists()) {
                    adminRef.update(
                        mapOf(
                            "label" to screenNameSafe,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    adminRef.set(
                        mapOf(
                            "userId" to targetUser.userId,
                            "label" to screenNameSafe,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else if (!isBootstrappedTarget) {
                val adminSnap = adminRef.get().await()
                if (adminSnap.exists()) {
                    adminRef.delete().await()
                }
            }
            // Sync live QR verification token validity whenever admin changes status
            val token = targetUser.verificationToken?.takeIf { it.isNotBlank() }
            if (token != null) {
                val tokRef = db.collection("verificationTokens").document(token)
                if (tokRef.get().await().exists()) {
                    tokRef.update(
                        mapOf(
                            "empyrScreenName" to screenNameSafe,
                            "membershipStatus" to status,
                            "starshipName" to shipNameSafe,
                            "position" to position.ifBlank { "Member" }.take(100),
                            "valid" to (status == "ACTIVE" || status == "HONORARY"),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            // Sync approved member into published Directory
            if (status == "ACTIVE" || status == "HONORARY") {
                val dirId = "dir_${targetUser.userId.take(24).replace(Regex("[^a-zA-Z0-9_-]"), "")}"
                val dirRef = db.collection("directory").document(dirId)
                val existing = dirRef.get().await()
                if (existing.exists()) {
                    dirRef.update(
                        mapOf(
                            "fullName" to screenNameSafe,
                            "empyrScreenName" to screenNameSafe,
                            "position" to position.ifBlank { "Member" }.take(100),
                            "starshipId" to shipIdSafe,
                            "starshipName" to shipNameSafe,
                            "tier" to tier,
                            "status" to status,
                            "directoryStatus" to "PUBLISHED",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    dirRef.set(
                        mapOf(
                            "ownerUid" to targetUser.userId,
                            "fullName" to screenNameSafe,
                            "empyrScreenName" to screenNameSafe,
                            "memberId" to targetUser.memberId.take(40),
                            "position" to position.ifBlank { "Member" }.take(100),
                            "starshipId" to shipIdSafe,
                            "starshipName" to shipNameSafe,
                            "division" to "Member",
                            "tier" to tier,
                            "status" to status,
                            "directoryStatus" to "PUBLISHED",
                            "joinedYear" to targetUser.joinedYear,
                            "awardsCount" to 0L,
                            "bio" to targetUser.bio.take(500),
                            "avatarInitials" to targetUser.avatarInitials.ifBlank { computeInitials(screenNameSafe) },
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val roleNote = if (safeRole == "ADMIN") " [ADMIN]" else ""
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStarship(
        existingId: String?,
        name: String,
        code: String,
        region: String,
        motto: String,
        description: String,
        commanderName: String,
        headquarters: String,
        specialty: String,
        status: String,
        memberCount: Long,
        foundedYear: Long,
        adminName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val id = existingId?.takeIf { it.isNotBlank() } ?: "starship_${shortId()}"
        val path = "starships/$id"
        return try {
            require(name.trim().length >= 2) { "Starship name must be at least 2 characters." }
            require(code.trim().length >= 2) { "Code must be at least 2 characters." }
            if (existingId.isNullOrBlank()) {
                db.collection("starships").document(id).set(
                    mapOf(
                        "name" to name.trim().take(100),
                        "code" to code.trim().uppercase().take(20),
                        "region" to region.trim().take(80),
                        "motto" to motto.trim().take(200),
                        "description" to description.trim().take(1000),
                        "commanderName" to commanderName.trim().take(100),
                        "memberCount" to memberCount.coerceIn(0L, 10000L),
                        "foundedYear" to foundedYear.coerceIn(2000L, 2100L),
                        "specialty" to specialty.trim().take(120),
                        "headquarters" to headquarters.trim().take(120),
                        "status" to status,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                db.collection("starships").document(id).update(
                    mapOf(
                        "name" to name.trim().take(100),
                        "code" to code.trim().uppercase().take(20),
                        "region" to region.trim().take(80),
                        "motto" to motto.trim().take(200),
                        "description" to description.trim().take(1000),
                        "commanderName" to commanderName.trim().take(100),
                        "memberCount" to memberCount.coerceIn(0L, 10000L),
                        "foundedYear" to foundedYear.coerceIn(2000L, 2100L),
                        "specialty" to specialty.trim().take(120),
                        "headquarters" to headquarters.trim().take(120),
                        "status" to status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun publishAnnouncement(
        title: String,
        body: String,
        category: String,
        priority: String,
        pinned: Boolean,
        status: String,
        authorName: String,
        authorRole: String,
        publishedLabel: String
    ): Result<Unit> {
        val uid = requireUserId()
        val id = "ann_${shortId()}"
        val path = "announcements/$id"
        return try {
            require(title.trim().length >= 2) { "Title must be at least 2 characters." }
            require(body.trim().length >= 5) { "Announcement message must be at least 5 characters." }
            db.collection("announcements").document(id).set(
                mapOf(
                    "title" to title.trim().take(160),
                    "body" to body.trim().take(4000),
                    "category" to category,
                    "priority" to priority,
                    "authorName" to authorName.take(100),
                    "authorRole" to authorRole.take(100),
                    "authorUid" to uid,
                    "status" to status,
                    "pinned" to pinned,
                    "publishedLabel" to publishedLabel.take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateAnnouncement(
        id: String,
        title: String,
        body: String,
        category: String,
        priority: String,
        pinned: Boolean,
        status: String
    ): Result<Unit> {
        val path = "announcements/$id"
        return try {
            require(title.trim().length >= 2) { "Title must be at least 2 characters." }
            require(body.trim().length >= 5) { "Announcement message must be at least 5 characters." }
            db.collection("announcements").document(id).update(
                mapOf(
                    "title" to title.trim().take(160),
                    "body" to body.trim().take(4000),
                    "category" to category,
                    "priority" to priority,
                    "pinned" to pinned,
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(id: String, title: String, adminName: String): Result<Unit> {
        val uid = requireUserId()
        val path = "announcements/$id"
        return try {
            db.collection("announcements").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createEvent(
        title: String,
        description: String,
        dateLabel: String,
        timeLabel: String,
        location: String,
        category: String,
        starshipId: String,
        capacity: Long,
        dressCode: String,
        adminName: String,
        photoUrl: String = ""
    ): Result<Unit> {
        val uid = requireUserId()
        val id = "evt_${shortId()}"
        val path = "events/$id"
        return try {
            require(title.trim().length >= 2) { "Event title is required." }
            require(dateLabel.trim().isNotEmpty()) { "Event date is required." }
            require(location.trim().isNotEmpty()) { "Location is required." }
            db.collection("events").document(id).set(
                mapOf(
                    "title" to title.trim().take(160),
                    "description" to description.trim().take(2000),
                    "dateLabel" to dateLabel.trim().take(80),
                    "timeLabel" to timeLabel.trim().take(60),
                    "location" to location.trim().take(160),
                    "category" to category,
                    "starshipId" to starshipId.take(128),
                    "capacity" to capacity.coerceIn(1L, 50000L),
                    "registeredCount" to 0L,
                    "dressCode" to dressCode.trim().ifBlank { "Business Formal" }.take(80),
                    "photoUrl" to photoUrl.take(1000),
                    "status" to "UPCOMING",
                    "createdAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateEvent(
        event: EmpyrEvent,
        title: String,
        description: String,
        dateLabel: String,
        timeLabel: String,
        location: String,
        category: String,
        capacity: Long,
        dressCode: String,
        photoUrl: String
    ): Result<Unit> {
        val path = "events/${event.id}"
        return try {
            require(title.trim().length >= 2) { "Event title is required." }
            require(dateLabel.trim().isNotEmpty()) { "Event date is required." }
            require(location.trim().isNotEmpty()) { "Location is required." }
            db.collection("events").document(event.id).update(
                mapOf(
                    "title" to title.trim().take(160),
                    "description" to description.trim().take(2000),
                    "dateLabel" to dateLabel.trim().take(80),
                    "timeLabel" to timeLabel.trim().take(60),
                    "location" to location.trim().take(160),
                    "category" to category,
                    "capacity" to capacity.coerceIn(event.registeredCount.coerceAtLeast(1L), 50000L),
                    "dressCode" to dressCode.trim().ifBlank { "Business Formal" }.take(80),
                    "photoUrl" to photoUrl.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEvent(event: EmpyrEvent): Result<Unit> {
        val path = "events/${event.id}"
        return try {
            val registrations = db.collection("eventRegistrations")
                .whereEqualTo("eventId", event.id).get().await()
            registrations.documents.chunked(400).forEach { chunk ->
                db.runBatch { batch -> chunk.forEach { batch.delete(it.reference) } }.await()
            }
            db.collection("events").document(event.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEventStatus(event: EmpyrEvent, status: String, adminName: String): Result<Unit> {
        val uid = requireUserId()
        val path = "events/${event.id}"
        return try {
            db.collection("events").document(event.id).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRecognition(record: Recognition, recipientName: String, recipientMemberId: String, starshipName: String, awardTitle: String, category: String, citation: String, seasonLabel: String): Result<Unit> {
        val path = "recognitions/${record.id}"
        return try {
            require(recipientName.trim().isNotEmpty()) { "Recipient name is required." }
            require(awardTitle.trim().length >= 2) { "Award title is required." }
            db.collection("recognitions").document(record.id).update(
                mapOf(
                    "recipientName" to recipientName.trim().take(100),
                    "recipientMemberId" to recipientMemberId.trim().take(40),
                    "starshipName" to starshipName.trim().take(100),
                    "awardTitle" to awardTitle.trim().take(160),
                    "category" to category,
                    "citation" to citation.trim().take(1000),
                    "seasonLabel" to seasonLabel.trim().ifBlank { "2027 Honors" }.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRecognition(record: Recognition): Result<Unit> {
        val path = "recognitions/${record.id}"
        return try {
            db.collection("recognitions").document(record.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createRecognition(
        recipientName: String,
        recipientMemberId: String,
        starshipName: String,
        awardTitle: String,
        category: String,
        citation: String,
        seasonLabel: String,
        adminName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val id = "rec_${shortId()}"
        val path = "recognitions/$id"
        return try {
            require(recipientName.trim().isNotEmpty()) { "Recipient name is required." }
            require(awardTitle.trim().length >= 2) { "Award title is required." }
            db.collection("recognitions").document(id).set(
                mapOf(
                    "recipientName" to recipientName.trim().take(100),
                    "recipientMemberId" to recipientMemberId.trim().take(40),
                    "starshipName" to starshipName.trim().take(100),
                    "awardTitle" to awardTitle.trim().take(160),
                    "category" to category,
                    "citation" to citation.trim().take(1000),
                    "seasonLabel" to seasonLabel.trim().ifBlank { "2027 Honors" }.take(60),
                    "status" to "PUBLISHED",
                    "createdAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateResource(record: ResourceDocument, title: String, description: String, category: String, fileType: String, fileSizeLabel: String, version: String, referenceCode: String, downloadUrl: String): Result<Unit> {
        val path = "resources/${record.id}"
        return try {
            require(title.trim().length >= 2) { "Document title is required." }
            db.collection("resources").document(record.id).update(
                mapOf(
                    "title" to title.trim().take(160),
                    "description" to description.trim().take(1000),
                    "category" to category,
                    "fileType" to fileType,
                    "fileSizeLabel" to fileSizeLabel.trim().ifBlank { "1.0 MB" }.take(40),
                    "version" to version.trim().ifBlank { "v1.0" }.take(30),
                    "referenceCode" to referenceCode.trim().take(60),
                    "downloadUrl" to downloadUrl.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteResource(record: ResourceDocument): Result<Unit> {
        val path = "resources/${record.id}"
        return try {
            db.collection("resources").document(record.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createResource(
        title: String,
        description: String,
        category: String,
        fileType: String,
        fileSizeLabel: String,
        version: String,
        referenceCode: String,
        downloadUrl: String,
        adminName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val id = "res_${shortId()}"
        val path = "resources/$id"
        return try {
            require(title.trim().length >= 2) { "Document title is required." }
            db.collection("resources").document(id).set(
                mapOf(
                    "title" to title.trim().take(160),
                    "description" to description.trim().take(1000),
                    "category" to category,
                    "fileType" to fileType,
                    "fileSizeLabel" to fileSizeLabel.trim().ifBlank { "1.0 MB" }.take(40),
                    "version" to version.trim().ifBlank { "v1.0" }.take(30),
                    "referenceCode" to referenceCode.trim().take(60),
                    "downloadUrl" to downloadUrl.trim().take(500),
                    "status" to "PUBLISHED",
                    "createdAt" to FieldValue.serverTimestamp(),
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

    private fun shortId(): String = UUID.randomUUID().toString().replace("-", "").take(16)

    companion object {
        private const val SUPABASE_PROFILE_SYNC_URL =
            "https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/sync-profile-name"
        private const val SUPABASE_PUBLISHABLE_KEY =
            "sb_publishable_VoZRNB-cmtqN2IsHwT9ctg_r-l0IQRi"

        fun computeInitials(name: String): String {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> "EM"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts.first().first()}${parts.last().first()}".uppercase()
            }
        }
    }

}
