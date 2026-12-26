package com.empyr.connect.shared.data

import com.empyr.connect.shared.model.*
import kotlinx.coroutines.flow.Flow

/**
 * Cross-platform contract for the features already present in the Android app.
 *
 * Native implementations must preserve the current Firestore collection names,
 * document IDs, field names, query filters, ordering, and security-rule behavior.
 * This interface is a contract only; no platform adapter is claimed complete yet.
 */
interface EmpyrDataContract {
    fun observeCurrentUserProfile(uid: String): Flow<UserProfile?>
    fun observeIsAdminDoc(uid: String): Flow<Boolean>
    fun observeAllUsers(): Flow<List<UserProfile>>
    fun observeDirectory(): Flow<List<DirectoryMember>>
    fun observeStarships(): Flow<List<Starship>>
    fun observeAnnouncements(): Flow<List<Announcement>>
    fun observeEvents(): Flow<List<EmpyrEvent>>
    fun observeUserRegistrations(uid: String): Flow<List<EventRegistration>>
    fun observeAllRegistrations(): Flow<List<EventRegistration>>
    fun observeRecognitions(): Flow<List<Recognition>>
    fun observeResources(): Flow<List<ResourceDocument>>
    fun observeAuditLogs(): Flow<List<AuditLog>>

    fun observePreferences(uid: String): Flow<UserPreferences?>
    fun observeBirthdays(): Flow<List<BirthdayRecord>>
    fun observeBirthdayGreetings(uid: String): Flow<List<BirthdayGreeting>>
    fun observeCommunityPosts(): Flow<List<CommunityPost>>
    fun observeComments(postId: String): Flow<List<CommunityComment>>
    fun observeConversations(uid: String): Flow<List<Conversation>>
    fun observeMessages(conversationId: String): Flow<List<ChatMessage>>
    fun observeNotifications(uid: String): Flow<List<EmpyrNotification>>

    suspend fun saveMood(userId: String, mood: String)
    suspend fun savePreferences(preferences: UserPreferences)
    suspend fun upsertOwnBirthday(birthday: BirthdayRecord)
    suspend fun sendBirthdayGreeting(greeting: BirthdayGreeting)
    suspend fun createCommunityPost(post: CommunityPost)
    suspend fun fetchCommunityImage(imageId: String): String?
    suspend fun updatePostCaption(postId: String, caption: String)
    suspend fun deleteCommunityPost(postId: String)
    suspend fun toggleLike(postId: String, userId: String)
    suspend fun addComment(comment: CommunityComment)

    suspend fun openOrCreateConversation(otherUid: String): String
    suspend fun createGroupConversation(name: String, memberUids: List<String>): String
    suspend fun addGroupMembers(conversationId: String, callerUid: String, members: List<DirectoryMember>)
    suspend fun removeGroupMember(conversationId: String, callerUid: String, memberId: String)
    suspend fun removeDeletedAccountFromConversations(deletedUid: String)
    suspend fun updateGroupDetails(conversationId: String, name: String, photoData: String?)
    suspend fun sendMessage(conversation: Conversation, senderUid: String, senderScreenName: String, body: String)
    suspend fun markConversationRead(conversationId: String, userId: String)
    suspend fun hideConversationForSelf(conversationId: String, userId: String)
    suspend fun markNotificationRead(notificationId: String)

    suspend fun rsvpToEvent(eventId: String)
    suspend fun checkInEvent(eventId: String)
    suspend fun cancelEventRsvp(eventId: String)

    suspend fun adminUpdateMember(memberId: String, changes: Map<String, Any?>)
    suspend fun adminDeleteMember(targetUid: String): Result<Unit>
}

