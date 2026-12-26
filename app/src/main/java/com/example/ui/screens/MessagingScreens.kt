package com.example.ui.screens

import android.net.Uri
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.DirectoryMember
import com.example.data.UiState
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.compressImageUriToBase64
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrLoadingBox
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.LocalEmpyrDarkTheme
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagingInboxScreen(
    currentUserId: String,
    conversationsState: UiState<List<Conversation>>,
    directoryMembers: List<DirectoryMember>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onStartChatWithMember: (DirectoryMember) -> Unit,
    onCreateGroupChat: (groupName: String, groupPhotoBase64: String?, members: List<DirectoryMember>) -> Unit = { _, _, _ -> },
    onOpenConversation: (Conversation) -> Unit,
    onOpenMemberProfile: (String) -> Unit = {},
    onDeleteForSelf: (Conversation) -> Unit,
    onArchive: (Conversation, Boolean) -> Unit = { _, _ -> },
    onPin: (Conversation, Boolean) -> Unit = { _, _ -> },
    onMarkRead: (Conversation) -> Unit = {},
    onBack: () -> Unit,
    showBackButton: Boolean = true
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    var search by remember { mutableStateOf("") }
    var showNewChat by remember { mutableStateOf(false) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var conversationPendingDeletion by remember { mutableStateOf<Conversation?>(null) }
    var selectedConversationIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val selectionMode = selectedConversationIds.isNotEmpty()
    val visibleConversations = conversations.filter { (currentUserId in it.archivedFor) == showArchived }
    val selectedConversations = visibleConversations.filter { it.id in selectedConversationIds }
    val filtered = remember(visibleConversations, search) {
        if (search.isBlank()) visibleConversations
        else visibleConversations.filter { conv ->
            val title = if (conv.isGroup || conv.id.startsWith("grp_") || !conv.groupName.isNullOrBlank()) {
                conv.groupName.orEmpty()
            } else {
                conv.participantNames.entries.firstOrNull { it.key != currentUserId }?.value.orEmpty()
            }
            title.contains(search, ignoreCase = true) || conv.lastMessage.contains(search, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        EmpyrTopBar(
            title = if (selectionMode) "${selectedConversationIds.size} selected" else "Messages",
            subtitle = if (selectionMode) "Choose an action for selected conversations" else if (showArchived) "Archived conversations" else "Private chats & group chats for approved members",
            onBack = if (selectionMode) ({ selectedConversationIds = emptySet() }) else if (showBackButton) onBack else null,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectionMode) {
                        TextButton(onClick = { selectedConversationIds = emptySet() }) { Text("Cancel") }
                    } else {
                    IconButton(
                        onClick = { showCreateGroup = true },
                        modifier = Modifier.testTag("messages_new_group_btn")
                    ) {
                        Icon(
                            Icons.Default.GroupAdd,
                            contentDescription = "Create group chat",
                            tint = if (dark) EmpyrGoldBright else cs.primary
                        )
                    }
                    IconButton(
                        onClick = { showNewChat = true },
                        modifier = Modifier.testTag("messages_new_chat_btn")
                    ) {
                        Icon(
                            Icons.Default.PersonSearch,
                            contentDescription = "Start new conversation",
                            tint = if (dark) EmpyrGoldBright else cs.primary
                        )
                    }
                    }
                }
            }
        )

        if (!selectionMode) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showArchived = false; selectedConversationIds = emptySet() }) { Text(if (!showArchived) "• Inbox" else "Inbox") }
                TextButton(onClick = { showArchived = true; selectedConversationIds = emptySet() }) { Text(if (showArchived) "• Archived" else "Archived") }
            }
        }

        if (selectionMode) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedConversations.forEach(onMarkRead); selectedConversationIds = emptySet() }) { Icon(Icons.Default.DoneAll, contentDescription = null); Text("Read") }
                TextButton(onClick = { selectedConversations.forEach { onArchive(it, showArchived.not()) }; selectedConversationIds = emptySet() }) { Icon(Icons.Default.Archive, contentDescription = null); Text(if (showArchived) "Restore" else "Archive") }
                TextButton(onClick = { selectedConversations.forEach { onPin(it, currentUserId !in it.pinnedFor) }; selectedConversationIds = emptySet() }) { Icon(Icons.Default.PushPin, contentDescription = null); Text("Pin") }
                TextButton(onClick = { confirmBulkDelete = true }) { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = cs.error); Text("Delete", color = cs.error) }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search by EMPYR Screen Name...") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("messages_search_input")
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            when (conversationsState) {
                is UiState.Loading -> EmpyrLoadingBox("Loading conversations...")
                is UiState.Error -> EmpyrErrorBanner(conversationsState.message, Modifier.padding(16.dp))
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmpyrEmptyState(
                            icon = Icons.Default.Chat,
                            title = "No Conversations Yet",
                            description = "Search for an approved member by EMPYR Screen Name to start a private message.",
                            actionLabel = "Start Chat",
                            onAction = { showNewChat = true }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { conv ->
                                val otherUid = conv.participantUids.firstOrNull { it != currentUserId }.orEmpty()
                                val isGroupConversation = conv.isGroup || conv.id.startsWith("grp_") || !conv.groupName.isNullOrBlank()
                                val displayName = if (isGroupConversation) {
                                    conv.groupName?.takeIf { it.isNotBlank() } ?: "Group Chat"
                                } else {
                                    conv.participantNames[otherUid] ?: "Member"
                                }
                                val initials = if (isGroupConversation) {
                                    displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                                        .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "GC" }
                                } else {
                                    conv.participantInitials[otherUid] ?: "EM"
                                }
                                val photoData = if (isGroupConversation) {
                                    conv.groupPhotoData?.takeIf { it.isNotBlank() }
                                        ?: conv.createdByUid?.let { conv.participantPhotos[it]?.takeIf { photo -> photo.isNotBlank() } }
                                } else {
                                    directoryMembers.firstOrNull { it.ownerUid == otherUid }?.photoData?.takeIf { it.isNotBlank() }
                                        ?: conv.participantPhotos[otherUid]?.takeIf { it.isNotBlank() }
                                }
                                val unread = conv.unreadCounts[currentUserId] ?: 0L
                                val selected = conv.id in selectedConversationIds
                                EmpyrSurfaceCard(onClick = null, modifier = Modifier.combinedClickable(
                                    onClick = { if (selectionMode) selectedConversationIds = if (selected) selectedConversationIds - conv.id else selectedConversationIds + conv.id else onOpenConversation(conv) },
                                    onLongClick = { selectedConversationIds = selectedConversationIds + conv.id }
                                )) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            MemberAvatarBadge(
                                                initials = initials,
                                                size = 44.dp,
                                                highlightGold = unread > 0 || isGroupConversation,
                                                photoData = photoData,
                                                modifier = if (!isGroupConversation && otherUid.isNotBlank()) {
                                                    Modifier.clickable { onOpenMemberProfile(otherUid) }
                                                } else Modifier
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    displayName,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = cs.onSurface
                                                )
                                                Text(
                                                    text = if (isGroupConversation) {
                                                        "${conv.participantUids.size} members • ${conv.lastMessage.ifBlank { "No messages yet" }}"
                                                    } else {
                                                        conv.lastMessage.ifBlank { "No messages yet" }
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (currentUserId in conv.pinnedFor) Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = EmpyrGold, modifier = Modifier.size(16.dp))
                                            if (selectionMode) Checkbox(checked = selected, onCheckedChange = { checked -> selectedConversationIds = if (checked) selectedConversationIds + conv.id else selectedConversationIds - conv.id })
                                            if (unread > 0) {
                                                StatusPill(label = "$unread", tone = StatusTone.GOLD)
                                            }
                                            if (!selectionMode) {
                                                IconButton(onClick = { onPin(conv, currentUserId !in conv.pinnedFor) }) { Icon(Icons.Default.PushPin, contentDescription = "Pin or unpin", tint = if (currentUserId in conv.pinnedFor) EmpyrGold else cs.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
                                                IconButton(onClick = { conversationPendingDeletion = conv }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete from inbox", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    if (confirmBulkDelete) {
        AlertDialog(onDismissRequest = { confirmBulkDelete = false }, containerColor = cs.surface,
            title = { Text("Delete ${selectedConversations.size} conversations?", color = cs.onSurface) },
            text = { Text("They will be removed from your inbox. Other participants may retain their history.", color = cs.onSurfaceVariant) },
            confirmButton = { TextButton(onClick = { selectedConversations.forEach(onDeleteForSelf); selectedConversationIds = emptySet(); confirmBulkDelete = false }) { Text("Delete", color = cs.error) } },
            dismissButton = { TextButton(onClick = { confirmBulkDelete = false }) { Text("Cancel") } })
    }

    conversationPendingDeletion?.let { pending ->
        AlertDialog(
            onDismissRequest = { conversationPendingDeletion = null },
            containerColor = cs.surface,
            title = { Text("Delete Conversation?", color = cs.onSurface) },
            text = { Text("This will permanently remove this conversation from your inbox. You will no longer see its previous messages. Other participants may retain their own history.", color = cs.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteForSelf(pending)
                    conversationPendingDeletion = null
                }) { Text("Delete", color = cs.error) }
            },
            dismissButton = {
                TextButton(onClick = { conversationPendingDeletion = null }) {
                    Text("Cancel", color = cs.onSurfaceVariant)
                }
            }
        )
    }

    if (showNewChat) {
        var memberQuery by remember { mutableStateOf("") }
        val candidates = directoryMembers.filter {
            it.ownerUid.isNotBlank() &&
                it.ownerUid != currentUserId &&
                (it.status == "ACTIVE" || it.status == "HONORARY") &&
                (memberQuery.isBlank() || it.publicScreenName.contains(memberQuery, ignoreCase = true))
        }
        AlertDialog(
            onDismissRequest = { showNewChat = false },
            containerColor = cs.surface,
            title = { Text("Message an Approved Member", color = cs.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = memberQuery,
                        onValueChange = { memberQuery = it },
                        placeholder = { Text("EMPYR Screen Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (candidates.isEmpty()) {
                        Text(
                            "No matching approved members found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    } else {
                        candidates.take(8).forEach { member ->
                            TextButton(
                                onClick = {
                                    showNewChat = false
                                    onStartChatWithMember(member)
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    MemberAvatarBadge(initials = member.avatarInitials, size = 34.dp, photoData = member.photoData)
                                    Spacer(Modifier.width(10.dp))
                                    Text(member.publicScreenName, color = cs.onSurface)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewChat = false }) { Text("Close") }
            }
        )
    }

    if (showCreateGroup) {
        CreateGroupChatDialog(
            currentUserId = currentUserId,
            directoryMembers = directoryMembers,
            onDismiss = { showCreateGroup = false },
            onCreate = { name, photoB64, selected ->
                showCreateGroup = false
                onCreateGroupChat(name, photoB64, selected)
            }
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ChatDetailScreen(
    conversation: Conversation,
    currentUserId: String,
    directoryMembers: List<DirectoryMember> = emptyList(),
    observeMessages: (String) -> Flow<List<ChatMessage>>,
    onMarkRead: (Conversation) -> Unit,
    onSendMessage: (Conversation, String) -> Unit,
    onSendImage: (Conversation, String) -> Unit = { _, _ -> },
    onUpdateGroupDetails: (convId: String, groupName: String, groupPhotoBase64: String?) -> Unit = { _, _, _ -> },
    onAddGroupMembers: (convId: String, members: List<DirectoryMember>) -> Unit = { _, _ -> },
    onRemoveGroupMember: (convId: String, memberUid: String) -> Unit = { _, _ -> },
    onOpenMemberProfile: (String) -> Unit = {},
    canManageGroupMembers: Boolean = false,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onBack: () -> Unit
) {
    var isLeaving by remember { mutableStateOf(false) }
    val handleBack = {
        isLeaving = true
        onBack()
    }
    BackHandler(onBack = handleBack)

    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    val otherUid = conversation.participantUids.firstOrNull { it != currentUserId }.orEmpty()
    val isGroupConversation = conversation.isGroup || conversation.id.startsWith("grp_") || !conversation.groupName.isNullOrBlank()
    val otherMemberPhoto = directoryMembers.firstOrNull { it.ownerUid == otherUid }?.photoData
    val headerTitle = if (isGroupConversation) {
        conversation.groupName?.takeIf { it.isNotBlank() } ?: "Group Chat"
    } else {
        conversation.participantNames[otherUid] ?: "Member"
    }
    val headerSubtitle = if (isGroupConversation) {
        "${conversation.participantUids.size} members • Group chat"
    } else {
        "Private conversation"
    }
    val headerInitials = if (isGroupConversation) {
        headerTitle.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "GC" }
    } else {
        conversation.participantInitials[otherUid] ?: "EM"
    }
    val headerPhoto = if (isGroupConversation) {
        conversation.groupPhotoData?.takeIf { it.isNotBlank() }
            ?: conversation.createdByUid?.let { conversation.participantPhotos[it]?.takeIf { photo -> photo.isNotBlank() } }
    } else {
        otherMemberPhoto?.takeIf { it.isNotBlank() } ?: conversation.participantPhotos[otherUid]?.takeIf { it.isNotBlank() }
    }
    val messages by observeMessages(conversation.id).collectAsStateWithLifecycle(initialValue = emptyList())
    var draft by remember { mutableStateOf("") }
    var pendingImageBase64 by remember { mutableStateOf<String?>(null) }
    var loadingImage by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            loadingImage = true
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    compressImageUriToBase64(context, uri, maxDim = 900, maxBytes = 240_000)
                }
                loadingImage = false
                result.fold(onSuccess = { (base64, _) -> pendingImageBase64 = base64 }, onFailure = { pendingImageBase64 = null })
            }
        }
    }
    var showEditGroup by remember { mutableStateOf(false) }
    var showAddMembers by remember { mutableStateOf(false) }
    var showManageMembers by remember { mutableStateOf(false) }
    var memberPendingRemoval by remember { mutableStateOf<DirectoryMember?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(conversation.id, messages.size) {
        onMarkRead(conversation)
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
    ) {
        EmpyrTopBar(
            title = headerTitle,
            subtitle = headerSubtitle,
            onBack = handleBack,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MemberAvatarBadge(
                        initials = headerInitials,
                        size = 36.dp,
                        highlightGold = isGroupConversation,
                        photoData = headerPhoto,
                        modifier = if (!isGroupConversation && otherUid.isNotBlank()) {
                            Modifier.clickable { onOpenMemberProfile(otherUid) }
                        } else Modifier
                    )
                    if (isGroupConversation) {
                        IconButton(
                            onClick = { showEditGroup = true },
                            modifier = Modifier.testTag("chat_edit_group_btn")
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit group name and photo",
                                tint = if (dark) EmpyrGoldBright else cs.primary
                            )
                        }
                    }
                }
            }
        )

        if (isGroupConversation && canManageGroupMembers) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surface)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { showAddMembers = true },
                    modifier = Modifier.weight(1f).testTag("chat_add_members_action")
                ) {
                    Icon(Icons.Default.GroupAdd, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add members")
                }
                TextButton(
                    onClick = { showManageMembers = true },
                    modifier = Modifier.weight(1f).testTag("chat_remove_members_action")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Remove members")
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize()) {
                    EmpyrEmptyState(
                        icon = Icons.Default.Chat,
                        title = "Start the Conversation",
                        description = if (isGroupConversation) {
                            "Send the first message to $headerTitle."
                        } else {
                            "Send a private message to $headerTitle."
                        }
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages.size, key = { index -> messages[index].id }) { index ->
                        val msg = messages[index]
                        val mine = msg.senderUid == currentUserId
                        val sentDate = msg.createdAt?.toDate()
                        val previousDate = messages.getOrNull(index - 1)?.createdAt?.toDate()
                        val dateKey = sentDate?.let { SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(it) }
                        val previousDateKey = previousDate?.let { SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(it) }
                        val showDateSeparator = sentDate != null && dateKey != previousDateKey
                        val timeStr = sentDate?.let {
                            SimpleDateFormat("h:mm a", Locale.getDefault()).format(it)
                        }.orEmpty()

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (showDateSeparator) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(sentDate!!),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                            ) {
                                if (!mine) {
                                    MemberAvatarBadge(
                                        initials = conversation.participantInitials[msg.senderUid] ?: "EM",
                                        size = 30.dp,
                                        photoData = directoryMembers.firstOrNull { it.ownerUid == msg.senderUid }?.photoData?.takeIf { it.isNotBlank() }
                                            ?: conversation.participantPhotos[msg.senderUid]?.takeIf { it.isNotBlank() },
                                        modifier = Modifier.clickable { onOpenMemberProfile(msg.senderUid) }
                                    )
                                    Spacer(Modifier.width(7.dp))
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (mine) EmpyrGold else cs.surfaceVariant
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                        if (!msg.imageBase64.isNullOrBlank()) {
                                            val bitmap = remember(msg.id, msg.imageBase64) {
                                                runCatching {
                                                    BitmapFactory.decodeByteArray(Base64.decode(msg.imageBase64, Base64.DEFAULT), 0, Base64.decode(msg.imageBase64, Base64.DEFAULT).size)?.asImageBitmap()
                                                }.getOrNull()
                                            }
                                            if (bitmap != null) {
                                                Image(bitmap = bitmap, contentDescription = "Attached image", modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp), contentScale = ContentScale.Fit)
                                            }
                                        }
                                        if (msg.body.isNotBlank() && msg.body != "Photo") Text(
                                            text = msg.body,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                            color = if (mine) EmpyrObsidian else cs.onSurface
                                        )
                                    }
                                }
                            }
                            if (timeStr.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                                ) {
                                    if (!mine) Spacer(Modifier.width(37.dp))
                                    Text(
                                        text = timeStr,
                                        modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddMembers && isGroupConversation) {
            var memberQuery by remember { mutableStateOf("") }
            var selectedUids by remember { mutableStateOf(setOf<String>()) }
            val existingUids = conversation.participantUids.toSet()
            val candidates = directoryMembers.filter { member ->
                member.ownerUid.isNotBlank() &&
                    member.ownerUid !in existingUids &&
                    member.ownerUid != currentUserId &&
                    (member.status == "ACTIVE" || member.status == "HONORARY") &&
                    (memberQuery.isBlank() || member.publicScreenName.contains(memberQuery, ignoreCase = true))
            }
            AlertDialog(
                onDismissRequest = { showAddMembers = false },
                containerColor = cs.surface,
                title = { Text("Add Members", color = cs.onSurface) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Choose approved members who are not in this group yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = memberQuery,
                            onValueChange = { memberQuery = it },
                            placeholder = { Text("Search members") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (candidates.isEmpty()) {
                            Text(
                                if (memberQuery.isBlank()) "Everyone eligible is already in this group."
                                else "No matching approved members found.",
                                color = cs.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                candidates.take(30).forEach { member ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            selectedUids = if (member.ownerUid in selectedUids) {
                                                selectedUids - member.ownerUid
                                            } else {
                                                selectedUids + member.ownerUid
                                            }
                                        }.padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = member.ownerUid in selectedUids,
                                            onCheckedChange = { checked ->
                                                selectedUids = if (checked) selectedUids + member.ownerUid
                                                else selectedUids - member.ownerUid
                                            }
                                        )
                                        MemberAvatarBadge(
                                            initials = member.avatarInitials,
                                            size = 34.dp,
                                            photoData = member.photoData
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            member.publicScreenName,
                                            color = cs.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = selectedUids.isNotEmpty(),
                        onClick = {
                            val selected = directoryMembers.filter { it.ownerUid in selectedUids }
                            showAddMembers = false
                            onAddGroupMembers(conversation.id, selected)
                        }
                    ) {
                        Text("Add ${selectedUids.size} Member${if (selectedUids.size == 1) "" else "s"}")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddMembers = false }) { Text("Cancel") }
                }
            )
        }

        if (showManageMembers && isGroupConversation) {
            val currentMembers = conversation.participantUids
                .filter { it != currentUserId }
                .map { uid ->
                    directoryMembers.firstOrNull { it.ownerUid == uid }
                        ?: DirectoryMember(
                            ownerUid = uid,
                            fullName = conversation.participantNames[uid] ?: "Member",
                            empyrScreenName = conversation.participantNames[uid],
                            avatarInitials = conversation.participantInitials[uid] ?: "EM",
                            photoData = conversation.participantPhotos[uid]
                        )
                }
            AlertDialog(
                onDismissRequest = { showManageMembers = false },
                containerColor = cs.surface,
                title = { Text("Group Members", color = cs.onSurface) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Remove a member from this group. Their account and other conversations will remain unchanged.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        if (currentMembers.isEmpty()) {
                            Text("No other members in this group.", color = cs.onSurfaceVariant)
                        } else {
                            currentMembers.forEach { member ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatarBadge(
                                        initials = member.avatarInitials,
                                        size = 34.dp,
                                        photoData = member.photoData
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        member.publicScreenName,
                                        color = cs.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { memberPendingRemoval = member }) {
                                        Text("Remove")
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showManageMembers = false }) { Text("Done") }
                }
            )
        }

        memberPendingRemoval?.let { member ->
            AlertDialog(
                onDismissRequest = { memberPendingRemoval = null },
                containerColor = cs.surface,
                title = { Text("Remove group member?", color = cs.onSurface) },
                text = {
                    Text(
                        "Remove ${member.publicScreenName} from this group? Their account will not be deleted.",
                        color = cs.onSurfaceVariant
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        memberPendingRemoval = null
                        onRemoveGroupMember(conversation.id, member.ownerUid)
                    }) { Text("Remove") }
                },
                dismissButton = {
                    TextButton(onClick = { memberPendingRemoval = null }) { Text("Cancel") }
                }
            )
        }

        if (showEditGroup && isGroupConversation) {
            EditGroupChatDialog(
                conversation = conversation,
                onDismiss = { showEditGroup = false },
                onSave = { name, photoB64 ->
                    showEditGroup = false
                    onUpdateGroupDetails(conversation.id, name, photoB64)
                }
            )
        }

        if (!isLeaving && pendingImageBase64 != null) {
            TextButton(onClick = { pendingImageBase64 = null }, modifier = Modifier.fillMaxWidth()) { Text("Remove selected image") }
        }
        if (!isLeaving) Row(
            modifier = Modifier.fillMaxWidth().background(cs.surface).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = { if (!loadingImage) imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !loadingImage) {
                Icon(Icons.Default.AddAPhoto, contentDescription = "Attach image", tint = if (dark) EmpyrGoldBright else cs.primary)
            }
            OutlinedTextField(value = draft, onValueChange = { draft = it }, placeholder = { Text(if (loadingImage) "Preparing image..." else "Type a message...") }, modifier = Modifier.weight(1f).testTag("chat_message_input"), shape = RoundedCornerShape(12.dp), maxLines = 4)
            IconButton(onClick = {
                val text = draft.trim()
                if (text.isNotEmpty()) { onSendMessage(conversation, text); draft = "" }
                pendingImageBase64?.let { onSendImage(conversation, it); pendingImageBase64 = null }
            }, enabled = draft.isNotBlank() || pendingImageBase64 != null, modifier = Modifier.testTag("chat_send_btn")) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = if (draft.isNotBlank() || pendingImageBase64 != null) (if (dark) EmpyrGoldBright else cs.primary) else cs.onSurfaceVariant)
            }
        }
    }
}
}{selectedConversationIds.size} selected" else "Messages",
            subtitle = if (selectionMode) "Choose an action for selected conversations" else "Private chats & group chats for approved members",
            onBack = if (selectionMode) ({ selectedConversationIds = emptySet() }) else if (showBackButton) onBack else null,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showCreateGroup = true },
                        modifier = Modifier.testTag("messages_new_group_btn")
                    ) {
                        Icon(
                            Icons.Default.GroupAdd,
                            contentDescription = "Create group chat",
                            tint = if (dark) EmpyrGoldBright else cs.primary
                        )
                    }
                    IconButton(
                        onClick = { showNewChat = true },
                        modifier = Modifier.testTag("messages_new_chat_btn")
                    ) {
                        Icon(
                            Icons.Default.PersonSearch,
                            contentDescription = "Start new conversation",
                            tint = if (dark) EmpyrGoldBright else cs.primary
                        )
                    }
                }
            }
        )

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search by EMPYR Screen Name...") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("messages_search_input")
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            when (conversationsState) {
                is UiState.Loading -> EmpyrLoadingBox("Loading conversations...")
                is UiState.Error -> EmpyrErrorBanner(conversationsState.message, Modifier.padding(16.dp))
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmpyrEmptyState(
                            icon = Icons.Default.Chat,
                            title = "No Conversations Yet",
                            description = "Search for an approved member by EMPYR Screen Name to start a private message.",
                            actionLabel = "Start Chat",
                            onAction = { showNewChat = true }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { conv ->
                                val otherUid = conv.participantUids.firstOrNull { it != currentUserId }.orEmpty()
                                val isGroupConversation = conv.isGroup || conv.id.startsWith("grp_") || !conv.groupName.isNullOrBlank()
                                val displayName = if (isGroupConversation) {
                                    conv.groupName?.takeIf { it.isNotBlank() } ?: "Group Chat"
                                } else {
                                    conv.participantNames[otherUid] ?: "Member"
                                }
                                val initials = if (isGroupConversation) {
                                    displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                                        .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "GC" }
                                } else {
                                    conv.participantInitials[otherUid] ?: "EM"
                                }
                                val photoData = if (isGroupConversation) {
                                    conv.groupPhotoData?.takeIf { it.isNotBlank() }
                                        ?: conv.createdByUid?.let { conv.participantPhotos[it]?.takeIf { photo -> photo.isNotBlank() } }
                                } else {
                                    directoryMembers.firstOrNull { it.ownerUid == otherUid }?.photoData?.takeIf { it.isNotBlank() }
                                        ?: conv.participantPhotos[otherUid]?.takeIf { it.isNotBlank() }
                                }
                                val unread = conv.unreadCounts[currentUserId] ?: 0L
                                EmpyrSurfaceCard(onClick = { onOpenConversation(conv) }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            MemberAvatarBadge(
                                                initials = initials,
                                                size = 44.dp,
                                                highlightGold = unread > 0 || isGroupConversation,
                                                photoData = photoData,
                                                modifier = if (!isGroupConversation && otherUid.isNotBlank()) {
                                                    Modifier.clickable { onOpenMemberProfile(otherUid) }
                                                } else Modifier
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    displayName,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = cs.onSurface
                                                )
                                                Text(
                                                    text = if (isGroupConversation) {
                                                        "${conv.participantUids.size} members • ${conv.lastMessage.ifBlank { "No messages yet" }}"
                                                    } else {
                                                        conv.lastMessage.ifBlank { "No messages yet" }
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (unread > 0) {
                                                StatusPill(label = "$unread", tone = StatusTone.GOLD)
                                            }
                                            IconButton(onClick = { conversationPendingDeletion = conv }) {
                                                Icon(
                                                    Icons.Default.DeleteOutline,
                                                    contentDescription = "Delete from inbox",
                                                    tint = cs.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    conversationPendingDeletion?.let { pending ->
        AlertDialog(
            onDismissRequest = { conversationPendingDeletion = null },
            containerColor = cs.surface,
            title = { Text("Delete Conversation?", color = cs.onSurface) },
            text = { Text("This will permanently remove this conversation from your inbox. You will no longer see its previous messages. Other participants may retain their own history.", color = cs.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteForSelf(pending)
                    conversationPendingDeletion = null
                }) { Text("Delete", color = cs.error) }
            },
            dismissButton = {
                TextButton(onClick = { conversationPendingDeletion = null }) {
                    Text("Cancel", color = cs.onSurfaceVariant)
                }
            }
        )
    }

    if (showNewChat) {
        var memberQuery by remember { mutableStateOf("") }
        val candidates = directoryMembers.filter {
            it.ownerUid.isNotBlank() &&
                it.ownerUid != currentUserId &&
                (it.status == "ACTIVE" || it.status == "HONORARY") &&
                (memberQuery.isBlank() || it.publicScreenName.contains(memberQuery, ignoreCase = true))
        }
        AlertDialog(
            onDismissRequest = { showNewChat = false },
            containerColor = cs.surface,
            title = { Text("Message an Approved Member", color = cs.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = memberQuery,
                        onValueChange = { memberQuery = it },
                        placeholder = { Text("EMPYR Screen Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (candidates.isEmpty()) {
                        Text(
                            "No matching approved members found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    } else {
                        candidates.take(8).forEach { member ->
                            TextButton(
                                onClick = {
                                    showNewChat = false
                                    onStartChatWithMember(member)
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    MemberAvatarBadge(initials = member.avatarInitials, size = 34.dp, photoData = member.photoData)
                                    Spacer(Modifier.width(10.dp))
                                    Text(member.publicScreenName, color = cs.onSurface)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewChat = false }) { Text("Close") }
            }
        )
    }

    if (showCreateGroup) {
        CreateGroupChatDialog(
            currentUserId = currentUserId,
            directoryMembers = directoryMembers,
            onDismiss = { showCreateGroup = false },
            onCreate = { name, photoB64, selected ->
                showCreateGroup = false
                onCreateGroupChat(name, photoB64, selected)
            }
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ChatDetailScreen(
    conversation: Conversation,
    currentUserId: String,
    directoryMembers: List<DirectoryMember> = emptyList(),
    observeMessages: (String) -> Flow<List<ChatMessage>>,
    onMarkRead: (Conversation) -> Unit,
    onSendMessage: (Conversation, String) -> Unit,
    onUpdateGroupDetails: (convId: String, groupName: String, groupPhotoBase64: String?) -> Unit = { _, _, _ -> },
    onAddGroupMembers: (convId: String, members: List<DirectoryMember>) -> Unit = { _, _ -> },
    onRemoveGroupMember: (convId: String, memberUid: String) -> Unit = { _, _ -> },
    onOpenMemberProfile: (String) -> Unit = {},
    canManageGroupMembers: Boolean = false,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onBack: () -> Unit
) {
    var isLeaving by remember { mutableStateOf(false) }
    val handleBack = {
        isLeaving = true
        onBack()
    }
    BackHandler(onBack = handleBack)

    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    val otherUid = conversation.participantUids.firstOrNull { it != currentUserId }.orEmpty()
    val isGroupConversation = conversation.isGroup || conversation.id.startsWith("grp_") || !conversation.groupName.isNullOrBlank()
    val otherMemberPhoto = directoryMembers.firstOrNull { it.ownerUid == otherUid }?.photoData
    val headerTitle = if (isGroupConversation) {
        conversation.groupName?.takeIf { it.isNotBlank() } ?: "Group Chat"
    } else {
        conversation.participantNames[otherUid] ?: "Member"
    }
    val headerSubtitle = if (isGroupConversation) {
        "${conversation.participantUids.size} members • Group chat"
    } else {
        "Private conversation"
    }
    val headerInitials = if (isGroupConversation) {
        headerTitle.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "GC" }
    } else {
        conversation.participantInitials[otherUid] ?: "EM"
    }
    val headerPhoto = if (isGroupConversation) {
        conversation.groupPhotoData?.takeIf { it.isNotBlank() }
            ?: conversation.createdByUid?.let { conversation.participantPhotos[it]?.takeIf { photo -> photo.isNotBlank() } }
    } else {
        otherMemberPhoto?.takeIf { it.isNotBlank() } ?: conversation.participantPhotos[otherUid]?.takeIf { it.isNotBlank() }
    }
    val messages by observeMessages(conversation.id).collectAsStateWithLifecycle(initialValue = emptyList())
    var draft by remember { mutableStateOf("") }
    var showEditGroup by remember { mutableStateOf(false) }
    var showAddMembers by remember { mutableStateOf(false) }
    var showManageMembers by remember { mutableStateOf(false) }
    var memberPendingRemoval by remember { mutableStateOf<DirectoryMember?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(conversation.id, messages.size) {
        onMarkRead(conversation)
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
    ) {
        EmpyrTopBar(
            title = headerTitle,
            subtitle = headerSubtitle,
            onBack = handleBack,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MemberAvatarBadge(
                        initials = headerInitials,
                        size = 36.dp,
                        highlightGold = isGroupConversation,
                        photoData = headerPhoto,
                        modifier = if (!isGroupConversation && otherUid.isNotBlank()) {
                            Modifier.clickable { onOpenMemberProfile(otherUid) }
                        } else Modifier
                    )
                    if (isGroupConversation) {
                        IconButton(
                            onClick = { showEditGroup = true },
                            modifier = Modifier.testTag("chat_edit_group_btn")
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit group name and photo",
                                tint = if (dark) EmpyrGoldBright else cs.primary
                            )
                        }
                    }
                }
            }
        )

        if (isGroupConversation && canManageGroupMembers) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surface)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { showAddMembers = true },
                    modifier = Modifier.weight(1f).testTag("chat_add_members_action")
                ) {
                    Icon(Icons.Default.GroupAdd, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add members")
                }
                TextButton(
                    onClick = { showManageMembers = true },
                    modifier = Modifier.weight(1f).testTag("chat_remove_members_action")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Remove members")
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize()) {
                    EmpyrEmptyState(
                        icon = Icons.Default.Chat,
                        title = "Start the Conversation",
                        description = if (isGroupConversation) {
                            "Send the first message to $headerTitle."
                        } else {
                            "Send a private message to $headerTitle."
                        }
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages.size, key = { index -> messages[index].id }) { index ->
                        val msg = messages[index]
                        val mine = msg.senderUid == currentUserId
                        val sentDate = msg.createdAt?.toDate()
                        val previousDate = messages.getOrNull(index - 1)?.createdAt?.toDate()
                        val dateKey = sentDate?.let { SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(it) }
                        val previousDateKey = previousDate?.let { SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(it) }
                        val showDateSeparator = sentDate != null && dateKey != previousDateKey
                        val timeStr = sentDate?.let {
                            SimpleDateFormat("h:mm a", Locale.getDefault()).format(it)
                        }.orEmpty()

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (showDateSeparator) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(sentDate!!),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                            ) {
                                if (!mine) {
                                    MemberAvatarBadge(
                                        initials = conversation.participantInitials[msg.senderUid] ?: "EM",
                                        size = 30.dp,
                                        photoData = directoryMembers.firstOrNull { it.ownerUid == msg.senderUid }?.photoData?.takeIf { it.isNotBlank() }
                                            ?: conversation.participantPhotos[msg.senderUid]?.takeIf { it.isNotBlank() },
                                        modifier = Modifier.clickable { onOpenMemberProfile(msg.senderUid) }
                                    )
                                    Spacer(Modifier.width(7.dp))
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (mine) EmpyrGold else cs.surfaceVariant
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                        Text(
                                            text = msg.body,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                            color = if (mine) EmpyrObsidian else cs.onSurface
                                        )
                                    }
                                }
                            }
                            if (timeStr.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                                ) {
                                    if (!mine) Spacer(Modifier.width(37.dp))
                                    Text(
                                        text = timeStr,
                                        modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddMembers && isGroupConversation) {
            var memberQuery by remember { mutableStateOf("") }
            var selectedUids by remember { mutableStateOf(setOf<String>()) }
            val existingUids = conversation.participantUids.toSet()
            val candidates = directoryMembers.filter { member ->
                member.ownerUid.isNotBlank() &&
                    member.ownerUid !in existingUids &&
                    member.ownerUid != currentUserId &&
                    (member.status == "ACTIVE" || member.status == "HONORARY") &&
                    (memberQuery.isBlank() || member.publicScreenName.contains(memberQuery, ignoreCase = true))
            }
            AlertDialog(
                onDismissRequest = { showAddMembers = false },
                containerColor = cs.surface,
                title = { Text("Add Members", color = cs.onSurface) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Choose approved members who are not in this group yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = memberQuery,
                            onValueChange = { memberQuery = it },
                            placeholder = { Text("Search members") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (candidates.isEmpty()) {
                            Text(
                                if (memberQuery.isBlank()) "Everyone eligible is already in this group."
                                else "No matching approved members found.",
                                color = cs.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                candidates.take(30).forEach { member ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            selectedUids = if (member.ownerUid in selectedUids) {
                                                selectedUids - member.ownerUid
                                            } else {
                                                selectedUids + member.ownerUid
                                            }
                                        }.padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = member.ownerUid in selectedUids,
                                            onCheckedChange = { checked ->
                                                selectedUids = if (checked) selectedUids + member.ownerUid
                                                else selectedUids - member.ownerUid
                                            }
                                        )
                                        MemberAvatarBadge(
                                            initials = member.avatarInitials,
                                            size = 34.dp,
                                            photoData = member.photoData
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            member.publicScreenName,
                                            color = cs.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = selectedUids.isNotEmpty(),
                        onClick = {
                            val selected = directoryMembers.filter { it.ownerUid in selectedUids }
                            showAddMembers = false
                            onAddGroupMembers(conversation.id, selected)
                        }
                    ) {
                        Text("Add ${selectedUids.size} Member${if (selectedUids.size == 1) "" else "s"}")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddMembers = false }) { Text("Cancel") }
                }
            )
        }

        if (showManageMembers && isGroupConversation) {
            val currentMembers = conversation.participantUids
                .filter { it != currentUserId }
                .map { uid ->
                    directoryMembers.firstOrNull { it.ownerUid == uid }
                        ?: DirectoryMember(
                            ownerUid = uid,
                            fullName = conversation.participantNames[uid] ?: "Member",
                            empyrScreenName = conversation.participantNames[uid],
                            avatarInitials = conversation.participantInitials[uid] ?: "EM",
                            photoData = conversation.participantPhotos[uid]
                        )
                }
            AlertDialog(
                onDismissRequest = { showManageMembers = false },
                containerColor = cs.surface,
                title = { Text("Group Members", color = cs.onSurface) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Remove a member from this group. Their account and other conversations will remain unchanged.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        if (currentMembers.isEmpty()) {
                            Text("No other members in this group.", color = cs.onSurfaceVariant)
                        } else {
                            currentMembers.forEach { member ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatarBadge(
                                        initials = member.avatarInitials,
                                        size = 34.dp,
                                        photoData = member.photoData
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        member.publicScreenName,
                                        color = cs.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { memberPendingRemoval = member }) {
                                        Text("Remove")
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showManageMembers = false }) { Text("Done") }
                }
            )
        }

        memberPendingRemoval?.let { member ->
            AlertDialog(
                onDismissRequest = { memberPendingRemoval = null },
                containerColor = cs.surface,
                title = { Text("Remove group member?", color = cs.onSurface) },
                text = {
                    Text(
                        "Remove ${member.publicScreenName} from this group? Their account will not be deleted.",
                        color = cs.onSurfaceVariant
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        memberPendingRemoval = null
                        onRemoveGroupMember(conversation.id, member.ownerUid)
                    }) { Text("Remove") }
                },
                dismissButton = {
                    TextButton(onClick = { memberPendingRemoval = null }) { Text("Cancel") }
                }
            )
        }

        if (showEditGroup && isGroupConversation) {
            EditGroupChatDialog(
                conversation = conversation,
                onDismiss = { showEditGroup = false },
                onSave = { name, photoB64 ->
                    showEditGroup = false
                    onUpdateGroupDetails(conversation.id, name, photoB64)
                }
            )
        }

        if (!isLeaving) Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cs.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Type a message...") },
                modifier = Modifier.weight(1f).testTag("chat_message_input"),
                shape = RoundedCornerShape(12.dp),
                maxLines = 4
            )
            IconButton(
                onClick = {
                    val text = draft.trim()
                    if (text.isNotEmpty()) {
                        onSendMessage(conversation, text)
                        draft = ""
                    }
                },
                enabled = draft.isNotBlank(),
                modifier = Modifier.testTag("chat_send_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send message",
                    tint = if (draft.isNotBlank()) (if (dark) EmpyrGoldBright else cs.primary) else cs.onSurfaceVariant
                )
            }
        }
    }
}
