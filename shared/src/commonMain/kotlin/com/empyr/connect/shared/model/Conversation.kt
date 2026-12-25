package com.empyr.connect.shared.model

data class Conversation(
    val id: String,
    val title: String,
    val memberIds: List<String>,
    val isGroup: Boolean,
    val lastMessagePreview: String? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class ChatMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val text: String,
    val createdAtEpochMillis: Long,
    val attachmentUrl: String? = null,
)
