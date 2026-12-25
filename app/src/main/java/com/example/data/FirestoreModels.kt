package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val memberId: String = "EMP-2026-0000",
    val role: String = "MEMBER",
    val membershipStatus: String = "PENDING",
    val tier: String = "APPLICANT",
    val starshipId: String = "",
    val starshipName: String = "Unassigned",
    val position: String = "Member Candidate",
    val bio: String = "",
    val joinedYear: Long = 2026L,
    val avatarInitials: String = "EM",
    val email: String? = null,
    val phone: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isAdminRole: Boolean get() = role == "ADMIN"
}

@Keep
@IgnoreExtraProperties
data class DirectoryMember(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val fullName: String = "",
    val memberId: String = "",
    val position: String = "",
    val starshipId: String = "",
    val starshipName: String = "",
    val division: String = "",
    val tier: String = "MEMBER",
    val status: String = "ACTIVE",
    val directoryStatus: String = "PUBLISHED",
    val joinedYear: Long = 2026L,
    val awardsCount: Long = 0L,
    val bio: String = "",
    val avatarInitials: String = "EM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Starship(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val region: String = "",
    val motto: String = "",
    val description: String = "",
    val commanderName: String = "",
    val memberCount: Long = 0L,
    val foundedYear: Long = 2026L,
    val specialty: String = "",
    val headquarters: String = "",
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmpyrEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val dateLabel: String = "",
    val timeLabel: String = "",
    val location: String = "",
    val category: String = "SUMMIT",
    val starshipId: String = "",
    val capacity: Long = 100L,
    val registeredCount: Long = 0L,
    val dressCode: String = "Business Formal",
    val status: String = "UPCOMING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EventRegistration(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val eventTitle: String = "",
    val memberName: String = "",
    val memberId: String = "",
    val attendanceStatus: String = "REGISTERED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Recognition(
    @DocumentId val id: String = "",
    val recipientName: String = "",
    val recipientMemberId: String = "",
    val starshipName: String = "",
    val awardTitle: String = "",
    val category: String = "EXCELLENCE",
    val citation: String = "",
    val seasonLabel: String = "",
    val status: String = "PUBLISHED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResourceDocument(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "GUIDELINES",
    val fileType: String = "PDF",
    val fileSizeLabel: String = "1.0 MB",
    val version: String = "v1.0",
    val referenceCode: String = "",
    val downloadUrl: String = "",
    val status: String = "PUBLISHED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val action: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

const val BOOTSTRAPPED_ADMIN_EMAIL = "darylaxl28@gmail.com"
