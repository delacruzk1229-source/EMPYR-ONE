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

    // --- STREAMS ---

    fun observeCurrentUserProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    fun observeIsAdminDoc(uid: String): Flow<Boolean> = flow {
        val path = "admins/$uid"
        emitAll(
            db.collection("admins").document(uid)
                .snapshots()
                .map { it.exists() }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(false)
                }
        )
    }

    fun observeAllUsers(uid: String): Flow<List<UserProfile>> = flow {
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeDirectory(uid: String, asAdmin: Boolean): Flow<List<DirectoryMember>> = flow {
        val path = "directory"
        val query = if (asAdmin) {
            db.collection("directory")
        } else {
            db.collection("directory").whereEqualTo("directoryStatus", "PUBLISHED")
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(DirectoryMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.fullName.lowercase() }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeStarships(uid: String, asAdmin: Boolean): Flow<List<Starship>> = flow {
        val path = "starships"
        val query = if (asAdmin) {
            db.collection("starships")
        } else {
            db.collection("starships").whereIn("status", listOf("ACTIVE", "CHARTERING"))
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Starship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.code }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeAnnouncements(uid: String, asAdmin: Boolean): Flow<List<Announcement>> = flow {
        val path = "announcements"
        val query = if (asAdmin) {
            db.collection("announcements")
        } else {
            db.collection("announcements").whereEqualTo("status", "PUBLISHED")
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Announcement> { it.pinned }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeEvents(uid: String, asAdmin: Boolean): Flow<List<EmpyrEvent>> = flow {
        val path = "events"
        val query = if (asAdmin) {
            db.collection("events")
        } else {
            db.collection("events").whereIn("status", listOf("UPCOMING", "COMPLETED"))
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(EmpyrEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<EmpyrEvent> { if (it.status == "UPCOMING") 0 else 1 }
                                .thenBy { it.dateLabel }
                        )
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeUserRegistrations(uid: String): Flow<List<EventRegistration>> = flow {
        val path = "eventRegistrations"
        emitAll(
            db.collection("eventRegistrations")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EventRegistration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeAllRegistrations(uid: String): Flow<List<EventRegistration>> = flow {
        val path = "eventRegistrations"
        emitAll(
            db.collection("eventRegistrations")
                .snapshots()
                .map { snap ->
                    snap.toObjects(EventRegistration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeRecognitions(uid: String, asAdmin: Boolean): Flow<List<Recognition>> = flow {
        val path = "recognitions"
        val query = if (asAdmin) {
            db.collection("recognitions")
        } else {
            db.collection("recognitions").whereEqualTo("status", "PUBLISHED")
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Recognition::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeResources(uid: String, asAdmin: Boolean): Flow<List<ResourceDocument>> = flow {
        val path = "resources"
        val query = if (asAdmin) {
            db.collection("resources")
        } else {
            db.collection("resources").whereEqualTo("status", "PUBLISHED")
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ResourceDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.referenceCode }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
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

    fun observeNameChangeRequests(uid: String, canApprove: Boolean): Flow<List<NameChangeRequest>> {
        val query = if (canApprove) {
            db.collection("nameChangeRequests").whereEqualTo("status", "PENDING")
        } else {
            db.collection("nameChangeRequests").whereEqualTo("requesterUid", uid)
        }
        return query.snapshots().map { snapshot ->
            snapshot.toObjects(NameChangeRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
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
        val path = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val user = userRef.get().await()
            require(user.exists()) { "Your member profile could not be found." }
            val currentValue = if (field == "FULL_NAME") {
                user.getString("fullName").orEmpty()
            } else {
                user.getString("empyrScreenName").orEmpty()
            }
            if (currentValue == cleanValue) return Result.success(Unit)
            if (field == "FULL_NAME" && user.getBoolean("fullNameEditUsed") == true) {
                return Result.failure(IllegalStateException("Your one-time Full Name edit has already been used."))
            }

            if (canEditDirectly) {
                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (field == "FULL_NAME") {
                    updates["fullName"] = cleanValue
                    updates["fullNameEditUsed"] = true
                } else {
                    updates["empyrScreenName"] = cleanValue
                    updates["displayName"] = cleanValue
                    updates["avatarInitials"] = computeInitials(cleanValue)
                }
                userRef.update(updates).await()
                runCatching {
                    val directory = db.collection("directory").whereEqualTo("ownerUid", uid).get().await()
                    directory.documents.forEach { doc ->
                        val directoryUpdates = if (field == "FULL_NAME") {
                            mapOf("fullName" to cleanValue, "updatedAt" to FieldValue.serverTimestamp())
                        } else {
                            mapOf(
                                "empyrScreenName" to cleanValue,
                                "avatarInitials" to computeInitials(cleanValue),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        }
                        doc.reference.update(directoryUpdates).await()
                    }
                }
                if (field == "EMPYR_SCREEN_NAME") {
                    runCatching {
                        db.collection("verificationTokens").whereEqualTo("userId", uid).get().await()
                            .documents.forEach { it.reference.update("empyrScreenName", cleanValue).await() }
                    }
                }
                val syncPayload = if (field == "FULL_NAME") {
                    JSONObject().put("fullName", cleanValue)
                } else {
                    JSONObject().put("empyrScreenName", cleanValue)
                        .put("displayName", cleanValue)
                        .put("avatarInitials", computeInitials(cleanValue))
                }
                val sync = syncEditableProfile(syncPayload)
                if (sync.isFailure) Log.w("EmpyrRepository", "Name changed in Firestore; Supabase mirror sync pending", sync.exceptionOrNull())
                return Result.success(Unit)
            }

            val pending = db.collection("nameChangeRequests")
                .whereEqualTo("requesterUid", uid)
                .get().await()
            if (pending.documents.any { doc ->
                    doc.getString("field") == field && doc.getString("status") == "PENDING"
                }) {
                return Result.failure(IllegalStateException("You already have a pending request for this name."))
            }
            val requestRef = db.collection("nameChangeRequests").document()
            requestRef.set(
                mapOf(
                    "requesterUid" to uid,
                    "requesterName" to requesterName.take(100),
                    "field" to field,
                    "currentValue" to currentValue,
                    "requestedValue" to cleanValue,
                    "status" to "PENDING",
                    "reviewerUid" to null,
                    "reviewerName" to null,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (canEditDirectly) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewNameChangeRequest(
        request: NameChangeRequest,
        approve: Boolean,
        reviewerName: String
    ): Result<Unit> {
        val reviewerUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (request.id.isBlank() || request.requesterUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid name change request."))
        }
        return try {
            val requestRef = db.collection("nameChangeRequests").document(request.id)
            val freshRequest = requestRef.get().await()
            require(freshRequest.exists() && freshRequest.getString("status") == "PENDING") {
                "This request has already been reviewed."
            }
            val field = freshRequest.getString("field").orEmpty()
            val requestedValue = freshRequest.getString("requestedValue").orEmpty().trim().take(100)
            require(field in setOf("FULL_NAME", "EMPYR_SCREEN_NAME") && requestedValue.length >= 2) {
                "This name change request is invalid."
            }

            val batch = db.batch()
            val userRef = db.collection("users").document(request.requesterUid)
            if (approve) {
                val target = userRef.get().await()
                require(target.exists()) { "The member profile no longer exists." }
                if (field == "FULL_NAME") {
                    require(target.getBoolean("fullNameEditUsed") != true) {
                        "The member has already used their one-time Full Name edit."
                    }
                    batch.update(userRef, mapOf(
                        "fullName" to requestedValue,
                        "fullNameEditUsed" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ))
                } else {
                    batch.update(userRef, mapOf(
                        "empyrScreenName" to requestedValue,
                        "displayName" to requestedValue,
                        "avatarInitials" to computeInitials(requestedValue),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ))
                }
            }
            batch.update(requestRef, mapOf(
                "status" to if (approve) "APPROVED" else "REJECTED",
                "reviewerUid" to reviewerUid,
                "reviewerName" to reviewerName.take(100),
                "updatedAt" to FieldValue.serverTimestamp()
            ))
            batch.commit().await()

            if (approve) {
                runCatching {
                    val directory = db.collection("directory").whereEqualTo("ownerUid", request.requesterUid).get().await()
                    directory.documents.forEach { doc ->
                        val updates = if (field == "FULL_NAME") {
                            mapOf("fullName" to requestedValue, "updatedAt" to FieldValue.serverTimestamp())
                        } else {
                            mapOf(
                                "empyrScreenName" to requestedValue,
                                "avatarInitials" to computeInitials(requestedValue),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        }
                        doc.reference.update(updates).await()
                    }
                }
                if (field == "EMPYR_SCREEN_NAME") {
                    runCatching {
                        db.collection("verificationTokens").whereEqualTo("userId", request.requesterUid).get().await()
                            .documents.forEach { it.reference.update("empyrScreenName", requestedValue).await() }
                    }
                }
                val syncPayload = if (field == "FULL_NAME") {
                    JSONObject().put("fullName", requestedValue)
                } else {
                    JSONObject().put("empyrScreenName", requestedValue)
                        .put("displayName", requestedValue)
                        .put("avatarInitials", computeInitials(requestedValue))
                }
                val sync = syncEditableProfile(syncPayload)
                if (sync.isFailure) Log.w("EmpyrRepository", "Approved name change saved; Supabase mirror sync pending", sync.exceptionOrNull())
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "nameChangeRequests/${request.id}")
            Result.failure(e)
        }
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
