package com.empyr.connect.shared.data

import com.empyr.connect.shared.model.ChatMessage
import com.empyr.connect.shared.model.Conversation
import com.empyr.connect.shared.model.DirectoryMember
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.FieldValue
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.Timestamp
import dev.gitlive.firebase.firestore.toMilliseconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable
private data class MessageWrite(
    val conversationId: String,
    val participantUids: List<String>,
    val senderUid: String,
    val senderScreenName: String,
    val body: String,
    val createdAt: FieldValue = FieldValue.serverTimestamp(),
)

@Serializable
private data class GroupConversationWrite(
    val isGroup: Boolean,
    val groupName: String,
    val createdByUid: String,
    val participantUids: List<String>,
    val participantNames: Map<String, String>,
    val participantInitials: Map<String, String>,
    val participantPhotos: Map<String, String>,
    val lastMessage: String,
    val lastSenderUid: String,
    val unreadCounts: Map<String, Long>,
    val deletedFor: List<String>,
    val createdAt: FieldValue = FieldValue.serverTimestamp(),
    val updatedAt: FieldValue = FieldValue.serverTimestamp(),
)

/**
 * Shared Firestore messaging adapter for Android, iOS, Windows, and macOS.
 * It uses the existing conversations/{id}/messages/{id} document layout.
 */
