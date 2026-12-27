package com.empyr.connect.shared.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.empyr.connect.shared.data.SharedMessagingRepository
import com.empyr.connect.shared.model.Conversation
import kotlinx.coroutines.launch

/**
 * Shared native messaging feature. Uses Supabase conversations and chat_messages
 * through SharedMessagingRepository with Firebase-token authorization and RLS.
 *
 * The platform host must pass the authenticated Firebase UID and display name.
 */
@Composable
fun EmpyrMessagingScreen(
    currentUserUid: String,
    currentUserScreenName: String,
    repository: SharedMessagingRepository = SharedMessagingRepository(),
) {
    if (currentUserUid.isBlank()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MESSAGES", style = MaterialTheme.typography.headlineSmall)
                Text("Sign in is required to load your conversations.")
            }
        }
        return
    }

    val conversations by repository.observeConversations(currentUserUid)
        .collectAsState(initial = emptyList())
    var selected by remember { mutableStateOf<Conversation?>(null) }

    Surface(modifier = Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(modifier = Modifier.weight(0.38f).fillMaxSize()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("MESSAGES", style = MaterialTheme.typography.titleLarge)
                    if (conversations.isEmpty()) {
                        Text("No conversations yet.", style = MaterialTheme.typography.bodyMedium)
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(conversations, key = { it.id }) { conversation ->
                            val title = conversation.groupName
                                ?: conversation.participantNames
                                    .filterKeys { it != currentUserUid }.values.firstOrNull()
                                ?: "Conversation"
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { selected = conversation }
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        conversation.lastMessage.ifBlank { "No messages yet" },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                    )
                                    val unread = conversation.unreadCounts[currentUserUid] ?: 0L
                                    if (unread > 0) Text("$unread unread", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            Card(modifier = Modifier.weight(0.62f).fillMaxSize()) {
                val active = selected
                if (active == null) {
                    Column(Modifier.padding(20.dp)) {
                        Text("Select a conversation", style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    ConversationPanel(
                        conversation = active,
                        currentUserUid = currentUserUid,
                        currentUserScreenName = currentUserScreenName,
                        repository = repository,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationPanel(
    conversation: Conversation,
    currentUserUid: String,
    currentUserScreenName: String,
    repository: SharedMessagingRepository,
) {
    val messages by repository.observeMessages(currentUserUid, conversation.id)
        .collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var draft by remember(conversation.id) { mutableStateOf("") }
    val title = conversation.groupName
        ?: conversation.participantNames.filterKeys { it != currentUserUid }.values.firstOrNull()
        ?: "Conversation"

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages, key = { it.id }) { message ->
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        if (message.senderUid == currentUserUid) "You" else message.senderScreenName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(message.body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it.take(2000) },
                modifier = Modifier.weight(1f).padding(12.dp),
                singleLine = false,
                decorationBox = { inner ->
                    if (draft.isEmpty()) Text("Write a message…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    inner()
                },
            )
            Button(
                enabled = draft.isNotBlank(),
                onClick = {
                    val body = draft.trim()
                    scope.launch {
                        repository.sendMessage(conversation, currentUserUid, currentUserScreenName, body)
                        draft = ""
                    }
                },
            ) { Text("Send") }
        }
    }
}
