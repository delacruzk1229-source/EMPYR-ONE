package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Announcement
import com.example.data.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.BirthdayRecord
import com.example.data.ChatMessage
import com.example.data.CommunityComment
import com.example.data.CommunityImage
import com.example.data.CommunityPost
import com.example.data.Conversation
import com.example.data.DirectoryMember
import com.example.data.DownloadPortalConfig
import com.example.data.EmpyrEvent
import com.example.data.NameChangeRequest
import com.example.data.EmpyrNotification
import com.example.data.EmpyrRepository
import com.example.data.EmpyrSocialRepository
import com.example.data.EventRegistration
import com.example.data.OFFICIAL_STARSHIP_ID
import com.example.data.OFFICIAL_STARSHIP_NAME
import com.example.data.Recognition
import com.example.data.ResourceDocument
import com.example.data.Starship
import com.example.data.UiState
import com.example.data.UserPreferences
import com.example.data.UserProfile
import com.example.data.VerificationTokenRecord
import com.example.data.friendlyDataSourceMessage
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class PostLoginStep {
    LOADING,
    COMPLETE_REGISTRATION,
    MOOD_CHECK,
    ANNOUNCEMENT_POPUP,
    BIRTHDAY_POPUP,
    COMMUNITY_INTRO,
    READY
}

