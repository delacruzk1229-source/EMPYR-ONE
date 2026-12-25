package com.empyr.connect.shared.model

/**
 * Field-compatible domain shape for the existing conversations collection.
 * Adapters map Firestore Timestamp values to epoch milliseconds.
 */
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
    val deletedFor: List<String> = emptyList(),
    val lastMessageAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class ChatMessage(
    val id: String = "",
    val conversationId: String = "",
    val participantUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderScreenName: String = "",
    val body: String = "",
    val createdAtEpochMillis: Long? = null,
)
