package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp

const val OFFICIAL_STARSHIP_ID = "empyr_international"
const val OFFICIAL_STARSHIP_NAME = "EMPYR INTERNATIONAL"
const val BOOTSTRAPPED_ADMIN_EMAIL = "darylaxl28@gmail.com"

@Keep
data class NameChangeRequest(
    val id: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val field: String = "",
    val currentValue: String = "",
    val requestedValue: String = "",
    val status: String = "PENDING",
    val reviewerUid: String? = null,
    val reviewerName: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)


@Keep
data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val fullName: String? = null,
    val fullNameEditUsed: Boolean? = false,
    val empyrScreenName: String? = null,
    val username: String? = null,
    val memberId: String = "EMP-2026-0000",
    val role: String = "MEMBER",
    val membershipStatus: String = "PENDING",
    val tier: String = "APPLICANT",
    val starshipId: String = OFFICIAL_STARSHIP_ID,
    val starshipName: String = OFFICIAL_STARSHIP_NAME,
    val position: String = "Member Candidate",
    val bio: String = "",
    val joinedYear: Long = 2026L,
    val avatarInitials: String = "EM",
    val photoData: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val birthdayMonth: Long? = null,
    val birthdayDay: Long? = null,
    val birthdayYear: Long? = null,
    val hideBirthday: Boolean? = null,
    val themeMode: String? = null,
    val timeZoneId: String? = null,
    val country: String? = null,
    val verificationToken: String? = null,
    val profileCompleted: Boolean? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val isAdminRole: Boolean get() = role == "ADMIN"

    val isApprovedMember: Boolean
        get() = role == "ADMIN" || membershipStatus == "ACTIVE" || membershipStatus == "HONORARY"

    val publicScreenName: String
        get() = empyrScreenName?.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
            ?: username?.takeIf { it.isNotBlank() }
            ?: email?.substringBefore("@")
                ?.replace(".", " ")
                ?.split(" ")
                ?.filter { it.isNotBlank() }
                ?.joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
                ?.takeIf { it.isNotBlank() }
            ?: "Member"
}

@Keep
data class DirectoryMember(
    val id: String = "",
    val ownerUid: String = "",
    val fullName: String = "",
    val empyrScreenName: String? = null,
    val memberId: String = "",
    val position: String = "",
    val starshipId: String = OFFICIAL_STARSHIP_ID,
    val starshipName: String = OFFICIAL_STARSHIP_NAME,
    val division: String = "Member",
    val tier: String = "MEMBER",
    val status: String = "ACTIVE",
    val directoryStatus: String = "PUBLISHED",
    val joinedYear: Long = 2026L,
    val awardsCount: Long = 0L,
    val bio: String = "",
    val avatarInitials: String = "EM",
    val photoData: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val publicScreenName: String
        get() = empyrScreenName?.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
            ?: fullName.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
            ?: "Member"
}

