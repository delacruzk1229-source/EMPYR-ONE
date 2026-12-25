package com.empyr.connect.shared.model

/**
 * Platform-neutral member representation.
 *
 * Keep Firestore field names and collection paths in the data adapters;
 * this model deliberately contains no Firebase or Android dependencies.
 */
data class Member(
    val id: String,
    val displayName: String,
    val email: String? = null,
    val photoUrl: String? = null,
    val role: String? = null,
    val status: MemberStatus = MemberStatus.ACTIVE,
)

enum class MemberStatus {
    ACTIVE,
    HONORARY,
    PENDING,
    INACTIVE,
}
