package com.empyr.connect.shared.model

/**
 * Platform-neutral equivalents of the existing Firestore DTOs.
 * Firestore Timestamp values are represented as epoch milliseconds; adapters
 * must translate them without changing stored field names or document paths.
 */
data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val fullName: String? = null,
    val empyrScreenName: String? = null,
    val username: String? = null,
    val memberId: String = "EMP-2026-0000",
    val role: String = "MEMBER",
    val membershipStatus: String = "PENDING",
    val tier: String = "APPLICANT",
    val starshipId: String = "empyr_international",
    val starshipName: String = "EMPYR INTERNATIONAL",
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
    val profileCompleted: Boolean? = null,
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class DirectoryMember(
    val id: String = "",
    val ownerUid: String = "",
    val fullName: String = "",
    val empyrScreenName: String? = null,
    val memberId: String = "",
    val position: String = "",
    val starshipId: String = "empyr_international",
    val starshipName: String = "EMPYR INTERNATIONAL",
    val division: String = "Member",
    val tier: String = "MEMBER",
    val status: String = "ACTIVE",
    val directoryStatus: String = "PUBLISHED",
    val joinedYear: Long = 2026L,
    val awardsCount: Long = 0L,
    val bio: String = "",
    val avatarInitials: String = "EM",
    val photoData: String? = null,
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class Starship(
    val id: String = "",
    val name: String = "EMPYR INTERNATIONAL",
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
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
)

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
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class EmpyrEvent(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val dateLabel: String = "",
    val timeLabel: String = "",
    val location: String = "",
    val category: String = "SUMMIT",
    val starshipId: String = "empyr_international",
    val capacity: Long = 100L,
    val registeredCount: Long = 0L,
    val dressCode: String = "Smart Formal",
    val status: String = "UPCOMING",
    val startEpochMillis: Long? = null,
    val endEpochMillis: Long? = null,
    val originTimeZoneId: String? = null,
    val onlinePlatform: String? = null,
    val attachmentLabel: String? = null,
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class EventRegistration(
    val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val eventTitle: String = "",
    val memberName: String = "",
    val memberId: String = "",
    val attendanceStatus: String = "REGISTERED",
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class Recognition(
    val id: String = "",
    val recipientName: String = "",
    val recipientMemberId: String = "",
    val starshipName: String = "EMPYR INTERNATIONAL",
    val awardTitle: String = "",
    val category: String = "EXCELLENCE",
    val citation: String = "",
    val seasonLabel: String = "",
    val status: String = "PUBLISHED",
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
)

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
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class AuditLog(
    val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val action: String = "",
    val summary: String = "",
    val createdAtEpochMillis: Long? = null,
)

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
    val commentsCount: Long = 0L,
    val viewsCount: Long = 0L,
    val status: String = "PUBLISHED",
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class CommunityComment(
    val id: String = "",
    val postId: String = "",
    val authorUid: String = "",
    val authorScreenName: String = "",
    val authorInitials: String = "EM",
    val body: String = "",
    val createdAtEpochMillis: Long? = null,
)

data class EmpyrNotification(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "SYSTEM",
    val targetRoute: String = "dashboard",
    val read: Boolean = false,
    val createdAtEpochMillis: Long? = null,
)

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
    val updatedAtEpochMillis: Long? = null,
)

data class BirthdayRecord(
    val id: String = "",
    val userId: String = "",
    val empyrScreenName: String = "",
    val avatarInitials: String = "EM",
    val photoData: String? = null,
    val month: Long = 1L,
    val day: Long = 1L,
    val hidden: Boolean = false,
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class BirthdayGreeting(
    val id: String = "",
    val recipientUid: String = "",
    val senderUid: String = "",
    val senderScreenName: String = "",
    val message: String = "",
    val year: Long = 2026L,
    val createdAtEpochMillis: Long? = null,
)

data class DownloadPortalConfig(
    val id: String = "downloadPortal",
    val latestVersion: String = "1.0",
    val releaseDate: String = "December 2026",
    val releaseNotes: String = "",
    val minRequirements: String = "Android 7.0 (API 24) or higher",
    val androidStatus: String = "APK",
    val androidUrl: String = "",
    val iosStatus: String = "COMING_SOON",
    val iosUrl: String = "",
    val webStatus: String = "COMING_SOON",
    val webUrl: String = "",
    val updatedAtEpochMillis: Long? = null,
)
