package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Announcement
import com.example.data.AuditLog
import com.example.data.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.DirectoryMember
import com.example.data.EmpyrEvent
import com.example.data.EmpyrRepository
import com.example.data.EventRegistration
import com.example.data.Recognition
import com.example.data.ResourceDocument
import com.example.data.Starship
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class EmpyrViewModel(
    private val repository: EmpyrRepository,
    val currentUserId: String,
    private val userEmail: String?,
    private val userEmailVerified: Boolean,
    private val initialDisplayName: String?
) : ViewModel() {

    private val isBootstrappedAdmin: Boolean =
        userEmailVerified && userEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

    private val _statusMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val statusMessage: SharedFlow<String> = _statusMessage.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val isAdminDocState: StateFlow<Boolean> = repository.observeIsAdminDoc(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeCurrentUserProfile(currentUserId)
        .asUiState("Failed to load profile")

    val isAdmin: StateFlow<Boolean> = combine(isAdminDocState, userProfile) { hasAdminDoc, profileState ->
        val roleAdmin = (profileState as? UiState.Success)?.data?.role == "ADMIN"
        isBootstrappedAdmin || hasAdminDoc || roleAdmin
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), isBootstrappedAdmin)

    val starships: StateFlow<UiState<List<Starship>>> = isAdmin
        .flatMapLatest { admin -> repository.observeStarships(currentUserId, admin) }
        .asUiState("Failed to load Starships")

    val directoryMembers: StateFlow<UiState<List<DirectoryMember>>> = isAdmin
        .flatMapLatest { admin -> repository.observeDirectory(currentUserId, admin) }
        .asUiState("Failed to load member directory")

    val announcements: StateFlow<UiState<List<Announcement>>> = isAdmin
        .flatMapLatest { admin -> repository.observeAnnouncements(currentUserId, admin) }
        .asUiState("Failed to load announcements")

    val events: StateFlow<UiState<List<EmpyrEvent>>> = isAdmin
        .flatMapLatest { admin -> repository.observeEvents(currentUserId, admin) }
        .asUiState("Failed to load events")

    val userRegistrations: StateFlow<UiState<List<EventRegistration>>> =
        repository.observeUserRegistrations(currentUserId)
            .asUiState("Failed to load your event registrations")

    val recognitions: StateFlow<UiState<List<Recognition>>> = isAdmin
        .flatMapLatest { admin -> repository.observeRecognitions(currentUserId, admin) }
        .asUiState("Failed to load recognitions")

    val resources: StateFlow<UiState<List<ResourceDocument>>> = isAdmin
        .flatMapLatest { admin -> repository.observeResources(currentUserId, admin) }
        .asUiState("Failed to load resources")

    // Admin-only streams gated behind isAdmin so non-admin users never trigger PERMISSION_DENIED
    val allUsersForAdmin: StateFlow<UiState<List<UserProfile>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllUsers(currentUserId) else flowOf(emptyList())
        }
        .asUiState("Failed to load registered accounts")

    val allRegistrationsForAdmin: StateFlow<UiState<List<EventRegistration>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllRegistrations(currentUserId) else flowOf(emptyList())
        }
        .asUiState("Failed to load attendance roster")

    val auditLogs: StateFlow<UiState<List<AuditLog>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAuditLogs(currentUserId) else flowOf(emptyList())
        }
        .asUiState("Failed to load activity log")

    private fun <T> Flow<T>.asUiState(fallback: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "$fallback: ${root.message}", root)
                emit(UiState.Error(friendlyFirestoreMessage(root)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            repository.ensureUserProfileExists(initialDisplayName, userEmail)
                .onFailure { _statusMessage.tryEmit(friendlyFirestoreMessage(it)) }
            if (isBootstrappedAdmin) {
                val name = currentMemberName()
                repository.seedSampleDataIfNeeded(adminName = name, force = false)
            }
        }
    }

    private fun currentMemberName(): String {
        val loaded = (userProfile.value as? UiState.Success)?.data?.displayName
        return loaded?.takeIf { it.isNotBlank() }
            ?: initialDisplayName?.takeIf { it.isNotBlank() }
            ?: userEmail?.substringBefore("@")
            ?: "EMPYR Member"
    }

    private fun currentMemberId(): String =
        (userProfile.value as? UiState.Success)?.data?.memberId ?: "EMP-2026"

    private fun currentRoleLabel(): String =
        (userProfile.value as? UiState.Success)?.data?.position ?: if (isAdmin.value) "Director General" else "Member"

    fun seedSampleDataNow() {
        runAction("Sample data restored to Firestore.") {
            repository.seedSampleDataIfNeeded(adminName = currentMemberName(), force = true)
        }
    }

    fun updateOwnProfile(displayName: String, bio: String, phone: String, position: String) {
        runAction("Profile updated.") {
            repository.updateOwnProfile(displayName, bio, phone, position)
        }
    }

    fun rsvpToEvent(event: EmpyrEvent) {
        runAction("RSVP confirmed for ${event.title}.") {
            repository.rsvpToEvent(event, currentMemberName(), currentMemberId())
        }
    }

    fun checkInToEvent(registration: EventRegistration) {
        runAction("Attendance checked in for ${registration.eventTitle}.") {
            repository.checkInEvent(registration)
        }
    }

    fun cancelRsvp(event: EmpyrEvent, registration: EventRegistration) {
        runAction("Registration cancelled.") {
            repository.cancelEventRsvp(event, registration)
        }
    }

    fun adminUpdateMember(
        target: UserProfile,
        status: String,
        tier: String,
        starshipId: String,
        starshipName: String,
        position: String
    ) {
        runAction("${target.displayName} updated to $status.") {
            repository.adminUpdateMember(target, status, tier, starshipId, starshipName, position, currentMemberName())
        }
    }

    fun adminSaveStarship(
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
        foundedYear: Long
    ) {
        val msg = if (existingId.isNullOrBlank()) "Starship $name chartered." else "Starship $name updated."
        runAction(msg) {
            repository.saveStarship(
                existingId, name, code, region, motto, description,
                commanderName, headquarters, specialty, status, memberCount, foundedYear,
                currentMemberName()
            )
        }
    }

    fun adminPublishAnnouncement(
        title: String,
        body: String,
        category: String,
        priority: String,
        pinned: Boolean,
        status: String
    ) {
        val label = SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date())
        runAction(if (status == "PUBLISHED") "Announcement published." else "Draft saved.") {
            repository.publishAnnouncement(
                title, body, category, priority, pinned, status,
                currentMemberName(), currentRoleLabel(), label
            )
        }
    }

    fun adminDeleteAnnouncement(announcement: Announcement) {
        runAction("Announcement removed.") {
            repository.deleteAnnouncement(announcement.id, announcement.title, currentMemberName())
        }
    }

    fun adminCreateEvent(
        title: String,
        description: String,
        dateLabel: String,
        timeLabel: String,
        location: String,
        category: String,
        starshipId: String,
        capacity: Long,
        dressCode: String
    ) {
        runAction("Event \"$title\" created.") {
            repository.createEvent(
                title, description, dateLabel, timeLabel, location,
                category, starshipId, capacity, dressCode, currentMemberName()
            )
        }
    }

    fun adminUpdateEventStatus(event: EmpyrEvent, status: String) {
        runAction("Event marked $status.") {
            repository.updateEventStatus(event, status, currentMemberName())
        }
    }

    fun adminCreateRecognition(
        recipientName: String,
        recipientMemberId: String,
        starshipName: String,
        awardTitle: String,
        category: String,
        citation: String,
        seasonLabel: String
    ) {
        runAction("Honor conferred upon $recipientName.") {
            repository.createRecognition(
                recipientName, recipientMemberId, starshipName,
                awardTitle, category, citation, seasonLabel, currentMemberName()
            )
        }
    }

    fun adminCreateResource(
        title: String,
        description: String,
        category: String,
        fileType: String,
        fileSizeLabel: String,
        version: String,
        referenceCode: String,
        downloadUrl: String
    ) {
        runAction("Resource published.") {
            repository.createResource(
                title, description, category, fileType, fileSizeLabel,
                version, referenceCode, downloadUrl, currentMemberName()
            )
        }
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            result.fold(
                onSuccess = { _statusMessage.tryEmit(successMessage) },
                onFailure = { _statusMessage.tryEmit(friendlyFirestoreMessage(it)) }
            )
        }
    }

    private companion object {
        const val TAG = "EmpyrVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
