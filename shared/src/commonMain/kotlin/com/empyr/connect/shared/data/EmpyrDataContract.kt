package com.empyr.connect.shared.data

import com.empyr.connect.shared.model.ChatMessage
import com.empyr.connect.shared.model.Conversation
import com.empyr.connect.shared.model.Member
import kotlinx.coroutines.flow.Flow

/**
 * Shared contracts used by each native platform adapter.
 * Implementations must point to the existing EMPYR CONNECT Firebase project
 * and preserve the current Firestore document/collection schema.
 */
interface EmpyrDataContract {
    fun observeMembers(): Flow<List<Member>>
    fun observeConversations(accountId: String): Flow<List<Conversation>>
    fun observeMessages(conversationId: String): Flow<List<ChatMessage>>

    suspend fun sendMessage(
        conversationId: String,
        senderId: String,
        text: String,
    )

    suspend fun addGroupMembers(conversationId: String, memberIds: List<String>)
    suspend fun removeGroupMember(conversationId: String, memberId: String)
}
