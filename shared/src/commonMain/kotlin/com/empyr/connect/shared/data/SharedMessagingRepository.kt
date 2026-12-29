package com.empyr.connect.shared.data

import com.empyr.connect.shared.model.ChatMessage
import com.empyr.connect.shared.model.Conversation
import com.empyr.connect.shared.model.DirectoryMember
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import io.ktor.client.HttpClient
import io.ktor.client.request.accept
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlin.random.Random

internal expect fun createEmpyrHttpClient(): HttpClient

/**
 * Shared Supabase messaging adapter for the multiplatform messaging surface.
 * Firebase Authentication remains the identity provider; all conversation and
 * message reads/writes go through Supabase PostgREST and the Firebase-JWT RLS rules.
 */
class SharedMessagingRepository(
    private val supabaseUrl: String = SUPABASE_URL,
    private val publishableKey: String = SUPABASE_PUBLISHABLE_KEY,
    private val http: HttpClient = createEmpyrHttpClient(),
) {
    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        require(uid.isNotBlank()) { "A signed-in member is required." }
        while (true) {
            // Deletion is stored on each conversation_participants row, never inferred
            // from the legacy shared payload.deletedFor array.
            val deletedConversationIds = requestJson(
                path = "conversation_participants",
                query = mapOf(
                    "select" to "conversation_id,deleted_for,history_visible_from",
                    "user_id" to "eq.$uid",
                ),
            ).asArray().mapNotNull { item ->
                val participant = item.asObjectOrNull() ?: return@mapNotNull null
                participant.string("conversation_id")
                    ?.takeIf { participant.boolean("deleted_for") == true }
            }.toSet()
            val conversations = requestJson(
                path = "conversations",
                query = mapOf(
                    "select" to "*",
                    "payload->participantUids" to "cs.{$uid}",
                    "order" to "updated_at.desc",
                ),
            ).asArray().mapNotNull { item ->
                item.asObjectOrNull()?.let { row ->
                    row.let(::toConversation).let { conversation ->
                        val participant = requestJson(
                            path = "conversation_participants",
                            query = mapOf(
                                "select" to "history_visible_from",
                                "conversation_id" to "eq.${conversation.id}",
                                "user_id" to "eq.$uid",
                                "limit" to "1",
                            ),
                        ).asArray().firstOrNull()?.asObjectOrNull()
                        val cutoff = participant?.string("history_visible_from")
                        val lastMessageIsBeforeReset = cutoff != null &&
                            conversation.lastMessageAtEpochMillis != null &&
                            runCatching {
                                java.time.Instant.parse(cutoff).toEpochMilli() > conversation.lastMessageAtEpochMillis
                            }.getOrDefault(false)
                        conversation.copy(
                            lastMessage = if (lastMessageIsBeforeReset) "" else conversation.lastMessage,
                            lastSenderUid = if (lastMessageIsBeforeReset) "" else conversation.lastSenderUid,
                            deletedFor = if (conversation.id in deletedConversationIds) listOf(uid) else emptyList()
                        )
                    }
                }
            }
            emit(
                conversations.filter { uid !in it.deletedFor && it.lastMessage.isNotBlank() }
                    .sortedBy { it.createdAtEpochMillis ?: Long.MAX_VALUE }
                    .distinctBy { conversation ->
                        if (!conversation.isGroup && conversation.participantUids.size == 2) {
                            conversation.participantUids.sorted().joinToString("|")
                        } else conversation.id
                    }
                    .sortedByDescending { it.lastMessageAtEpochMillis ?: it.updatedAtEpochMillis ?: it.createdAtEpochMillis ?: 0L }
            )
            delay(POLL_INTERVAL_MS)
        }
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        require(uid.isNotBlank()) { "A signed-in member is required." }
        require(conversationId.isNotBlank()) { "Conversation ID is required." }
        while (true) {
            val participant = requestJson(
                path = "conversation_participants",
                query = mapOf(
                    "select" to "history_visible_from",
                    "conversation_id" to "eq.$conversationId",
                    "user_id" to "eq.$uid",
                    "limit" to "1",
                ),
            ).asArray().firstOrNull()?.asObjectOrNull()
            val cutoff = participant?.string("history_visible_from")
            val filters = buildMap {
                put("select", "*")
                put("conversation_id", "eq.$conversationId")
                put("order", "created_at.asc")
                cutoff?.takeIf { it.isNotBlank() }?.let { put("created_at", "gte.$it") }
            }
            emit(
                requestJson(path = "chat_messages", query = filters)
                    .asArray().mapNotNull { it.asObjectOrNull()?.let(::toChatMessage) }
            )
            delay(POLL_INTERVAL_MS)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        senderUid: String,
        senderScreenName: String,
        body: String,
    ) {
        val clean = body.trim().take(2000)
        require(clean.isNotEmpty()) { "Message cannot be empty." }
        require(senderUid in conversation.participantUids) {
            "You are no longer a member of this conversation."
        }
        callFunction(
            "send-empyr-message",
            buildJsonObject {
                put("messageId", JsonPrimitive("msg_${newId()}"))
                put("conversationId", JsonPrimitive(conversation.id))
                put("senderScreenName", JsonPrimitive(senderScreenName.take(100)))
                put("body", JsonPrimitive(clean))
                put("messagePayload", JsonObject(emptyMap()))
            },
        )
    }

    @Suppress("UNUSED_PARAMETER")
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
        val participantIds = (listOf(creatorUid) + members
            .map { it.ownerUid }
            .filter { it.isNotBlank() && it != creatorUid })
            .distinct()
            .sorted()
        require(participantIds.size >= 2) { "Select at least one member for the group chat." }

        val id = "grp_${newId()}"
        callFunction(
            "create-group-conversation",
            buildJsonObject {
                put("conversationId", JsonPrimitive(id))
                put("groupName", JsonPrimitive(cleanName))
                put("groupPhotoData", groupPhotoData?.let(::JsonPrimitive) ?: JsonNull)
                put("memberUids", JsonArray(participantIds.map(::JsonPrimitive)))
            },
        )
        return id
    }
    suspend fun addGroupMembers(
        conversationId: String,
        callerUid: String,
        members: List<DirectoryMember>,
    ) {
        val targets = members.filter { it.ownerUid.isNotBlank() && it.ownerUid != callerUid }
            .distinctBy { it.ownerUid }.map { it.ownerUid }
        require(targets.isNotEmpty()) { "Select at least one new member." }
        callFunction(
            "manage-group-members",
            buildJsonObject {
                put("conversationId", JsonPrimitive(conversationId))
                put("action", JsonPrimitive("ADD"))
                put("targetUids", JsonArray(targets.map(::JsonPrimitive)))
            },
        )
    }

    suspend fun removeGroupMember(
        conversationId: String,
        callerUid: String,
        memberUid: String,
    ) {
        require(memberUid.isNotBlank() && memberUid != callerUid) {
            "Select another member to remove."
        }
        callFunction(
            "manage-group-members",
            buildJsonObject {
                put("conversationId", JsonPrimitive(conversationId))
                put("action", JsonPrimitive("REMOVE"))
                put("targetUids", JsonArray(listOf(JsonPrimitive(memberUid))))
            },
        )
    }

    /**
     * This trusted operation now uses the Supabase member-cleanup Edge Function.
     * It requires an administrator Firebase identity and never edits Firestore.
     */
    suspend fun removeDeletedAccountFromConversations(deletedUid: String) {
        require(deletedUid.isNotBlank()) { "A member account is required." }
        callFunction(
            "admin-delete-member",
            buildJsonObject { put("targetUid", JsonPrimitive(deletedUid)) },
        )
    }

    suspend fun updateGroupDetails(conversationId: String, groupName: String, groupPhotoData: String?) {
        val cleanName = groupName.trim().take(60)
        require(cleanName.isNotEmpty()) { "Group name cannot be empty." }
        val rows = requestJson(
            "conversations",
            query = mapOf("id" to "eq.$conversationId", "select" to "*", "limit" to "1"),
        ).asArray()
        val row = rows.firstOrNull()?.asObjectOrNull() ?: error("Conversation not found.")
        val payload = row["payload"].asObjectOrNull()?.toMutableMap() ?: mutableMapOf()
        payload["groupName"] = JsonPrimitive(cleanName)
        payload["groupPhotoData"] = JsonPrimitive(groupPhotoData?.takeIf { it.isNotBlank() }.orEmpty())
        requestJson(
            "conversations",
            HttpMethod.Patch,
            query = mapOf("id" to "eq.$conversationId"),
            body = buildJsonObject {
                put("payload", JsonObject(payload))
            },
        )
    }

    fun close() {
        http.close()
    }

    private suspend fun callFunction(name: String, body: JsonObject) {
        val token = firebaseToken()
        val response = http.request("${supabaseUrl.trimEnd('/')}/functions/v1/$name") {
            method = HttpMethod.Post
            header("apikey", publishableKey)
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val message = runCatching { Json.parseToJsonElement(text).asObjectOrNull()?.string("error") }.getOrNull()
            error(message ?: "Supabase function $name failed (HTTP ${response.status.value}).")
        }
        val result = runCatching { Json.parseToJsonElement(text).asObjectOrNull() }.getOrNull()
        if (result?.boolean("ok") != true) error("Supabase function $name did not confirm the request.")
    }

    private suspend fun requestJson(
        path: String,
        method: HttpMethod = HttpMethod.Get,
        query: Map<String, String> = emptyMap(),
        body: JsonElement? = null,
        profile: String = "empyr_app",
    ): JsonElement {
        val token = firebaseToken()
        val response = http.request("${supabaseUrl.trimEnd('/')}/rest/v1/$path") {
            this.method = method
            header("apikey", publishableKey)
            header(HttpHeaders.Authorization, "Bearer $token")
            header("Accept-Profile", profile)
            if (method != HttpMethod.Get) {
                header("Content-Profile", profile)
                header("Prefer", "return=representation")
            }
            accept(ContentType.Application.Json)
            query.forEach { (key, value) -> parameter(key, value) }
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }
        }
        val responseText = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val detail = runCatching {
                Json.parseToJsonElement(responseText).asObjectOrNull()?.let {
                    it.string("message") ?: it.string("details") ?: it.string("hint")
                }
            }.getOrNull()
            error(detail ?: "Supabase request failed (HTTP ${response.status.value}).")
        }
        return if (responseText.isBlank()) JsonNull else Json.parseToJsonElement(responseText)
    }

    private suspend fun firebaseToken(): String =
        Firebase.auth.currentUser?.getIdToken(false)
            ?.takeIf { it.isNotBlank() }
            ?: error("Please sign in to continue.")

    private fun toConversation(row: JsonObject): Conversation {
        val payload = row["payload"].asObjectOrNull() ?: JsonObject(emptyMap())
        return Conversation(
            id = row.string("id").orEmpty(),
            isGroup = row.boolean("is_group") ?: payload.boolean("isGroup") ?: false,
            groupName = payload.string("groupName"),
            groupPhotoData = payload.string("groupPhotoData"),
            createdByUid = row.string("created_by_uid") ?: payload.string("createdByUid"),
            participantUids = payload.stringList("participantUids"),
            participantNames = payload.stringMap("participantNames"),
            participantInitials = payload.stringMap("participantInitials"),
            participantPhotos = payload.stringMap("participantPhotos"),
            lastMessage = payload.string("lastMessage").orEmpty(),
            lastSenderUid = payload.string("lastSenderUid").orEmpty(),
            unreadCounts = payload.longMap("unreadCounts"),
            deletedFor = payload.stringList("deletedFor"),
            lastMessageAtEpochMillis = row.string("last_message_at").toEpochMillisOrNull(),
            createdAtEpochMillis = row.string("created_at").toEpochMillisOrNull(),
            updatedAtEpochMillis = row.string("updated_at").toEpochMillisOrNull(),
        )
    }

    private fun toChatMessage(row: JsonObject): ChatMessage {
        val payload = row["payload"].asObjectOrNull() ?: JsonObject(emptyMap())
        return ChatMessage(
            id = row.string("id").orEmpty(),
            conversationId = row.string("conversation_id") ?: payload.string("conversationId").orEmpty(),
            participantUids = payload.stringList("participantUids"),
            senderUid = row.string("sender_uid") ?: payload.string("senderUid").orEmpty(),
            senderScreenName = payload.string("senderScreenName").orEmpty(),
            body = row.string("body") ?: payload.string("body").orEmpty(),
            createdAtEpochMillis = row.string("created_at").toEpochMillisOrNull(),
        )
    }

    private fun Map<String, String>.toStringJsonObject(): JsonObject =
        JsonObject(mapValues { JsonPrimitive(it.value) })

    private fun Map<String, JsonPrimitive>.toPrimitiveJsonObject(): JsonObject = JsonObject(this)

    private fun JsonElement?.asArray(): JsonArray = this as? JsonArray ?: JsonArray(emptyList())
    private fun JsonElement?.asObjectOrNull(): JsonObject? = this as? JsonObject
    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.boolean(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull
    private fun JsonObject.stringList(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
    private fun JsonObject.stringMap(key: String): Map<String, String> =
        (this[key] as? JsonObject)?.mapNotNull { (k, v) ->
            (v as? JsonPrimitive)?.contentOrNull?.let { k to it }
        }?.toMap().orEmpty()
    private fun JsonObject.longMap(key: String): Map<String, Long> =
        (this[key] as? JsonObject)?.mapNotNull { (k, v) ->
            (v as? JsonPrimitive)?.longOrNull?.let { k to it }
        }?.toMap().orEmpty()

    private fun String?.toEpochMillisOrNull(): Long? =
        this?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }

    private fun newId(): String =
        Random.nextLong().toULong().toString(16).padStart(16, '0')

    companion object {
        private const val SUPABASE_URL = "https://zdcwyzkkhkhzsykrkwwy.supabase.co"
        private const val SUPABASE_PUBLISHABLE_KEY = "sb_publishable_VoZRNB-cmtqN2IsHwT9ctg_r-l0IQRi"
        private const val POLL_INTERVAL_MS = 15_000L
    }
}
