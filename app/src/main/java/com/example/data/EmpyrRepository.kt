package com.example.data

import android.content.Context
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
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

    fun observeAuditLogs(uid: String): Flow<List<AuditLog>> = flow {
        val path = "auditLogs"
        emitAll(
            db.collection("auditLogs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                        .take(50)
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
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName.take(100),
                    "memberId" to if (adminBootstrap) "EMP-2021-0001" else "EMP-2026-$shortCode",
                    "role" to if (adminBootstrap) "ADMIN" else "MEMBER",
                    "membershipStatus" to if (adminBootstrap) "ACTIVE" else "PENDING",
                    "tier" to if (adminBootstrap) "FOUNDER" else "APPLICANT",
                    "starshipId" to if (adminBootstrap) "starship_aurelia" else "",
                    "starshipName" to if (adminBootstrap) "Aurelia Vanguard" else "Pending Assignment",
                    "position" to if (adminBootstrap) "Director General" else "Member Candidate",
                    "bio" to if (adminBootstrap) {
                        "Executive administrator of EMPYR International overseeing global Starships and institutional governance."
                    } else {
                        "Registered candidate awaiting council confirmation and Starship assignment."
                    },
                    "joinedYear" to if (adminBootstrap) 2021L else 2026L,
                    "avatarInitials" to initials,
                    "email" to email?.take(160),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                appendAuditLog(
                    actorUid = uid,
                    actorName = cleanName,
                    action = "MEMBER_REGISTERED",
                    summary = if (adminBootstrap) "Director General initialized EMPYR CONNECT session." else "$cleanName registered for membership approval."
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOwnProfile(
        displayName: String,
        bio: String,
        phone: String,
        position: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Display name is required." }
            val updates = mapOf(
                "displayName" to cleanName,
                "bio" to bio.trim().take(500),
                "phone" to phone.trim().take(40),
                "position" to position.trim().take(100),
                "avatarInitials" to computeInitials(cleanName),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()
            appendAuditLog(uid, cleanName, "PROFILE_UPDATED", "Updated personal member profile details.")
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
            appendAuditLog(uid, memberName, "EVENT_RSVP", "Registered for ${event.title}.")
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
            appendAuditLog(uid, registration.memberName, "EVENT_CHECKIN", "Checked in to ${registration.eventTitle}.")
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
            appendAuditLog(uid, adminName, "SYSTEM_SEED", "Provisioned $count official EMPYR International sample records.")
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
        adminName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "users/${targetUser.userId}"
        return try {
            db.collection("users").document(targetUser.userId).update(
                mapOf(
                    "membershipStatus" to status,
                    "tier" to tier,
                    "starshipId" to starshipId,
                    "starshipName" to starshipName,
                    "position" to position.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            // Sync approved member into published Directory
            if (status == "ACTIVE" || status == "HONORARY") {
                val dirId = "dir_${targetUser.userId.take(24).replace(Regex("[^a-zA-Z0-9_-]"), "")}"
                val dirRef = db.collection("directory").document(dirId)
                val existing = dirRef.get().await()
                val shipIdSafe = starshipId.ifBlank { "starship_aurelia" }
                val shipNameSafe = starshipName.ifBlank { "Aurelia Vanguard" }
                if (existing.exists()) {
                    dirRef.update(
                        mapOf(
                            "fullName" to targetUser.displayName.take(100),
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
                            "fullName" to targetUser.displayName.take(100),
                            "memberId" to targetUser.memberId.take(40),
                            "position" to position.ifBlank { "Member" }.take(100),
                            "starshipId" to shipIdSafe,
                            "starshipName" to shipNameSafe,
                            "division" to "Fellowship",
                            "tier" to tier,
                            "status" to status,
                            "directoryStatus" to "PUBLISHED",
                            "joinedYear" to targetUser.joinedYear,
                            "awardsCount" to 0L,
                            "bio" to targetUser.bio.take(500),
                            "avatarInitials" to targetUser.avatarInitials.ifBlank { computeInitials(targetUser.displayName) },
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            appendAuditLog(uid, adminName, "MEMBER_UPDATED", "Set ${targetUser.displayName} to $status ($tier) in $starshipName.")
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
                appendAuditLog(uid, adminName, "STARSHIP_CREATED", "Chartered Starship $name ($code).")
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
                appendAuditLog(uid, adminName, "STARSHIP_UPDATED", "Updated Starship $name ($code).")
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
            appendAuditLog(uid, authorName, "ANNOUNCEMENT_PUBLISHED", "Published directive: ${title.trim().take(80)}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(id: String, title: String, adminName: String): Result<Unit> {
        val uid = requireUserId()
        val path = "announcements/$id"
        return try {
            db.collection("announcements").document(id).delete().await()
            appendAuditLog(uid, adminName, "ANNOUNCEMENT_DELETED", "Removed announcement: ${title.take(80)}")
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
        adminName: String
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
                    "status" to "UPCOMING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(uid, adminName, "EVENT_CREATED", "Scheduled event: ${title.trim().take(80)}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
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
            appendAuditLog(uid, adminName, "EVENT_STATUS", "Updated ${event.title} to $status.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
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
            appendAuditLog(uid, adminName, "RECOGNITION_ISSUED", "Conferred $awardTitle upon $recipientName.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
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
            appendAuditLog(uid, adminName, "RESOURCE_PUBLISHED", "Published resource: ${title.trim().take(80)}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun appendAuditLog(actorUid: String, actorName: String, action: String, summary: String) {
        try {
            val id = "log_${shortId()}"
            db.collection("auditLogs").document(id).set(
                mapOf(
                    "actorUid" to actorUid,
                    "actorName" to actorName.ifBlank { "EMPYR Member" }.take(100),
                    "action" to action.take(80),
                    "summary" to summary.take(400),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "auditLogs")
        }
    }

    private fun shortId(): String = UUID.randomUUID().toString().replace("-", "").take(16)

    companion object {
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