@OptIn(ExperimentalCoroutinesApi::class)
class EmpyrViewModel(
    private val repository: EmpyrRepository,
    private val socialRepository: EmpyrSocialRepository,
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

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _timeZoneId = MutableStateFlow(TimeZone.getDefault().id)
    val timeZoneId: StateFlow<String> = _timeZoneId.asStateFlow()

    private val _postLoginStep = MutableStateFlow(PostLoginStep.LOADING)
    val postLoginStep: StateFlow<PostLoginStep> = _postLoginStep.asStateFlow()

    private var postLoginInitialized = false

    // Local-only DM drafts are never written to Supabase until the first message is sent.
    private val draftConversations = mutableMapOf<String, Conversation>()
    private val pendingChatMessages = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    private val selfConversationId = MutableStateFlow<String?>(null)
    private var selfConversationPreparation: Job? = null
    private val preparedMemberConversationIds = mutableMapOf<String, String>()
    private val memberConversationPreparations = mutableMapOf<String, Job>()

    private val isAdminDocState: StateFlow<Boolean> = repository.observeIsAdminDoc(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeCurrentUserProfile(currentUserId)
        .asUiState("Failed to load profile")

    val isAdmin: StateFlow<Boolean> = combine(isAdminDocState, userProfile) { hasAdminDoc, profileState ->
        val roleAdmin = (profileState as? UiState.Success)?.data?.role == "ADMIN"
        isBootstrappedAdmin || hasAdminDoc || roleAdmin
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), isBootstrappedAdmin)

    val canEditOwnFullNameWithoutLimit: StateFlow<Boolean> = combine(isAdmin, userProfile) { admin, profileState ->
        val profile = (profileState as? UiState.Success)?.data
        val position = profile?.position?.trim()?.uppercase().orEmpty()
        val status = profile?.membershipStatus?.trim()?.uppercase().orEmpty()
        val genericPositions = setOf("", "MEMBER", "MEMBER CANDIDATE", "PENDING", "SUSPENDED")
        admin || (position !in genericPositions && status !in setOf("PENDING", "SUSPENDED"))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), isBootstrappedAdmin)

    val canApproveNameChanges: StateFlow<Boolean> = combine(isAdmin, userProfile) { admin, profileState ->
        val profile = (profileState as? UiState.Success)?.data
        val leadership = setOf("FOUNDER", "OFFICER", "CO-FOUNDER", "COMMANDER")
        admin || profile?.role.equals("ADMIN", ignoreCase = true) ||
            (profile?.position?.trim()?.uppercase()?.let { it in leadership } == true) ||
            (profile?.tier?.trim()?.uppercase()?.let { it in leadership } == true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), isBootstrappedAdmin)

    val nameChangeRequests: StateFlow<UiState<List<NameChangeRequest>>> = canApproveNameChanges
        .flatMapLatest { canApprove ->
            repository.observeNameChangeRequests(currentUserId, canApprove)
        }
        .asUiState("Failed to load name change requests")

    val isApprovedMember: StateFlow<Boolean> = combine(isAdmin, userProfile) { admin, profileState ->
        val profile = (profileState as? UiState.Success)?.data
        admin || (profile?.isApprovedMember == true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), isBootstrappedAdmin)

    val starships: StateFlow<UiState<List<Starship>>> = isAdmin
        .flatMapLatest { admin -> repository.observeStarships(currentUserId, admin) }
        .asUiState("Failed to load Starship")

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

    // Social, Birthdays, Preferences & Notifications
    private val optimisticPreferences = MutableStateFlow<UserPreferences?>(null)
    private val serverPreferences: StateFlow<UserPreferences> = socialRepository.observePreferences(currentUserId)
        .map { it ?: UserPreferences(userId = currentUserId, timeZoneId = TimeZone.getDefault().id) }
        .catch { emit(UserPreferences(userId = currentUserId, timeZoneId = TimeZone.getDefault().id)) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            UserPreferences(userId = currentUserId, timeZoneId = TimeZone.getDefault().id)
        )
    val preferences: StateFlow<UserPreferences> = combine(serverPreferences, optimisticPreferences) { server, optimistic ->
        optimistic ?: server
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        UserPreferences(userId = currentUserId, timeZoneId = TimeZone.getDefault().id)
    )

    val birthdays: StateFlow<UiState<List<BirthdayRecord>>> = socialRepository.observeBirthdays(currentUserId)
        .asUiState("Failed to load birthdays")

    val communityPosts: StateFlow<UiState<List<CommunityPost>>> = socialRepository.observeCommunityPosts(currentUserId)
        .asUiState("Failed to load community feed")

    val notifications: StateFlow<UiState<List<EmpyrNotification>>> = socialRepository.observeNotifications(currentUserId)
        .asUiState("Failed to load notifications")

    val downloadPortalConfig: StateFlow<DownloadPortalConfig> = socialRepository.observeDownloadPortalConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DownloadPortalConfig())

    private val optimisticConversationPreviews = MutableStateFlow<Map<String, Conversation>>(emptyMap())
    private val optimisticDeletedConversationIds = MutableStateFlow<Set<String>>(emptySet())
    private val _isDeletingChatMessage = MutableStateFlow(false)
    private val _addingGroupMembers = MutableStateFlow<Set<String>>(emptySet())
    val addingGroupMembers: StateFlow<Set<String>> = _addingGroupMembers.asStateFlow()
    val isDeletingChatMessage: StateFlow<Boolean> = _isDeletingChatMessage.asStateFlow()
    private val optimisticDeletedChatMessages = MutableStateFlow<Map<String, Set<String>>>(emptyMap())

    // Strictly gated behind isApprovedMember so Pending applicants NEVER query conversations.
    // A locally deleted latest message updates its inbox preview immediately; the override is
    // cleared when the server's realtime snapshot catches up with the optimistic preview.
    private val baseConversations: StateFlow<UiState<List<Conversation>>> = isApprovedMember
        .flatMapLatest { approved ->
            if (approved) socialRepository.observeConversations(currentUserId) else flowOf(emptyList())
        }
        .onEach { serverConversations ->
            val overrides = optimisticConversationPreviews.value
            if (overrides.isNotEmpty()) {
                val remaining = overrides.filter { (conversationId, preview) ->
                    val server = serverConversations.firstOrNull { it.id == conversationId }
                        ?: return@filter true
                    val membershipMatches = server.participantUids.toSet() == preview.participantUids.toSet()
                    val matchesPreview = server.lastMessage == preview.lastMessage &&
                        server.lastSenderUid == preview.lastSenderUid &&
                        server.lastMessageAt == preview.lastMessageAt &&
                        membershipMatches &&
                        (currentUserId !in server.pinnedFor) == (currentUserId !in preview.pinnedFor) &&
                        (currentUserId in server.archivedFor) == (currentUserId in preview.archivedFor)
                    val previewMessageAt = preview.lastMessageAt?.toDate()
                    val serverHasNewerMessage = previewMessageAt != null &&
                        server.lastMessageAt?.toDate()?.after(previewMessageAt) == true
                    // Do not discard a just-sent/deleted preview merely because an
                    // unrelated conversation update has a newer updated_at timestamp.
                    // Only a matching message snapshot or a genuinely newer message wins.
                    !matchesPreview && (!serverHasNewerMessage || !membershipMatches)
                }
                if (remaining != overrides) optimisticConversationPreviews.value = remaining
            }
        }
        .asUiState("Failed to load messages")

    val conversations: StateFlow<UiState<List<Conversation>>> =
        combine(baseConversations, optimisticConversationPreviews, optimisticDeletedConversationIds) { state, previews, deletedIds ->
            when (state) {
                is UiState.Success -> UiState.Success(
                    state.data
                        .filterNot { it.id in deletedIds }
                        .map { conversation -> previews[conversation.id] ?: conversation }
                        .sortedWith(
                            compareByDescending<Conversation> { currentUserId in it.pinnedFor }
                                .thenByDescending {
                                    it.lastMessageAt?.toDate()?.time
                                        ?: it.updatedAt?.toDate()?.time
                                        ?: 0L
                                }
                        )
                )
                else -> state
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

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

    private fun <T> Flow<T>.asUiState(fallback: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val cancellation = generateSequence(error) { it.cause }
                    .filterIsInstance<CancellationException>()
                    .firstOrNull()
                if (cancellation != null) throw cancellation
                val root = generateSequence(error) { it.cause }.lastOrNull() ?: error
                Log.w(TAG, "$fallback: ${root.message}", root)
                emit(UiState.Error(friendlyDataSourceMessage(root)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            preferences.collect { savedPreferences ->
                if (savedPreferences.timeZoneId.isNotBlank()) {
                    _timeZoneId.value = savedPreferences.timeZoneId
                }
            }
        }
        // Prepare the personal notes conversation in the background as soon as the
        // account is approved, so tapping My Notes can navigate without a network wait.
        viewModelScope.launch {
            isApprovedMember.collect { approved ->
                if (approved) prepareSelfConversation()
            }
        }
        viewModelScope.launch {
            repository.ensureUserProfileExists(initialDisplayName, userEmail)
                .onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
            if (isBootstrappedAdmin) {
                repository.ensureOfficialStarshipExists(currentMemberName())
            }
        }
        viewModelScope.launch {
            userProfile.collect { state ->
                if (state is UiState.Success) {
                    val profile = state.data
                    if (profile != null && profile.verificationToken.isNullOrBlank()) {
                        socialRepository.syncVerificationTokenForUser(profile)
                            .onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
                    }
                    if (!postLoginInitialized && profile != null) {
                        postLoginInitialized = true
                        delay(1100L)
                        _postLoginStep.value = if (profile.profileCompleted != true && !isBootstrappedAdmin) {
                            PostLoginStep.COMPLETE_REGISTRATION
                        } else {
                            // Returning members go straight to the app. Daily check-ins and
                            // first-run announcements/birthday/feed introductions are not replayed
                            // after sign-out or app restart.
                            PostLoginStep.READY
                        }
                    }
                } else if (state is UiState.Error && !postLoginInitialized) {
                    // A temporary profile read failure must not trap the signed-in user
                    // on an endless splash screen. The app shell may open, while all
                    // admin/member permissions remain fail-closed until profile data loads.
                    postLoginInitialized = true
                    _statusMessage.tryEmit("Your profile couldn't be loaded. Some features may be unavailable until you reconnect.")
                    _postLoginStep.value = PostLoginStep.READY
                }
            }
        }
    }

    fun advancePostLoginStep(next: PostLoginStep) {
        _postLoginStep.value = next
    }

    fun refreshTimeZone() {
        val detected = TimeZone.getDefault().id
        if (detected != _timeZoneId.value) {
            _timeZoneId.value = detected
        }
    }

    fun triggerRefresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            refreshTimeZone()
            delay(500L)
            _isRefreshing.value = false
        }
    }

    private fun currentMemberName(): String {
        val loaded = (userProfile.value as? UiState.Success)?.data?.publicScreenName
        return loaded?.takeIf { it.isNotBlank() }
            ?: initialDisplayName?.takeIf { it.isNotBlank() }
            ?: userEmail?.substringBefore("@")
            ?: "EMPYR Member"
    }

    private fun currentMemberInitials(): String =
        (userProfile.value as? UiState.Success)?.data?.avatarInitials?.ifBlank { "EM" } ?: "EM"

    private fun currentMemberId(): String =
        (userProfile.value as? UiState.Success)?.data?.memberId ?: "EMP-2026"

    private fun currentRoleLabel(): String =
        (userProfile.value as? UiState.Success)?.data?.position ?: if (isAdmin.value) "Director General" else "Member"

    fun seedSampleDataNow() {
        runAction("Official Starship checked in Supabase.") {
            repository.ensureOfficialStarshipExists(commanderName = currentMemberName())
        }
    }

    fun completeMemberRegistration(
        fullName: String,
        empyrScreenName: String,
        username: String,
        birthdayMonth: Long?,
        birthdayDay: Long?,
        birthdayYear: Long?,
        hideBirthday: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.completeMemberRegistration(
                fullName, empyrScreenName, username,
                birthdayMonth, birthdayDay, birthdayYear, hideBirthday
            )
            _isBusy.value = false
            onResult(result)
            result.onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
        }
    }

    fun submitOwnNameChange(field: String, requestedValue: String) {
        val direct = canEditOwnFullNameWithoutLimit.value
        runAction(if (direct) "Name updated." else "Name change request sent for leadership approval.") {
            repository.submitOwnNameChange(field, requestedValue, currentMemberName(), direct)
        }
    }

    fun reviewNameChangeRequest(request: NameChangeRequest, approve: Boolean) {
        runAction(if (approve) "Name change approved." else "Name change request rejected.") {
            repository.reviewNameChangeRequest(request, approve, currentMemberName())
        }
    }

    fun updateOwnProfile(displayName: String, bio: String, phone: String, position: String, username: String) {
        runAction("Profile updated.") {
            repository.updateOwnProfile(displayName, bio, phone, position, username)
        }
    }

    fun updateOwnPhoto(
        photoBase64: String?,
        onProgress: (Int) -> Unit = {},
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.updateOwnPhoto(photoBase64, onProgress)
                result.fold(
                    onSuccess = {
                        onProgress(100)
                        onComplete(true)
                        _statusMessage.tryEmit(if (photoBase64.isNullOrBlank()) "Profile photo removed." else "Profile photo updated.")
                    },
                    onFailure = {
                        onComplete(false)
                        _statusMessage.tryEmit(friendlyDataSourceMessage(it))
                    }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateOwnBirthday(month: Long, day: Long, hidden: Boolean) {
        runAction(if (hidden) "Birthday hidden from community." else "Birthday updated.") {
            socialRepository.upsertOwnBirthday(currentMemberName(), currentMemberInitials(), month, day, hidden)
        }
    }

    private fun currentLocalDate(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone(_timeZoneId.value)
        return formatter.format(Date())
    }

    private fun isDailyCheckInDue(): Boolean =
        preferences.value.lastDailyCheckInDate != currentLocalDate()

    fun saveMood(mood: String) {
        viewModelScope.launch {
            val cleanMood = mood.take(40)
            val moodResult = socialRepository.saveMood(cleanMood)
            if (moodResult.isFailure) {
                _statusMessage.tryEmit(
                    friendlyDataSourceMessage(moodResult.exceptionOrNull() ?: IllegalStateException("Mood check-in could not be saved."))
                )
                // Mood check-in is optional and must never block access to the app.
                _postLoginStep.value = PostLoginStep.ANNOUNCEMENT_POPUP
                return@launch
            }
            val prefResult = socialRepository.savePreferences(
                preferences.value.copy(lastDailyCheckInDate = currentLocalDate(), lastDailyMood = cleanMood)
            )
            if (prefResult.isFailure) {
                _statusMessage.tryEmit(
                    friendlyDataSourceMessage(prefResult.exceptionOrNull() ?: IllegalStateException("Check-in preference could not be saved."))
                )
            }
            _postLoginStep.value = PostLoginStep.ANNOUNCEMENT_POPUP
        }
    }

    fun skipDailyCheckIn() {
        viewModelScope.launch {
            val result = socialRepository.savePreferences(
                preferences.value.copy(lastDailyCheckInDate = currentLocalDate())
            )
            if (result.isFailure) {
                _statusMessage.tryEmit(
                    friendlyDataSourceMessage(result.exceptionOrNull() ?: IllegalStateException("Check-in preference could not be saved."))
                )
            }
            // Skipping is always allowed, even when the preference write fails.
            _postLoginStep.value = PostLoginStep.ANNOUNCEMENT_POPUP
        }
    }

    private var preferencesSaveRevision = 0L

    fun savePreferences(prefs: UserPreferences) {
        val revision = ++preferencesSaveRevision
        optimisticPreferences.value = prefs
        viewModelScope.launch {
            val result = socialRepository.savePreferences(prefs)
            if (revision == preferencesSaveRevision) {
                optimisticPreferences.value = null
                result.fold(
                    onSuccess = { _statusMessage.tryEmit("Preferences saved.") },
                    onFailure = { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
                )
            } else if (result.isFailure) {
                _statusMessage.tryEmit(friendlyDataSourceMessage(result.exceptionOrNull()!!))
            }
        }
    }

    fun setThemeMode(mode: String) {
        val current = preferences.value
        runAction("Theme preference saved.") {
            socialRepository.savePreferences(current.copy(themeMode = mode))
        }
    }

    fun selectTimeZone(tzId: String) {
        runAction("Time zone updated.", onSuccess = { _timeZoneId.value = tzId }) {
            socialRepository.savePreferences(preferences.value.copy(timeZoneId = tzId))
        }
    }

    fun selectReminderMinutes(minutes: Long) {
        runAction("Calendar reminder set to $minutes minutes before.") {
            socialRepository.savePreferences(preferences.value.copy(calendarReminderMinutes = minutes))
        }
    }

    fun sendBirthdayWish(recipient: BirthdayRecord, message: String) {
        val year = java.util.Calendar.getInstance(TimeZone.getTimeZone(_timeZoneId.value)).get(java.util.Calendar.YEAR).toLong()
        val senderPhoto = (userProfile.value as? UiState.Success)?.data?.photoData
        runAction("Birthday wish posted to Feeds for ${recipient.empyrScreenName}.") {
            socialRepository.sendBirthdayGreeting(
                recipientUid = recipient.userId,
                recipientScreenName = recipient.empyrScreenName,
                senderScreenName = currentMemberName(),
                senderInitials = currentMemberInitials(),
                senderPhotoData = senderPhoto,
                message = message,
                year = year
            )
        }
    }

    suspend fun loadCommunityImage(imageId: String): CommunityImage? =
        socialRepository.fetchCommunityImage(imageId)

    fun createCommunityPost(
        caption: String,
        images: List<Pair<String, Float>>,
        onProgress: (Int) -> Unit,
        onDone: (Result<CommunityPost>) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            onProgress(1)
            val photoData = (userProfile.value as? UiState.Success)?.data?.photoData
            var lastReportedProgress = 1
            val reportProgressOnMain: (Int) -> Unit = { percent ->
                if (percent > lastReportedProgress) {
                    lastReportedProgress = percent
                    viewModelScope.launch { onProgress(percent.coerceIn(1, 100)) }
                }
            }
            val res = socialRepository.createCommunityPost(
                currentMemberName(), currentMemberInitials(), photoData, caption, images, reportProgressOnMain
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { _statusMessage.tryEmit("Moment shared with the EMPYR community.") },
                onFailure = { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
            )
            onDone(res)
        }
    }

    fun toggleLike(post: CommunityPost, onDone: (Result<Boolean>) -> Unit) {
        viewModelScope.launch {
            val result = socialRepository.toggleLike(post)
            result.onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
            onDone(result)
        }
    }

    fun toggleCommunityPostReaction(post: CommunityPost, emoji: String, onDone: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = socialRepository.toggleCommunityPostReaction(post.id, emoji)
            result.onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
            onDone(result)
        }
    }

    fun toggleCommunityCommentReaction(comment: CommunityComment, emoji: String, onDone: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = socialRepository.toggleCommunityCommentReaction(comment.id, emoji)
            result.onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
            onDone(result)
        }
    }

    fun updatePostCaption(postId: String, caption: String) {
        runAction("Post updated.") { socialRepository.updatePostCaption(postId, caption) }
    }

    fun deleteCommunityPost(postId: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = socialRepository.deleteCommunityPost(postId)
            result.onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
            result.onSuccess { _statusMessage.tryEmit("Post deleted.") }
            onDone(result)
        }
    }

    fun observeComments(postId: String): Flow<List<CommunityComment>> =
        socialRepository.observeComments(currentUserId, postId)

    fun addComment(post: CommunityPost, body: String, onDone: (Result<CommunityComment>) -> Unit) {
        viewModelScope.launch {
            val result = socialRepository.addComment(
                post, currentMemberName(), currentMemberInitials(),
                (userProfile.value as? UiState.Success)?.data?.photoData, body
            )
            result.onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
            onDone(result)
        }
    }

    fun editOwnComment(comment: CommunityComment, body: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = socialRepository.editOwnComment(comment, body)
            result.onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
            onDone(result)
        }
    }

    fun deleteOwnComment(comment: CommunityComment, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = socialRepository.deleteOwnComment(comment)
            result.onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
            onDone(result)
        }
    }

    // Messaging (approved members only)
    private fun cacheMemberConversation(member: DirectoryMember, convId: String) {
        preparedMemberConversationIds[member.ownerUid] = convId
        draftConversations[convId] = Conversation(
            id = convId,
            participantUids = listOf(currentUserId, member.ownerUid).distinct().sorted(),
            participantNames = mapOf(currentUserId to currentMemberName(), member.ownerUid to member.publicScreenName),
            participantInitials = mapOf(currentUserId to currentMemberInitials(), member.ownerUid to member.avatarInitials.ifBlank { "EM" }),
            participantPhotos = mapOf(
                currentUserId to (userProfile.value as? UiState.Success)?.data?.photoData.orEmpty(),
                member.ownerUid to member.photoData.orEmpty()
            ),
            unreadCounts = mapOf(currentUserId to 0L, member.ownerUid to 0L)
        )
    }

    fun prepareMemberConversation(member: DirectoryMember) {
        if (!isApprovedMember.value || member.ownerUid.isBlank() || member.ownerUid == currentUserId ||
            preparedMemberConversationIds.containsKey(member.ownerUid) ||
            memberConversationPreparations[member.ownerUid]?.isActive == true) return

        val job = viewModelScope.launch {
            socialRepository.openOrCreateConversation(
                myUid = currentUserId,
                myScreenName = currentMemberName(),
                myInitials = currentMemberInitials(),
                otherUid = member.ownerUid,
                otherScreenName = member.publicScreenName,
                otherInitials = member.avatarInitials.ifBlank { "EM" },
                myPhotoData = (userProfile.value as? UiState.Success)?.data?.photoData,
                otherPhotoData = member.photoData
            ).onSuccess { convId -> cacheMemberConversation(member, convId) }
        }
        memberConversationPreparations[member.ownerUid] = job
        job.invokeOnCompletion {
            if (memberConversationPreparations[member.ownerUid] === job) {
                memberConversationPreparations.remove(member.ownerUid)
            }
        }
    }

    fun openOrCreateConversation(member: DirectoryMember, onOpened: (String) -> Unit) {
        if (!isApprovedMember.value) {
            _statusMessage.tryEmit("Private messaging is available to approved members only.")
            return
        }
        viewModelScope.launch {
            memberConversationPreparations[member.ownerUid]?.join()
            val preparedId = preparedMemberConversationIds[member.ownerUid]
            if (preparedId != null) {
                onOpened(preparedId)
                return@launch
            }
            _isBusy.value = true
            val res = socialRepository.openOrCreateConversation(
                myUid = currentUserId,
                myScreenName = currentMemberName(),
                myInitials = currentMemberInitials(),
                otherUid = member.ownerUid,
                otherScreenName = member.publicScreenName,
                otherInitials = member.avatarInitials.ifBlank { "EM" },
                myPhotoData = (userProfile.value as? UiState.Success)?.data?.photoData,
                otherPhotoData = member.photoData
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { convId ->
                    cacheMemberConversation(member, convId)
                    onOpened(convId)
                },
                onFailure = { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
            )
        }
    }

    private fun prepareSelfConversation(onReady: ((String) -> Unit)? = null) {
        selfConversationId.value?.let { readyId ->
            onReady?.invoke(readyId)
            return
        }

        val activePreparation = selfConversationPreparation
        if (activePreparation?.isActive == true) {
            if (onReady != null) {
                viewModelScope.launch {
                    activePreparation.join()
                    val readyId = selfConversationId.value
                    if (readyId != null) onReady(readyId) else prepareSelfConversation(onReady)
                }
            }
            return
        }

        selfConversationPreparation = viewModelScope.launch {
            socialRepository.openOrCreateSelfConversation()
                .onSuccess { convId ->
                    selfConversationId.value = convId
                    onReady?.invoke(convId)
                }
                .onFailure { error ->
                    if (onReady != null) _statusMessage.tryEmit(friendlyDataSourceMessage(error))
                }
        }
    }

    fun openSelfConversation(onReady: (String) -> Unit) {
        // Normally this is already prepared in the background; the callback is immediate.
        prepareSelfConversation(onReady)
    }

    fun createGroupConversation(
        groupName: String,
        groupPhotoBase64: String?,
        members: List<DirectoryMember>,
        onOpened: (String) -> Unit
    ) {
        if (!isApprovedMember.value) {
            _statusMessage.tryEmit("Group chats are available to approved members only.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = socialRepository.createGroupConversation(
                myUid = currentUserId,
                myScreenName = currentMemberName(),
                myInitials = currentMemberInitials(),
                groupName = groupName,
                groupPhotoBase64 = groupPhotoBase64,
                members = members,
                myPhotoData = (userProfile.value as? UiState.Success)?.data?.photoData
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { convId ->
                    _statusMessage.tryEmit("Group chat created.")
                    onOpened(convId)
                },
                onFailure = { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
            )
        }
    }

    private fun canManageGroupChats(convId: String? = null): Boolean {
        val conversation = convId?.let { id ->
            optimisticConversationPreviews.value[id]
                ?: (conversations.value as? UiState.Success)?.data?.firstOrNull { it.id == id }
        }
        val isCreator = conversation?.createdByUid == currentUserId
        val profile = (userProfile.value as? UiState.Success)?.data ?: return isAdmin.value || isCreator
        val leadershipLabels = setOf("FOUNDER", "CO-FOUNDER", "COMMANDER")
        return isCreator || isAdmin.value ||
            profile.role.equals("ADMIN", ignoreCase = true) ||
            profile.position.trim().uppercase() in leadershipLabels ||
            profile.tier.trim().uppercase() in leadershipLabels
    }

    fun addGroupMembers(convId: String, members: List<DirectoryMember>) {
        if (!canManageGroupChats(convId)) {
            _statusMessage.tryEmit("Only the group creator or an authorized admin can manage group members.")
            return
        }
        val previousOverride = optimisticConversationPreviews.value[convId]
        val current = previousOverride ?: (conversations.value as? UiState.Success)?.data?.firstOrNull { it.id == convId }
        val additions = members.map { it.ownerUid }.filter { it.isNotBlank() && it != currentUserId }.distinct()
        if (current != null && additions.isNotEmpty()) {
            optimisticConversationPreviews.value = optimisticConversationPreviews.value +
                (convId to current.copy(participantUids = (current.participantUids + additions).distinct()))
        }
        if (additions.isEmpty()) return
        _addingGroupMembers.value = _addingGroupMembers.value + convId
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = socialRepository.addGroupMembers(convId, members)
                result.fold(
                    onSuccess = { _statusMessage.tryEmit("New members added to the group chat.") },
                    onFailure = {
                        optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                            if (previousOverride == null) remove(convId) else put(convId, previousOverride)
                        }
                        _statusMessage.tryEmit(friendlyDataSourceMessage(it))
                    }
                )
            } catch (e: CancellationException) {
                optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                    if (previousOverride == null) remove(convId) else put(convId, previousOverride)
                }
                throw e
            } catch (e: Exception) {
                optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                    if (previousOverride == null) remove(convId) else put(convId, previousOverride)
                }
                _statusMessage.tryEmit(friendlyDataSourceMessage(e))
            } finally {
                _isBusy.value = false
                _addingGroupMembers.value = _addingGroupMembers.value - convId
            }
        }
    }

    fun removeGroupMember(convId: String, memberUid: String) {
        if (!canManageGroupChats()) {
            _statusMessage.tryEmit("Only Admin, Founder, Co-Founder, and Commander can manage group members.")
            return
        }
        val previousOverride = optimisticConversationPreviews.value[convId]
        val current = previousOverride ?: (conversations.value as? UiState.Success)?.data?.firstOrNull { it.id == convId }
        if (current != null && memberUid in current.participantUids) {
            optimisticConversationPreviews.value = optimisticConversationPreviews.value +
                (convId to current.copy(participantUids = current.participantUids.filterNot { it == memberUid }))
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = socialRepository.removeGroupMember(convId, memberUid)
                result.fold(
                    onSuccess = { _statusMessage.tryEmit("Member removed from the group chat.") },
                    onFailure = {
                        optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                            if (previousOverride == null) remove(convId) else put(convId, previousOverride)
                        }
                        _statusMessage.tryEmit(friendlyDataSourceMessage(it))
                    }
                )
            } catch (e: CancellationException) {
                optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                    if (previousOverride == null) remove(convId) else put(convId, previousOverride)
                }
                throw e
            } catch (e: Exception) {
                optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                    if (previousOverride == null) remove(convId) else put(convId, previousOverride)
                }
                _statusMessage.tryEmit(friendlyDataSourceMessage(e))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun removeGroupMembers(convId: String, memberUids: List<String>) {
        if (!canManageGroupChats()) {
            _statusMessage.tryEmit("Only Admin, Founder, Co-Founder, and Commander can manage group members.")
            return
        }
        val uniqueUids = memberUids.filter { it.isNotBlank() && it != currentUserId }.distinct()
        if (uniqueUids.isEmpty()) return
        val previousOverride = optimisticConversationPreviews.value[convId]
        val current = previousOverride ?: (conversations.value as? UiState.Success)?.data?.firstOrNull { it.id == convId }
        if (current != null) {
            optimisticConversationPreviews.value = optimisticConversationPreviews.value +
                (convId to current.copy(participantUids = current.participantUids.filterNot { it in uniqueUids }))
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                socialRepository.removeGroupMembers(convId, uniqueUids).fold(
                    onSuccess = {
                        _statusMessage.tryEmit("Removed ${uniqueUids.size} members from the group chat.")
                    },
                    onFailure = { error ->
                        optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                            if (previousOverride == null) remove(convId) else put(convId, previousOverride)
                        }
                        _statusMessage.tryEmit(friendlyDataSourceMessage(error))
                    }
                )
            } catch (e: CancellationException) {
                optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                    if (previousOverride == null) remove(convId) else put(convId, previousOverride)
                }
                throw e
            } catch (e: Exception) {
                optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                    if (previousOverride == null) remove(convId) else put(convId, previousOverride)
                }
                _statusMessage.tryEmit(friendlyDataSourceMessage(e))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateGroupDetails(convId: String, groupName: String, groupPhotoBase64: String?) {
        runAction("Group chat updated.") {
            socialRepository.updateGroupDetails(convId, groupName, groupPhotoBase64)
        }
    }

    suspend fun fetchConversation(convId: String): Conversation? =
        socialRepository.fetchConversation(convId) ?: draftConversations[convId]

    // Keep the last successful message snapshot across lifecycle collector restarts.
    // Without this cache, collectAsStateWithLifecycle can briefly re-emit an empty list
    // while the screen resumes, even though this conversation already has messages.
    private val cachedChatMessages = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    private val loadedChatConversations = MutableStateFlow<Set<String>>(emptySet())

    fun observeConversation(convId: String): Flow<Conversation?> =
        socialRepository.observeConversations(currentUserId)
            .combine(optimisticConversationPreviews) { serverConversations, previews ->
                val server = serverConversations.firstOrNull { it.id == convId }
                val preview = previews[convId]
                if (server == null) {
                    preview
                } else if (preview == null) {
                    server
                } else {
                    // Keep optimistic message/receipt previews, but never let an
                    // optimistic snapshot override server-authoritative membership.
                    // Otherwise a removed/re-added member can keep a stale composer
                    // state until the screen or app is recreated.
                    server.copy(
                        lastMessage = preview.lastMessage,
                        lastSenderUid = preview.lastSenderUid,
                        lastMessageAt = preview.lastMessageAt,
                        updatedAt = preview.updatedAt,
                        unreadCounts = preview.unreadCounts,
                        readAtByUid = preview.readAtByUid
                    )
                }
            }

    fun observeMessages(convId: String): Flow<List<ChatMessage>> =
        socialRepository.observeMessages(currentUserId, convId)
            .onEach { serverMessages ->
                val deletedIds = optimisticDeletedChatMessages.value[convId].orEmpty()
                val serverIds = serverMessages.mapTo(mutableSetOf()) { it.id }
                val confirmedDeletedIds = deletedIds - serverIds
                if (confirmedDeletedIds.isNotEmpty()) {
                    optimisticDeletedChatMessages.value = optimisticDeletedChatMessages.value.toMutableMap().apply {
                        val remaining = get(convId).orEmpty() - confirmedDeletedIds
                        if (remaining.isEmpty()) remove(convId) else put(convId, remaining)
                    }
                }
                val visibleServerMessages = serverMessages.filterNot { it.id in deletedIds }
                cachedChatMessages.value = cachedChatMessages.value.toMutableMap().apply {
                    put(convId, visibleServerMessages)
                }
                loadedChatConversations.value = loadedChatConversations.value + convId
                if (serverIds.isNotEmpty()) {
                    pendingChatMessages.value = pendingChatMessages.value.toMutableMap().apply {
                        val remaining = (get(convId).orEmpty()).filterNot { it.id in serverIds }
                        if (remaining.isEmpty()) remove(convId) else put(convId, remaining)
                    }
                }
            }
            // Reuse the last successful snapshot on lifecycle restarts so the empty-state
            // screen never flashes over an already-populated conversation while reloading.
            // On a first visit this is empty; the screen remains in its loading state until
            // the repository delivers the initial history response.
            .onStart { emit(cachedChatMessages.value[convId].orEmpty()) }
            .combine(pendingChatMessages) { serverMessages, pending ->
                serverMessages + pending[convId].orEmpty()
            }
            .combine(optimisticDeletedChatMessages) { messages, deleted ->
                messages.filterNot { it.id in deleted[convId].orEmpty() }
                    .distinctBy { it.id }
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MIN_VALUE }
            }

    fun observeMessagesLoaded(convId: String): Flow<Boolean> =
        loadedChatConversations.map { convId in it }

    fun observeMessageLoadError(convId: String): Flow<String?> =
        socialRepository.observeMessageLoadError(convId)

    suspend fun loadOlderMessages(conversationId: String, beforeCreatedAt: String): List<ChatMessage> =
        socialRepository.fetchOlderMessages(currentUserId, conversationId, beforeCreatedAt)

    fun markConversationRead(conv: Conversation) {
        val uid = currentUserId
        val previous = optimisticConversationPreviews.value[conv.id]
        val readAt = java.time.Instant.now().toString()
        optimisticConversationPreviews.value = optimisticConversationPreviews.value +
            (conv.id to conv.copy(
                unreadCounts = conv.unreadCounts + (uid to 0L),
                readAtByUid = conv.readAtByUid + (uid to readAt),
                updatedAt = Timestamp.now()
            ))
        val latestMessageAt = cachedChatMessages.value[conv.id]
            ?.lastOrNull()?.createdAt
            ?: conv.lastMessageAt
        viewModelScope.launch {
            val result = socialRepository.markConversationRead(conv, latestMessageAt)
            if (result.isFailure) {
                optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                    if (previous == null) remove(conv.id) else put(conv.id, previous)
                }
                _statusMessage.tryEmit(friendlyDataSourceMessage(result.exceptionOrNull()!!))
            }
        }
    }

    fun sendMessage(conv: Conversation, body: String) {
        viewModelScope.launch {
            val clean = body.trim()
            if (clean.isEmpty()) return@launch
            val previous = optimisticConversationPreviews.value[conv.id]
            updateOptimisticConversationPreview(conv, clean)
            socialRepository.sendMessage(conv, currentMemberName(), clean)
                .onFailure {
                    restoreOptimisticConversationPreview(conv.id, previous)
                    _statusMessage.tryEmit(friendlyDataSourceMessage(it))
                }
        }
    }

    fun sendImageMessage(conv: Conversation, imageBase64: String) {
        viewModelScope.launch {
            val previous = optimisticConversationPreviews.value[conv.id]
            updateOptimisticConversationPreview(conv, "Photo")
            socialRepository.sendImageMessage(conv, currentMemberName(), imageBase64)
                .onFailure {
                    restoreOptimisticConversationPreview(conv.id, previous)
                    _statusMessage.tryEmit(friendlyDataSourceMessage(it))
                }
        }
    }

    private fun updateOptimisticConversationPreview(
        conversation: Conversation,
        latestMessage: String
    ) {
        val now = Timestamp.now()
        optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
            put(
                conversation.id,
                conversation.copy(
                    lastMessage = latestMessage,
                    lastSenderUid = currentUserId,
                    lastMessageAt = now,
                    updatedAt = now
                )
            )
        }
    }

    private fun restoreOptimisticConversationPreview(
        conversationId: String,
        previousPreview: Conversation?
    ) {
        optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
            if (previousPreview == null) remove(conversationId)
            else put(conversationId, previousPreview)
        }
    }

    fun sendChatContent(conv: Conversation, body: String, imagesBase64: List<String>, replyTo: ChatMessage? = null, mentionedNames: Map<String, String> = emptyMap()) {
        viewModelScope.launch {
            val cleanBody = body.trim()
            if (cleanBody.isNotEmpty()) {
                val messageId = "msg_${java.util.UUID.randomUUID()}"
                val optimisticMessage = ChatMessage(
                    id = messageId,
                    conversationId = conv.id,
                    participantUids = conv.participantUids,
                    senderUid = currentUserId,
                    senderScreenName = currentMemberName(),
                    body = cleanBody,
                    replyToMessageId = replyTo?.id,
                    replyToSenderUid = replyTo?.senderUid,
                    replyToSenderScreenName = replyTo?.senderScreenName,
                    replyToBody = replyTo?.body?.take(300),
                    mentionedNames = mentionedNames,
                    createdAt = Timestamp.now(),
                    isSending = true
                )
                pendingChatMessages.value = pendingChatMessages.value.toMutableMap().apply {
                    put(conv.id, get(conv.id).orEmpty() + optimisticMessage)
                }
                // Update the inbox preview on the sender's screen immediately while
                // the database write and realtime confirmation are still in flight.
                val previousTextPreview = optimisticConversationPreviews.value[conv.id]
                updateOptimisticConversationPreview(conv, cleanBody)
                val textResult = socialRepository.sendMessage(
                    conv, currentMemberName(), cleanBody, replyTo, mentionedNames, messageId
                )
                if (textResult.isFailure) {
                    pendingChatMessages.value = pendingChatMessages.value.toMutableMap().apply {
                        val remaining = get(conv.id).orEmpty().filterNot { it.id == messageId }
                        if (remaining.isEmpty()) remove(conv.id) else put(conv.id, remaining)
                    }
                    restoreOptimisticConversationPreview(conv.id, previousTextPreview)
                    _statusMessage.tryEmit(friendlyDataSourceMessage(textResult.exceptionOrNull()!!))
                    return@launch
                }
                // The backend clears this participant's deleted_for flag atomically
                // with the new message. Clear the ViewModel tombstone too, or the
                // conversation stays hidden in this session until the app restarts.
                optimisticDeletedConversationIds.value =
                    optimisticDeletedConversationIds.value - conv.id
                // The send RPC has confirmed the database write. Stop showing
                // "Sending" immediately; keep the optimistic bubble until realtime
                // delivers the persisted row and replaces it.
                pendingChatMessages.value = pendingChatMessages.value.toMutableMap().apply {
                    val updated = get(conv.id).orEmpty().map { message ->
                        if (message.id == messageId) message.copy(isSending = false) else message
                    }
                    if (updated.isEmpty()) remove(conv.id) else put(conv.id, updated)
                }
            }
            if (imagesBase64.isNotEmpty()) {
                val imageGroupId = "imggrp_${java.util.UUID.randomUUID()}"
                val imageMessageIds = imagesBase64.map { "msg_${java.util.UUID.randomUUID()}" }
                val createdAt = Timestamp.now()
                val senderName = currentMemberName()
                val optimisticImages = imagesBase64.mapIndexed { index, image ->
                    ChatMessage(
                        id = imageMessageIds[index],
                        conversationId = conv.id,
                        participantUids = conv.participantUids,
                        senderUid = currentUserId,
                        senderScreenName = senderName,
                        body = "Photo",
                        imageBase64 = image,
                        imageGroupId = imageGroupId,
                        createdAt = createdAt,
                        isSending = true
                    )
                }
                pendingChatMessages.value = pendingChatMessages.value.toMutableMap().apply {
                    put(conv.id, get(conv.id).orEmpty() + optimisticImages)
                }
                val previousPhotoPreview = optimisticConversationPreviews.value[conv.id]
                updateOptimisticConversationPreview(conv, if (imagesBase64.size > 1) "Photos" else "Photo")
                val imageResult = socialRepository.sendImageMessages(
                    conv, senderName, imagesBase64, imageGroupId, imageMessageIds
                )
                if (imageResult.isFailure) {
                    pendingChatMessages.value = pendingChatMessages.value.toMutableMap().apply {
                        val remaining = get(conv.id).orEmpty().filterNot { it.id in imageMessageIds }
                        if (remaining.isEmpty()) remove(conv.id) else put(conv.id, remaining)
                    }
                    restoreOptimisticConversationPreview(conv.id, previousPhotoPreview)
                    _statusMessage.tryEmit(friendlyDataSourceMessage(imageResult.exceptionOrNull()!!))
                } else {
                    // Match the server's per-user inbox restoration for photo-only messages.
                    optimisticDeletedConversationIds.value =
                        optimisticDeletedConversationIds.value - conv.id
                    pendingChatMessages.value = pendingChatMessages.value.toMutableMap().apply {
                        val updated = get(conv.id).orEmpty().map { message ->
                            if (message.id in imageMessageIds) message.copy(isSending = false) else message
                        }
                        if (updated.isEmpty()) remove(conv.id) else put(conv.id, updated)
                    }
                }
            }
            if (cleanBody.isNotEmpty() || imagesBase64.isNotEmpty()) {
                draftConversations.remove(conv.id)
            }
        }
    }

    // Apply the edited text to the open chat and inbox preview before the network round-trip.
    fun editOwnChatMessage(conv: Conversation, message: ChatMessage, newBody: String) {
        val cleanBody = newBody.trim().take(2000)
        if (cleanBody.isEmpty() || message.senderUid != currentUserId || message.imageBase64 != null) return

        val originalMessages = cachedChatMessages.value[conv.id].orEmpty()
        val isLatestMessage = originalMessages.lastOrNull()?.id == message.id ||
            (originalMessages.isEmpty() && conv.lastMessage == message.body &&
                conv.lastSenderUid == message.senderUid)
        val updatedMessage = message.copy(body = cleanBody)
        cachedChatMessages.value = cachedChatMessages.value.toMutableMap().apply {
            put(
                conv.id,
                (get(conv.id).orEmpty().map { if (it.id == message.id) updatedMessage else it })
                    .ifEmpty { listOf(updatedMessage) }
            )
        }

        val previousPreview = optimisticConversationPreviews.value[conv.id]
        if (isLatestMessage) updateOptimisticConversationPreview(conv, cleanBody)

        viewModelScope.launch {
            try {
                val result = socialRepository.editOwnMessage(conv.id, message, cleanBody)
                if (result.isFailure) {
                    cachedChatMessages.value = cachedChatMessages.value.toMutableMap().apply {
                        put(
                            conv.id,
                            get(conv.id).orEmpty().map { if (it.id == message.id) message else it }
                        )
                    }
                    if (isLatestMessage) restoreOptimisticConversationPreview(conv.id, previousPreview)
                    _statusMessage.tryEmit(friendlyDataSourceMessage(result.exceptionOrNull()!!))
                } else {
                    _statusMessage.tryEmit("Message edited.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cachedChatMessages.value = cachedChatMessages.value.toMutableMap().apply {
                    put(
                        conv.id,
                        get(conv.id).orEmpty().map { if (it.id == message.id) message else it }
                    )
                }
                if (isLatestMessage) restoreOptimisticConversationPreview(conv.id, previousPreview)
                _statusMessage.tryEmit(friendlyDataSourceMessage(e))
            }
        }
    }

    fun toggleChatMessageReaction(conv: Conversation, message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            socialRepository.toggleMessageReaction(conv.id, message, emoji)
                .onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
        }
    }

    fun toggleChatMessagePin(conv: Conversation, message: ChatMessage) {
        viewModelScope.launch {
            socialRepository.toggleMessagePin(conv.id, message)
                .onFailure { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
        }
    }

    fun deleteOwnChatMessage(conv: Conversation, message: ChatMessage) {
        if (_isDeletingChatMessage.value) return
        _isDeletingChatMessage.value = true
        val originalMessages = cachedChatMessages.value[conv.id].orEmpty()
        val remainingMessages = originalMessages.filterNot { it.id == message.id }
        val latestCachedMessage = originalMessages.lastOrNull()
        val isLatestPhotoGroupMessage = message.imageBase64 != null &&
            conv.lastSenderUid == message.senderUid &&
            conv.lastMessage in setOf("Photo", "Photos") &&
            (latestCachedMessage == null ||
                (!message.imageGroupId.isNullOrBlank() &&
                    latestCachedMessage.imageGroupId == message.imageGroupId))
        val isLatestMessage = latestCachedMessage?.id == message.id ||
            (conv.lastSenderUid == message.senderUid &&
                (conv.lastMessage == message.body || isLatestPhotoGroupMessage))

        // Keep the conversation and inbox preview consistent while the server confirms deletion.
        cachedChatMessages.value = cachedChatMessages.value.toMutableMap().apply {
            put(conv.id, remainingMessages)
        }
        optimisticDeletedChatMessages.value = optimisticDeletedChatMessages.value.toMutableMap().apply {
            put(conv.id, get(conv.id).orEmpty() + message.id)
        }

        val previousPreview = optimisticConversationPreviews.value[conv.id]
        if (isLatestMessage) {
            val latest = remainingMessages.lastOrNull()
            val latestImageGroupId = latest?.imageGroupId
            val latestImageGroupCount = if (!latestImageGroupId.isNullOrBlank()) {
                remainingMessages.count { it.imageGroupId == latestImageGroupId }
            } else 0
            val latestPreview = if (latest?.imageBase64 != null && latestImageGroupCount > 1) {
                "Photos"
            } else {
                latest?.body.orEmpty()
            }
            optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                put(
                    conv.id,
                    conv.copy(
                        lastMessage = latestPreview,
                        lastSenderUid = latest?.senderUid.orEmpty(),
                        lastMessageAt = latest?.createdAt,
                        updatedAt = Timestamp.now()
                    )
                )
            }
        }

        viewModelScope.launch {
            try {
                val result = socialRepository.deleteOwnMessage(conv.id, message)
                if (result.isFailure) {
                    cachedChatMessages.value = cachedChatMessages.value.toMutableMap().apply {
                        val restored = (get(conv.id).orEmpty() + message)
                            .distinctBy { it.id }
                            .sortedBy { it.createdAt?.toDate()?.time ?: Long.MIN_VALUE }
                        put(conv.id, restored)
                    }
                    optimisticDeletedChatMessages.value = optimisticDeletedChatMessages.value.toMutableMap().apply {
                        val remaining = get(conv.id).orEmpty() - message.id
                        if (remaining.isEmpty()) remove(conv.id) else put(conv.id, remaining)
                    }
                    if (isLatestMessage) {
                        restoreOptimisticConversationPreview(conv.id, previousPreview)
                    }
                    _statusMessage.tryEmit(friendlyDataSourceMessage(result.exceptionOrNull()!!))
                } else {
                    _statusMessage.tryEmit("Message deleted.")
                }
            } finally {
                _isDeletingChatMessage.value = false
            }
        }
    }

    fun hideConversationForSelf(conv: Conversation) {
        // Hide immediately in this account while the participant-only tombstone is saved.
        optimisticDeletedConversationIds.value = optimisticDeletedConversationIds.value + conv.id
        viewModelScope.launch {
            try {
                socialRepository.hideConversationForSelf(conv).fold(
                    onSuccess = { _statusMessage.tryEmit("Conversation deleted from your account.") },
                    onFailure = {
                        optimisticDeletedConversationIds.value = optimisticDeletedConversationIds.value - conv.id
                        _statusMessage.tryEmit(friendlyDataSourceMessage(it))
                    }
                )
            } catch (e: CancellationException) {
                optimisticDeletedConversationIds.value = optimisticDeletedConversationIds.value - conv.id
                throw e
            } catch (e: Exception) {
                optimisticDeletedConversationIds.value = optimisticDeletedConversationIds.value - conv.id
                _statusMessage.tryEmit(friendlyDataSourceMessage(e))
            }
        }
    }

    fun setConversationPinned(conv: Conversation, pinned: Boolean) {
        val uid = currentUserId
        val previous = optimisticConversationPreviews.value[conv.id]
        val updatedPinnedFor = (conv.pinnedFor.toMutableSet().apply {
            if (pinned) add(uid) else remove(uid)
        }).toList()
        val optimistic = conv.copy(pinnedFor = updatedPinnedFor, updatedAt = Timestamp.now())
        optimisticConversationPreviews.value = optimisticConversationPreviews.value + (conv.id to optimistic)
        viewModelScope.launch {
            try {
                socialRepository.setConversationPinned(conv, pinned).fold(
                    onSuccess = {
                        _statusMessage.tryEmit(if (pinned) "Conversation pinned." else "Conversation unpinned.")
                    },
                    onFailure = {
                        optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                            if (previous == null) remove(conv.id) else put(conv.id, previous)
                        }
                        _statusMessage.tryEmit(friendlyDataSourceMessage(it))
                    }
                )
            } catch (e: CancellationException) {
                optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                    if (previous == null) remove(conv.id) else put(conv.id, previous)
                }
                throw e
            } catch (e: Exception) {
                optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                    if (previous == null) remove(conv.id) else put(conv.id, previous)
                }
                _statusMessage.tryEmit(friendlyDataSourceMessage(e))
            }
        }
    }

    fun setConversationArchived(conv: Conversation, archived: Boolean) {
        val uid = currentUserId
        val previous = optimisticConversationPreviews.value[conv.id]
        val updatedArchivedFor = (conv.archivedFor.toMutableSet().apply {
            if (archived) add(uid) else remove(uid)
        }).toList()
        optimisticConversationPreviews.value = optimisticConversationPreviews.value +
            (conv.id to conv.copy(archivedFor = updatedArchivedFor, updatedAt = Timestamp.now()))
        viewModelScope.launch {
            try {
                socialRepository.setConversationArchived(conv, archived).fold(
                    onSuccess = {
                        _statusMessage.tryEmit(if (archived) "Conversation archived." else "Conversation restored to inbox.")
                    },
                    onFailure = {
                        optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                            if (previous == null) remove(conv.id) else put(conv.id, previous)
                        }
                        _statusMessage.tryEmit(friendlyDataSourceMessage(it))
                    }
                )
            } catch (e: CancellationException) {
                optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                    if (previous == null) remove(conv.id) else put(conv.id, previous)
                }
                throw e
            } catch (e: Exception) {
                optimisticConversationPreviews.value = optimisticConversationPreviews.value.toMutableMap().apply {
                    if (previous == null) remove(conv.id) else put(conv.id, previous)
                }
                _statusMessage.tryEmit(friendlyDataSourceMessage(e))
            }
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch { socialRepository.markNotificationRead(notifId) }
    }

    suspend fun verifyToken(token: String): Result<VerificationTokenRecord?> =
        socialRepository.fetchVerificationToken(token)

    fun adminSaveDownloadPortalConfig(config: DownloadPortalConfig) {
        runAction("Official download portal updated.") {
            socialRepository.saveDownloadPortalConfig(config)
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
        position: String,
        role: String = target.role
    ) {
        val label = if (role == "ADMIN") "$status • ADMIN" else status
        runAction("${target.publicScreenName} updated to $label.") {
            repository.adminUpdateMember(
                target, status, tier,
                OFFICIAL_STARSHIP_ID, OFFICIAL_STARSHIP_NAME,
                position, currentMemberName(),
                role = role
            )
        }
    }

    fun adminDeleteMember(target: UserProfile) {
        // Older profile records may have a blank userId; the document ID is the auth UID.
        val targetUid = target.userId.ifBlank { target.id }
        runAction("Member access revoked and related records cleaned for ${target.publicScreenName}.") {
            socialRepository.adminDeleteMember(targetUid)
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
        runAction("$OFFICIAL_STARSHIP_NAME updated.") {
            repository.saveStarship(
                OFFICIAL_STARSHIP_ID, OFFICIAL_STARSHIP_NAME, code, region, motto, description,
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

    fun adminUpdateAnnouncement(record: Announcement, title: String, body: String, category: String, priority: String, pinned: Boolean, status: String) {
        runAction("Announcement updated.") {
            repository.updateAnnouncement(record.id, title, body, category, priority, pinned, status)
        }
    }

    fun adminUpdateEvent(event: EmpyrEvent, title: String, description: String, dateLabel: String, timeLabel: String, location: String, category: String, capacity: Long, dressCode: String, photoUrl: String) {
        runAction("Event updated.") {
            repository.updateEvent(event, title, description, dateLabel, timeLabel, location, category, capacity, dressCode, photoUrl)
        }
    }

    fun adminDeleteEvent(event: EmpyrEvent) {
        runAction("Event and its registrations deleted.") {
            repository.deleteEvent(event)
        }
    }

    fun adminUpdateRecognition(record: Recognition, recipientName: String, memberId: String, starshipName: String, awardTitle: String, category: String, citation: String, season: String) {
        runAction("Recognition updated.") {
            repository.updateRecognition(record, recipientName, memberId, starshipName, awardTitle, category, citation, season)
        }
    }

    fun adminDeleteRecognition(record: Recognition) {
        runAction("Recognition deleted.") { repository.deleteRecognition(record) }
    }

    fun adminUpdateResource(record: ResourceDocument, title: String, description: String, category: String, fileType: String, size: String, version: String, referenceCode: String, url: String) {
        runAction("Official resource updated.") {
            repository.updateResource(record, title, description, category, fileType, size, version, referenceCode, url)
        }
    }

    fun adminDeleteResource(record: ResourceDocument) {
        runAction("Official resource deleted.") { repository.deleteResource(record) }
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
        dressCode: String,
        photoUrl: String = ""
    ) {
        runAction("Event \"$title\" created.") {
            repository.createEvent(
                title, description, dateLabel, timeLabel, location,
                category, OFFICIAL_STARSHIP_ID, capacity, dressCode, currentMemberName(), photoUrl
            )
        }
    }

    fun adminUpdateEventStatus(event: EmpyrEvent, status: String) {
        runAction("Event marked $status.") {
            repository.updateEventStatus(event, status, currentMemberName())
        }
    }

    fun adminCreateRecognition(
        recipients: List<UserProfile>,
        starshipName: String,
        awardTitle: String,
        category: String,
        citation: String,
        seasonLabel: String
    ) {
        val recipientNames = recipients.joinToString(", ") { it.publicScreenName }
        runAction("Honor conferred upon $recipientNames.") {
            require(recipients.isNotEmpty()) { "Select at least one registered member." }
            var result: Result<Unit> = Result.success(Unit)
            for (recipient in recipients) {
                result = repository.createRecognition(
                    recipient.publicScreenName, recipient.memberId, OFFICIAL_STARSHIP_NAME,
                    awardTitle, category, citation, seasonLabel, currentMemberName()
                )
                if (result.isFailure) break
            }
            result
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

    private fun runAction(
        successMessage: String,
        onSuccess: () -> Unit = {},
        block: suspend () -> Result<*>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block().fold(
                    onSuccess = {
                        onSuccess()
                        _statusMessage.tryEmit(successMessage)
                    },
                    onFailure = { _statusMessage.tryEmit(friendlyDataSourceMessage(it)) }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.tryEmit(friendlyDataSourceMessage(e))
            } finally {
                _isBusy.value = false
            }
        }
    }

    private companion object {
        const val TAG = "EmpyrVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