class SharedMessagingRepository(
    private val db: FirebaseFirestore = EmpyrFirebase.firestore(),
) {
    fun observeConversations(uid: String): Flow<List<Conversation>> =
        db.collection(FirestoreSchema.CONVERSATIONS)
            .where { "participantUids" contains uid }
            .snapshots
            .map { snapshot ->
                snapshot.documents
                    .map(::toConversation)
                    .filter { uid !in it.deletedFor }
                    .sortedByDescending { it.lastMessageAtEpochMillis ?: it.updatedAtEpochMillis ?: 0L }
            }

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> =
        db.collection(FirestoreSchema.CONVERSATIONS)
            .document(conversationId)
            .collection(FirestoreSchema.MESSAGES)
            .where { "participantUids" contains uid }
            .snapshots
            .map { snapshot ->
                snapshot.documents.map(::toChatMessage)
                    .sortedBy { it.createdAtEpochMillis ?: Long.MAX_VALUE }
            }

    suspend fun sendMessage(
        conversation: Conversation,
        senderUid: String,
        senderScreenName: String,
        body: String,
    ) {
        val clean = body.trim().take(2000)
        require(clean.isNotEmpty()) { "Message cannot be empty." }
        require(senderUid in conversation.participantUids) { "You are no longer a member of this conversation." }

        val messageId = "msg_${newId()}"
        db.collection(FirestoreSchema.CONVERSATIONS)
            .document(conversation.id)
            .collection(FirestoreSchema.MESSAGES)
            .document(messageId)
            .set(MessageWrite(
                conversationId = conversation.id,
                participantUids = conversation.participantUids,
                senderUid = senderUid,
                senderScreenName = senderScreenName.take(100),
                body = clean,
            ))

        val unread = conversation.unreadCounts.toMutableMap()
        conversation.participantUids.forEach { participant ->
            unread[participant] = if (participant == senderUid) 0L else (unread[participant] ?: 0L) + 1L
        }
        val preview = if (conversation.isGroup) {
            "${senderScreenName.take(24)}: ${clean.take(150)}"
        } else {
            clean.take(180)
        }
        db.collection(FirestoreSchema.CONVERSATIONS).document(conversation.id).updateFields {
            "lastMessage" to preview
            "lastSenderUid" to senderUid
            "lastMessageAt" to FieldValue.serverTimestamp()
            "unreadCounts" to unread
            "deletedFor" to emptyList<String>()
            "updatedAt" to FieldValue.serverTimestamp()
        }
    }

    suspend fun createGroupConversation(
        creatorUid: String,
        creatorScreenName: String,
        creatorInitials: String,
        groupName: String,
        members: List<DirectoryMember>,
        creatorPhotoData: String? = null,
        groupPhotoData: String? = null,
    ): String {
        val cleanName = groupName.trim().take(60)
        require(cleanName.isNotEmpty()) { "Please enter a group chat name." }
        val additions = members
            .filter { it.ownerUid.isNotBlank() && it.ownerUid != creatorUid }
            .distinctBy { it.ownerUid }
        require(additions.isNotEmpty()) { "Select at least one member for the group chat." }

        val participantIds = (listOf(creatorUid) + additions.map { it.ownerUid }).distinct().sorted()
        val names = mutableMapOf<String, String>(creatorUid to creatorScreenName.take(100))
        val initials = mutableMapOf<String, String>(creatorUid to creatorInitials.take(4))
        val photos = mutableMapOf<String, String>(creatorUid to creatorPhotoData.orEmpty())
        val unread = mutableMapOf<String, Long>(creatorUid to 0L)
        additions.forEach { member ->
            names[member.ownerUid] = (member.empyrScreenName?.takeIf { it.isNotBlank() } ?: member.fullName).take(100)
            initials[member.ownerUid] = member.avatarInitials.ifBlank { "EM" }.take(4)
            photos[member.ownerUid] = member.photoData.orEmpty()
            unread[member.ownerUid] = 0L
        }

        val id = "grp_${newId()}"
        db.collection(FirestoreSchema.CONVERSATIONS).document(id).set(
            GroupConversationWrite(
                isGroup = true,
                groupName = cleanName,
                createdByUid = creatorUid,
                participantUids = participantIds,
                participantNames = names,
                participantInitials = initials,
                participantPhotos = photos,
                lastMessage = "${creatorScreenName.take(24)} created the group \\\"$cleanName\\\"".replace("\\\\", "\\"),
                lastSenderUid = creatorUid,
                unreadCounts = unread,
                deletedFor = emptyList(),
            )
        )
        if (!groupPhotoData.isNullOrBlank()) {
            db.collection(FirestoreSchema.CONVERSATIONS).document(id).updateFields {
                "groupPhotoData" to groupPhotoData
            }
        }
        return id
    }

    suspend fun addGroupMembers(
        conversationId: String,
        callerUid: String,
        members: List<DirectoryMember>,
    ) {
        val ref = db.collection(FirestoreSchema.CONVERSATIONS).document(conversationId)
        val additions = members.filter { it.ownerUid.isNotBlank() && it.ownerUid != callerUid }
            .distinctBy { it.ownerUid }
        require(additions.isNotEmpty()) { "Select at least one new member." }

        db.runTransaction {
            val snapshot = get(ref)
            require(snapshot.exists) { "This group chat could not be found." }
            val conversation = toConversation(snapshot)
            require(conversation.isGroup || conversation.groupName != null || conversationId.startsWith("grp_")) {
                "Members can only be added to group chats."
            }
            require(callerUid in conversation.participantUids) { "You must be a member of this group to add people." }

            val newMembers = additions.filter { it.ownerUid !in conversation.participantUids }
            require(newMembers.isNotEmpty()) { "All selected members are already in this group." }
            val ids = (conversation.participantUids + newMembers.map { it.ownerUid }).distinct()
            val names = conversation.participantNames.toMutableMap()
            val initials = conversation.participantInitials.toMutableMap()
            val photos = conversation.participantPhotos.toMutableMap()
            val unread = conversation.unreadCounts.toMutableMap()
            newMembers.forEach { member ->
                names[member.ownerUid] = (member.empyrScreenName?.takeIf { it.isNotBlank() } ?: member.fullName).take(100)
                initials[member.ownerUid] = member.avatarInitials.ifBlank { "EM" }.take(4)
                photos[member.ownerUid] = member.photoData.orEmpty()
                unread[member.ownerUid] = 0L
            }
            updateFields(ref) {
                "participantUids" to ids
                "participantNames" to names
                "participantInitials" to initials
                "participantPhotos" to photos
                "unreadCounts" to unread
                "updatedAt" to FieldValue.serverTimestamp()
            }
        }
    }

    suspend fun removeGroupMember(
        conversationId: String,
        callerUid: String,
        memberUid: String,
    ) {
        require(memberUid.isNotBlank() && memberUid != callerUid) {
            "Select another member to remove."
        }
        val ref = db.collection(FirestoreSchema.CONVERSATIONS).document(conversationId)
        db.runTransaction {
            val snapshot = get(ref)
            require(snapshot.exists) { "This group chat could not be found." }
            val conversation = toConversation(snapshot)
            require(conversation.isGroup || conversation.groupName != null || conversationId.startsWith("grp_")) {
                "Members can only be removed from group chats."
            }
            require(callerUid in conversation.participantUids) { "You must be a member of this group." }
            require(memberUid in conversation.participantUids) { "That member is no longer in this group." }

            updateFields(ref) {
                "participantUids" to (conversation.participantUids - memberUid)
                "participantNames" to (conversation.participantNames - memberUid)
                "participantInitials" to (conversation.participantInitials - memberUid)
                "participantPhotos" to (conversation.participantPhotos - memberUid)
                "unreadCounts" to (conversation.unreadCounts - memberUid)
                "updatedAt" to FieldValue.serverTimestamp()
            }
        }
    }

    /**
     * Remove a deleted account from every group/direct conversation it joined.
     * Call this from the trusted member-deletion flow before deleting its profile.
     */
    suspend fun removeDeletedAccountFromConversations(deletedUid: String) {
        require(deletedUid.isNotBlank())
        val matches = db.collection(FirestoreSchema.CONVERSATIONS)
            .where { "participantUids" contains deletedUid }
            .get()
            .documents

        matches.forEach { match ->
            val ref = db.collection(FirestoreSchema.CONVERSATIONS).document(match.id)
            db.runTransaction {
                val fresh = get(ref)
                if (!fresh.exists) return@runTransaction
                val conversation = toConversation(fresh)
                updateFields(ref) {
                    "participantUids" to (conversation.participantUids - deletedUid)
                    "participantNames" to (conversation.participantNames - deletedUid)
                    "participantInitials" to (conversation.participantInitials - deletedUid)
                    "participantPhotos" to (conversation.participantPhotos - deletedUid)
                    "unreadCounts" to (conversation.unreadCounts - deletedUid)
                    "deletedFor" to (conversation.deletedFor - deletedUid)
                    "updatedAt" to FieldValue.serverTimestamp()
                }
            }
        }
    }

    private fun toConversation(document: DocumentSnapshot): Conversation {
        fun timestamp(field: String): Long? =
            runCatching { document.get<Timestamp?>(field)?.toMilliseconds()?.toLong() }.getOrNull()

        return Conversation(
            id = document.id,
            isGroup = runCatching { document.get<Boolean>("isGroup") }.getOrDefault(false),
            groupName = runCatching { document.get<String?>("groupName") }.getOrNull(),
            groupPhotoData = runCatching { document.get<String?>("groupPhotoData") }.getOrNull(),
            createdByUid = runCatching { document.get<String?>("createdByUid") }.getOrNull(),
            participantUids = runCatching { document.get<List<String>>("participantUids") }.getOrDefault(emptyList()),
            participantNames = runCatching { document.get<Map<String, String>>("participantNames") }.getOrDefault(emptyMap()),
            participantInitials = runCatching { document.get<Map<String, String>>("participantInitials") }.getOrDefault(emptyMap()),
            participantPhotos = runCatching { document.get<Map<String, String>>("participantPhotos") }.getOrDefault(emptyMap()),
            lastMessage = runCatching { document.get<String>("lastMessage") }.getOrDefault(""),
            lastSenderUid = runCatching { document.get<String>("lastSenderUid") }.getOrDefault(""),
            unreadCounts = runCatching { document.get<Map<String, Long>>("unreadCounts") }.getOrDefault(emptyMap()),
            deletedFor = runCatching { document.get<List<String>>("deletedFor") }.getOrDefault(emptyList()),
            lastMessageAtEpochMillis = timestamp("lastMessageAt"),
            createdAtEpochMillis = timestamp("createdAt"),
            updatedAtEpochMillis = timestamp("updatedAt"),
        )
    }

    private fun toChatMessage(document: DocumentSnapshot): ChatMessage {
        val createdAt = runCatching {
            document.get<Timestamp?>("createdAt")?.toMilliseconds()?.toLong()
        }.getOrNull()
        return ChatMessage(
            id = document.id,
            conversationId = runCatching { document.get<String>("conversationId") }.getOrDefault(""),
            participantUids = runCatching { document.get<List<String>>("participantUids") }.getOrDefault(emptyList()),
            senderUid = runCatching { document.get<String>("senderUid") }.getOrDefault(""),
            senderScreenName = runCatching { document.get<String>("senderScreenName") }.getOrDefault(""),
            body = runCatching { document.get<String>("body") }.getOrDefault(""),
            createdAtEpochMillis = createdAt,
        )
    }

    private fun newId(): String =
        Random.nextLong().toULong().toString(16).padStart(16, '0')
}