@Keep
data class Starship(
    val id: String = "",
    val name: String = OFFICIAL_STARSHIP_NAME,
    val code: String = "EMP-01",
    val region: String = "International",
    val motto: String = "TOGETHER WE RISE.",
    val description: String = "",
    val commanderName: String = "",
    val memberCount: Long = 0L,
    val foundedYear: Long = 2021L,
    val specialty: String = "",
    val headquarters: String = "International",
    val status: String = "ACTIVE",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class Announcement(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "EXECUTIVE",
    val priority: String = "STANDARD",
    val authorName: String = "",
    val authorRole: String = "",
    val authorUid: String = "",
    val status: String = "PUBLISHED",
    val pinned: Boolean = false,
    val publishedLabel: String = "",
    val timeLabel: String? = null,
    val attachmentLabel: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class EmpyrEvent(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val dateLabel: String = "",
    val timeLabel: String = "",
    val location: String = "",
    val category: String = "SUMMIT",
    val starshipId: String = OFFICIAL_STARSHIP_ID,
    val capacity: Long = 100L,
    val registeredCount: Long = 0L,
    val dressCode: String = "Smart Formal",
    val status: String = "UPCOMING",
    val startEpochMillis: Long? = null,
    val endEpochMillis: Long? = null,
    val originTimeZoneId: String? = null,
    val onlinePlatform: String? = null,
    val attachmentLabel: String? = null,
    val photoUrl: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class EventRegistration(
    val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val eventTitle: String = "",
    val memberName: String = "",
    val memberId: String = "",
    val attendanceStatus: String = "REGISTERED",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class Recognition(
    val id: String = "",
    val recipientName: String = "",
    val recipientMemberId: String = "",
    val starshipName: String = OFFICIAL_STARSHIP_NAME,
    val awardTitle: String = "",
    val category: String = "EXCELLENCE",
    val citation: String = "",
    val seasonLabel: String = "",
    val status: String = "PUBLISHED",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class ResourceDocument(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "GUIDELINES",
    val fileType: String = "PDF",
    val fileSizeLabel: String = "1.0 MB",
    val version: String = "v1.0",
    val referenceCode: String = "",
    val downloadUrl: String = "",
    val status: String = "PUBLISHED",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class MoodRecord(
    val id: String = "",
    val userId: String = "",
    val mood: String = "",
    val createdAt: Timestamp? = null
)

@Keep
data class UserPreferences(
    val id: String = "",
    val userId: String = "",
    val themeMode: String = "DARK",
    val timeZoneId: String = "UTC",
    val country: String = "International",
    val notificationsEnabled: Boolean = true,
    val messageNotifications: Boolean = true,
    val announcementNotifications: Boolean = true,
    val birthdayNotifications: Boolean = true,
    val eventNotifications: Boolean = true,
    val calendarNotifications: Boolean = true,
    val calendarReminderMinutes: Long = 30L,
    val lastDailyCheckInDate: String? = null,
    val lastDailyMood: String? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class VerificationTokenRecord(
    val id: String = "",
    val token: String = "",
    val userId: String = "",
    val empyrScreenName: String = "",
    val memberId: String = "",
    val membershipStatus: String = "PENDING",
    val starshipName: String = OFFICIAL_STARSHIP_NAME,
    val position: String = "Member",
    val avatarInitials: String = "EM",
    val valid: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class BirthdayRecord(
    val id: String = "",
    val userId: String = "",
    val empyrScreenName: String = "",
    val avatarInitials: String = "EM",
    val photoData: String? = null,
    val month: Long = 1L,
    val day: Long = 1L,
    val hidden: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class BirthdayGreeting(
    val id: String = "",
    val recipientUid: String = "",
    val senderUid: String = "",
    val senderScreenName: String = "",
    val message: String = "",
    val year: Long = 2026L,
    val createdAt: Timestamp? = null
)

@Keep
data class CommunityPost(
    val id: String = "",
    val authorUid: String = "",
    val authorScreenName: String = "",
    val authorInitials: String = "EM",
    val authorPhotoData: String? = null,
    val caption: String = "",
    val imageIds: List<String> = emptyList(),
    val aspectRatio: Double = 1.0,
    val likesCount: Long = 0L,
    val isLikedByCurrentUser: Boolean = false,
    val commentsCount: Long = 0L,
    val viewsCount: Long = 0L,
    val reactions: Map<String, String> = emptyMap(),
    val status: String = "PUBLISHED",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class CommunityComment(
    val id: String = "",
    val postId: String = "",
    val authorUid: String = "",
    val authorScreenName: String = "",
    val authorInitials: String = "EM",
    val authorPhotoData: String? = null,
    val body: String = "",
    val reactions: Map<String, String> = emptyMap(),
    val createdAt: Timestamp? = null,
    val isSending: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false
)

@Keep
data class CommunityImage(
    val id: String = "",
    val ownerUid: String = "",
    val imageBase64: String = "",
    val aspectRatio: Double = 1.0,
    val createdAt: Timestamp? = null
)

@Keep
data class Conversation(
    val id: String = "",
    val isGroup: Boolean = false,
    val groupName: String? = null,
    val groupPhotoData: String? = null,
    val createdByUid: String? = null,
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantInitials: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderUid: String = "",
    val unreadCounts: Map<String, Long> = emptyMap(),
    val readAtByUid: Map<String, String> = emptyMap(),
    val deletedFor: List<String> = emptyList(),
    val archivedFor: List<String> = emptyList(),
    val pinnedFor: List<String> = emptyList(),
    val lastMessageAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class ChatMessage(
    val id: String = "",
    val conversationId: String = "",
    val participantUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderScreenName: String = "",
    val body: String = "",
    val imageBase64: String? = null,
    val imageGroupId: String? = null,
    val replyToMessageId: String? = null,
    val replyToSenderUid: String? = null,
    val replyToSenderScreenName: String? = null,
    val replyToBody: String? = null,
    val mentionedNames: Map<String, String> = emptyMap(),
    val reactions: Map<String, String> = emptyMap(),
    val isPinned: Boolean = false,
    val pinnedByUid: String? = null,
    val pinnedAt: Timestamp? = null,
    val isSystemEvent: Boolean = false,
    val systemEventType: String? = null,
    val createdAt: Timestamp? = null,
    val editedAt: Timestamp? = null,
    // Local-only UI state; never serialized to Supabase.
    val isSending: Boolean = false
)

@Keep
data class EmpyrNotification(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "SYSTEM",
    val targetRoute: String = "dashboard",
    val targetId: String = "",
    val read: Boolean = false,
    val createdAt: Timestamp? = null
)

const val OFFICIAL_DOWNLOAD_URL = "https://empyrconnect-download.github.io/"
const val DEFAULT_ANDROID_APK_URL = "https://github.com/delacruzk1229-source/EMPYR-ONE/releases/download/latest/EMPYR-CONNECT.apk"

@Keep
data class DownloadPortalConfig(
    val id: String = "downloadPortal",
    val latestVersion: String = "1.0",
    val releaseDate: String = "December 2026",
    val releaseNotes: String = "• Official EMPYR CONNECT launch with Google Sign-In\n• Digital Membership Card with live scannable QR verification\n• Community Photo Feed with multi-photo carousels, likes, and comments\n• Private messaging for approved members\n• Calendar with automatic time-zone detection & Birthday Center\n• Dark Mode and Light Mode support",
    val minRequirements: String = "Android 7.0 (API 24) or higher",
    val androidStatus: String = "APK",
    val androidUrl: String = DEFAULT_ANDROID_APK_URL,
    val iosStatus: String = "COMING_SOON",
    val iosUrl: String = "",
    val webStatus: String = "COMING_SOON",
    val webUrl: String = "",
    val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
