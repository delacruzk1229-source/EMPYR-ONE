package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val OFFICIAL_STARSHIP_ID = "empyr_international"
const val OFFICIAL_STARSHIP_NAME = "EMPYR INTERNATIONAL"
const val BOOTSTRAPPED_ADMIN_EMAIL = "darylaxl28@gmail.com"

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val fullName: String? = null,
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val isAdminRole: Boolean get() = role == "ADMIN"

    @get:Exclude
    val isApprovedMember: Boolean
        get() = role == "ADMIN" || membershipStatus == "ACTIVE" || membershipStatus == "HONORARY"

    @get:Exclude
    val publicScreenName: String
        get() = empyrScreenName?.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
            ?: fullName?.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
            ?: displayName.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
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
@IgnoreExtraProperties
data class DirectoryMember(
    @DocumentId val id: String = "",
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val publicScreenName: String
        get() = empyrScreenName?.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
            ?: fullName.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
            ?: "Member"
}

@Keep
@IgnoreExtraProperties
data class Starship(
    @DocumentId val id: String = "",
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
    val timeLabel: String? = null,
    val attachmentLabel: String? = null,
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
    val starshipName: String = OFFICIAL_STARSHIP_NAME,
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

