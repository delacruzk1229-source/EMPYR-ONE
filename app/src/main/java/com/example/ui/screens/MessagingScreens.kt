package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor
import androidx.emoji2.emojipicker.EmojiPickerView

import android.net.Uri
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.launch


@Composable
private fun ComposerOverlayVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn() + scaleIn(initialScale = 0.94f),
        exit = fadeOut() + scaleOut(targetScale = 0.96f)
    ) {
        content()
    }
}

private fun buildMentionAnnotatedText(body: String, mentionedNames: Map<String, String>): AnnotatedString {
    val ranges = mentionedNames.values.distinct().flatMap { name ->
        if (name.isBlank()) emptyList()
        else {
            val found = mutableListOf<IntRange>()
            var from = 0
            while (from < body.length) {
                val start = body.indexOf(name, from, ignoreCase = true)
                if (start < 0) break
                found += start until (start + name.length)
                from = start + name.length
            }
            found
        }
    }.sortedBy { it.first }
    return buildAnnotatedString {
        var cursor = 0
        for (range in ranges) {
            if (range.first < cursor || range.last >= body.length) continue
            append(body.substring(cursor, range.first))
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(body.substring(range.first, range.last + 1))
            }
            cursor = range.last + 1
        }
        append(body.substring(cursor))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagingInboxScreen(
    currentUserId: String,
    currentUserPhotoData: String? = null,
    conversationsState: UiState<List<Conversation>>,
    directoryMembers: List<DirectoryMember>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onStartChatWithMember: (DirectoryMember) -> Unit,
    onOpenSelfConversation: () -> Unit = {},
    onCreateGroupChat: (groupName: String, groupPhotoBase64: String?, members: List<DirectoryMember>) -> Unit = { _, _, _ -> },
    onOpenConversation: (Conversation) -> Unit,
    onOpenMemberProfile: (String) -> Unit = {},
    onDeleteForSelf: (Conversation) -> Unit,
    onArchive: (Conversation, Boolean) -> Unit = { _, _ -> },
    onPin: (Conversation, Boolean) -> Unit = { _, _ -> },
    onMarkRead: (Conversation) -> Unit = {},
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    canCreateGroup: Boolean = false
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    var showNewChat by remember { mutableStateOf(false) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var selectedConversationIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var pendingDeleteConversation by remember { mutableStateOf<Conversation?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    var conversationQuery by remember { mutableStateOf("") }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val selectionMode = selectedConversationIds.isNotEmpty()
    val visibleConversations = conversations.filter { conv ->
        val query = conversationQuery.trim()
        (currentUserId in conv.archivedFor) == showArchived && (query.isBlank() ||
            conv.groupName.orEmpty().contains(query, ignoreCase = true) ||
            conv.participantNames.values.any { it.contains(query, ignoreCase = true) } ||
            conv.lastMessage.contains(query, ignoreCase = true))
    }
    val selectedConversations = visibleConversations.filter { it.id in selectedConversationIds }
    val pinActionLabel = when {
        selectedConversations.isNotEmpty() && selectedConversations.all { currentUserId in it.pinnedFor } -> "Unpin"
        selectedConversations.any { currentUserId in it.pinnedFor } -> "Pin / Unpin"
        else -> "Pin"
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
                    if (canCreateGroup) {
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
                    IconButton(
                        onClick = onOpenSelfConversation,
                        modifier = Modifier.testTag("messages_self_chat_btn")
                    ) {
                        Icon(
                            Icons.Filled.StickyNote2,
                            contentDescription = "Open My Notes",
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
            OutlinedTextField(
                value = conversationQuery,
                onValueChange = { conversationQuery = it },
                placeholder = { Text("Search messages", fontSize = 14.sp, maxLines = 1) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(54.dp),
                shape = RoundedCornerShape(12.dp)
            )
        }

        if (selectionMode) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedConversations.forEach(onMarkRead); selectedConversationIds = emptySet() }) { Icon(Icons.Default.DoneAll, contentDescription = null); Text("Read") }
                TextButton(onClick = { selectedConversations.forEach { onArchive(it, showArchived.not()) }; selectedConversationIds = emptySet() }) { Icon(Icons.Default.Archive, contentDescription = null); Text(if (showArchived) "Restore" else "Archive") }
                TextButton(onClick = { selectedConversations.forEach { onPin(it, currentUserId !in it.pinnedFor) }; selectedConversationIds = emptySet() }) { Icon(Icons.Default.PushPin, contentDescription = null); Text(pinActionLabel) }
                TextButton(onClick = { confirmBulkDelete = true }) { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = cs.error); Text("Delete", color = cs.error) }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            when (conversationsState) {
                is UiState.Loading -> EmpyrLoadingBox("Loading conversations...")
                is UiState.Error -> EmpyrErrorBanner(conversationsState.message, Modifier.padding(16.dp))
                is UiState.Success -> {
                    if (visibleConversations.isEmpty()) {
                        EmpyrEmptyState(
                            icon = Icons.Default.Chat,
                            title = when {
                                showArchived -> "No Archived Conversations"
                                conversations.isEmpty() -> "No Messages Yet"
                                else -> "No Matching Conversations"
                            },
                            description = when {
                                showArchived -> "Conversations you archive will appear here."
                                conversations.isEmpty() -> "Your conversations will appear here. Start a chat with an approved member."
                                else -> "Try another name or clear your search to see your conversations."
                            },
                            actionLabel = when {
                                showArchived -> "Go to Inbox"
                                conversations.isEmpty() -> "Start Chat"
                                else -> null
                            },
                            onAction = {
                                if (showArchived) {
                                    showArchived = false
                                    conversationQuery = ""
                                } else {
                                    showNewChat = true
                                }
                            }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(visibleConversations, key = { it.id }) { conv ->
                                // Use the conversation snapshot for inbox previews. Opening a full
                                // message stream for every inbox row needlessly downloads message history.
                                val otherUid = conv.participantUids.firstOrNull { it != currentUserId }.orEmpty()
                                val isGroupConversation = conv.isGroup || conv.id.startsWith("grp_")
                                val isSelfConversation = !isGroupConversation && conv.participantUids.distinct().size == 1 && currentUserId in conv.participantUids
                                val rawDisplayName = when {
                                    isGroupConversation -> conv.groupName ?: "Group Chat"
                                    isSelfConversation -> "My Notes"
                                    else -> conv.participantNames[otherUid]
                                        ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                        ?: directoryMembers.firstOrNull { it.ownerUid == otherUid }
                                            ?.publicScreenName?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                        ?: "Member"
                                }
                                val displayName = rawDisplayName.takeIf {
                                    it.isNotBlank() && !it.equals("null", ignoreCase = true)
                                } ?: if (isGroupConversation) "Group Chat" else "Member"
                                val initials = if (isGroupConversation) {
                                    displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                                        .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "GC" }
                                } else if (isSelfConversation) {
                                    "ME"
                                } else {
                                    conv.participantInitials[otherUid] ?: "EM"
                                }
                                val photoData = if (isGroupConversation) {
                                    conv.groupPhotoData?.takeIf { it.isNotBlank() }
                                        ?: conv.createdByUid?.let { conv.participantPhotos[it]?.takeIf { photo -> photo.isNotBlank() } }
                                } else if (isSelfConversation) {
                                    currentUserPhotoData?.takeIf { it.isNotBlank() }
                                        ?: conv.participantPhotos[currentUserId]?.takeIf { it.isNotBlank() }
                                } else {
                                    directoryMembers.firstOrNull { it.ownerUid == otherUid }?.photoData?.takeIf { it.isNotBlank() }
                                        ?: conv.participantPhotos[otherUid]?.takeIf { it.isNotBlank() }
                                }
                                val unread = conv.unreadCounts[currentUserId] ?: 0L
                                val selected = conv.id in selectedConversationIds
                                EmpyrSurfaceCard(featured = unread > 0, onClick = null, modifier = Modifier.combinedClickable(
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
                                                    color = cs.onSurface,
                                                    maxLines = 1,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                )
                                                val lastMessage = conv.lastMessage
                                                    .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                                    ?: ""
                                                val groupPhotoSuffix = lastMessage.substringAfterLast(": ", lastMessage)
                                                val isPhotoPreview = groupPhotoSuffix.equals("Photo", ignoreCase = true) ||
                                                    groupPhotoSuffix.equals("Photos", ignoreCase = true)
                                                val isMultiplePhotoPreview = groupPhotoSuffix.equals("Photos", ignoreCase = true)
                                                val previewText = when {
                                                    isPhotoPreview && !isGroupConversation ->
                                                        if (conv.lastSenderUid == currentUserId) "You sent a photo" else "You received a photo"
                                                    isPhotoPreview -> "Photo"
                                                    lastMessage.isNotBlank() -> lastMessage
                                                    else -> "No messages yet"
                                                }
                                                val groupPreview = if (isGroupConversation && lastMessage.isNotBlank()) {
                                                    val rawSenderName = conv.participantNames[conv.lastSenderUid].orEmpty()
                                                    val senderName = rawSenderName.takeIf {
                                                        it.isNotBlank() && !it.equals("null", ignoreCase = true)
                                                    } ?: directoryMembers.firstOrNull { it.ownerUid == conv.lastSenderUid }
                                                        ?.publicScreenName?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                                    ?: "Member"
                                                    if (isPhotoPreview) {
                                                        "$senderName sent ${if (isMultiplePhotoPreview) "photos" else "a photo"}"
                                                    } else if (previewText.startsWith("$senderName: ", ignoreCase = true)) previewText
                                                    else "$senderName: $previewText"
                                                } else previewText
                                                Text(
                                                    text = groupPreview,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                                    color = cs.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (selectionMode) Checkbox(checked = selected, onCheckedChange = { checked -> selectedConversationIds = if (checked) selectedConversationIds + conv.id else selectedConversationIds - conv.id })
                                            val messageTime = (conv.lastMessageAt ?: conv.updatedAt)?.toDate()?.let {
                                                SimpleDateFormat("h:mm a", Locale.getDefault()).format(it)
                                            }.orEmpty()
                                            if (messageTime.isNotBlank()) {
                                                Text(messageTime, style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onSurfaceVariant, maxLines = 1)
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



    pendingDeleteConversation?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteConversation = null },
            containerColor = cs.surface,
            title = { Text("Delete conversation?", color = cs.onSurface) },
            text = { Text("This removes the conversation from your inbox. Other participants may retain their message history.", color = cs.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteForSelf(target)
                    pendingDeleteConversation = null
                }) { Text("Delete", color = cs.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteConversation = null }) { Text("Cancel") }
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
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = if (dark) EmpyrGoldBright else cs.primary, modifier = Modifier.size(19.dp))
                    Text("Message an Approved Member", color = cs.onSurface, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp), maxLines = 1, softWrap = false)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = memberQuery,
                        onValueChange = { memberQuery = it },
                        placeholder = {
                            Text(
                                "Search by Empyr Name",
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        shape = RoundedCornerShape(9.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = cs.surface,
                            unfocusedContainerColor = cs.surface,
                            focusedBorderColor = EmpyrGold,
                            unfocusedBorderColor = cs.outlineVariant,
                            focusedTextColor = cs.onSurface,
                            unfocusedTextColor = cs.onSurface,
                            cursorColor = EmpyrGoldBright
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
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
    currentUserPhotoData: String? = null,
    directoryMembers: List<DirectoryMember> = emptyList(),
    observeMessages: (String) -> Flow<List<ChatMessage>>,
    observeMessagesLoaded: (String) -> Flow<Boolean>,
    observeMessageLoadError: (String) -> Flow<String?> = { flowOf(null) },
    observeConversation: (String) -> Flow<Conversation?>,
    onMarkRead: (Conversation) -> Unit,
    onSendContent: (Conversation, String, List<String>, ChatMessage?, Map<String, String>) -> Unit,
    onLoadOlderMessages: suspend (String, String) -> List<ChatMessage> = { _, _ -> emptyList() },
    onEditMessage: (Conversation, ChatMessage, String) -> Unit = { _, _, _ -> },
    onDeleteMessage: (Conversation, ChatMessage) -> Unit = { _, _ -> },
    onToggleReaction: (Conversation, ChatMessage, String) -> Unit = { _, _, _ -> },
    onTogglePin: (Conversation, ChatMessage) -> Unit = { _, _ -> },
    isDeletingMessage: Flow<Boolean> = flowOf(false),
    isAddingGroupMembers: Flow<Set<String>> = flowOf(emptySet()),
    onUpdateGroupDetails: (convId: String, groupName: String, groupPhotoBase64: String?) -> Unit = { _, _, _ -> },
    onAddGroupMembers: (convId: String, members: List<DirectoryMember>) -> Unit = { _, _ -> },
    onRemoveGroupMember: (convId: String, memberUid: String) -> Unit = { _, _ -> },
    onRemoveGroupMembers: (convId: String, memberUids: List<String>) -> Unit = { id, uids -> uids.forEach { onRemoveGroupMember(id, it) } },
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
    val isGroupConversation = conversation.isGroup || conversation.id.startsWith("grp_")
    val liveReceiptConversation by observeConversation(conversation.id)
        .collectAsStateWithLifecycle(initialValue = null)
    val receiptConversation = liveReceiptConversation ?: conversation
    val otherUid = receiptConversation.participantUids.firstOrNull { it != currentUserId }.orEmpty()
    val isCurrentConversationMember = !isGroupConversation || currentUserId in receiptConversation.participantUids
    val canManageThisGroup = isCurrentConversationMember &&
        (canManageGroupMembers || currentUserId == receiptConversation.createdByUid)
    val isSelfConversation = !isGroupConversation && receiptConversation.participantUids.distinct().size == 1 && currentUserId in receiptConversation.participantUids
    val otherMemberPhoto = directoryMembers.firstOrNull { it.ownerUid == otherUid }?.photoData
    val rawHeaderTitle = when {
        isGroupConversation -> receiptConversation.groupName ?: "Group Chat"
        isSelfConversation -> "My Notes"
        else -> receiptConversation.participantNames[otherUid]
            ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            ?: directoryMembers.firstOrNull { it.ownerUid == otherUid }
                ?.publicScreenName?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            ?: "Member"
    }
    val headerTitle = rawHeaderTitle.takeIf {
        it.isNotBlank() && !it.equals("null", ignoreCase = true)
    } ?: if (isGroupConversation) "Group Chat" else "Member"
    val headerSubtitle = when {
        isGroupConversation -> "${receiptConversation.participantUids.size} members • Group chat"
        isSelfConversation -> "Your private space"
        else -> "Private conversation"
    }
    val headerInitials = if (isGroupConversation) {
        headerTitle.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "GC" }
    } else if (isSelfConversation) {
        "ME"
    } else {
        receiptConversation.participantInitials[otherUid] ?: "EM"
    }
    val headerPhoto = if (isGroupConversation) {
        receiptConversation.groupPhotoData?.takeIf { it.isNotBlank() }
            ?: receiptConversation.createdByUid?.let { receiptConversation.participantPhotos[it]?.takeIf { photo -> photo.isNotBlank() } }
    } else if (isSelfConversation) {
        currentUserPhotoData?.takeIf { it.isNotBlank() }
            ?: receiptConversation.participantPhotos[currentUserId]?.takeIf { it.isNotBlank() }
    } else {
        otherMemberPhoto?.takeIf { it.isNotBlank() } ?: receiptConversation.participantPhotos[otherUid]?.takeIf { it.isNotBlank() }
    }
    val messagesLoaded by observeMessagesLoaded(conversation.id)
        .collectAsStateWithLifecycle(initialValue = false)
    val messageLoadError by observeMessageLoadError(conversation.id)
        .collectAsStateWithLifecycle(initialValue = null)
    val messages by observeMessages(conversation.id)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val deletingInProgress by isDeletingMessage.collectAsStateWithLifecycle(initialValue = false)
    val addingMemberConversationIds by isAddingGroupMembers.collectAsStateWithLifecycle(initialValue = emptySet())
    val addingMembersInProgress = conversation.id in addingMemberConversationIds
    var draft by remember { mutableStateOf("") }
    var selectedMentions by remember(conversation.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    val activeMentionQuery = remember(draft) {
        val at = draft.lastIndexOf('@')
        if (at >= 0 && (at == 0 || draft[at - 1].isWhitespace())) {
            draft.substring(at + 1).takeIf { it.isNotEmpty() && it.none { ch -> ch.isWhitespace() } }
        } else null
    }
    val mentionSuggestions = remember(activeMentionQuery, directoryMembers, currentUserId) {
        activeMentionQuery?.let { query ->
            directoryMembers.asSequence()
                .filter { it.ownerUid.isNotBlank() && it.ownerUid != currentUserId && it.ownerUid in receiptConversation.participantUids }
                .filter { it.publicScreenName.startsWith(query, ignoreCase = true) }
                .sortedBy { it.publicScreenName.lowercase(Locale.getDefault()) }
                .take(6)
                .toList()
        }.orEmpty()
    }
    var pendingImagesBase64 by remember { mutableStateOf<List<String>>(emptyList()) }
    var reactingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var reactionPeopleMessage by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var showAllReactionEmoji by remember { mutableStateOf(false) }
    var optimisticReactionOverrides by remember(conversation.id) { mutableStateOf<Map<String, Map<String, String>>>(emptyMap()) }
    var replyingTo by remember { mutableStateOf<ChatMessage?>(null) }
    var viewingImageGroup by remember { mutableStateOf<List<String>>(emptyList()) }
    var viewingImageIndex by remember { mutableStateOf(0) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editMessageText by remember { mutableStateOf("") }
    var deletingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var loadingImage by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            loadingImage = true
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                val compressedImages = mutableListOf<String>()
                for (uri in uris) {
                    val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        compressImageUriToBase64(context, uri, maxDim = 900, maxBytes = 240_000)
                    }
                    result.onSuccess { (base64, _) -> compressedImages.add(base64) }
                }
                pendingImagesBase64 = (pendingImagesBase64 + compressedImages).take(10)
                loadingImage = false
            }
        }
    }
    var showEditGroup by remember { mutableStateOf(false) }
    var conversationMenuExpanded by remember { mutableStateOf(false) }
    var showAddMembers by remember { mutableStateOf(false) }
    LaunchedEffect(addingMembersInProgress) {
        if (!addingMembersInProgress && showAddMembers) showAddMembers = false
    }
    var showManageMembers by remember { mutableStateOf(false) }
    var selectedMemberRemovalUids by remember { mutableStateOf(setOf<String>()) }
    var confirmBulkMemberRemoval by remember { mutableStateOf(false) }
    LaunchedEffect(isCurrentConversationMember) {
        if (!isCurrentConversationMember) {
            reactingMessage = null
            reactionPeopleMessage = null
            showAllReactionEmoji = false
            replyingTo = null
            showEditGroup = false
            conversationMenuExpanded = false
            showAddMembers = false
            showManageMembers = false
            selectedMemberRemovalUids = emptySet()
            confirmBulkMemberRemoval = false
            editingMessage = null
            deletingMessage = null
        }
    }
    val listState = rememberLazyListState()
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    var revealedSeenMessageId by remember(conversation.id) { mutableStateOf<String?>(null) }
    var olderMessages by remember(conversation.id) { mutableStateOf<List<ChatMessage>>(emptyList()) }
    // Older-page messages are held separately from the live stream. Keep a local
    // tombstone too, otherwise a deleted item from olderMessages can reappear.
    var locallyDeletedMessageIds by remember(conversation.id) { mutableStateOf<Set<String>>(emptySet()) }
    var hasMoreOlderMessages by remember(conversation.id) { mutableStateOf(true) }
    var loadingOlderMessages by remember(conversation.id) { mutableStateOf(false) }
    var initialScrollDone by remember(conversation.id) { mutableStateOf(false) }
    var pendingReplyScrollTarget by remember(conversation.id) { mutableStateOf<String?>(null) }
    val messageScope = androidx.compose.runtime.rememberCoroutineScope()
    fun chooseMessageReaction(message: ChatMessage, emoji: String, removeIfSame: Boolean = false) {
        if (!isCurrentConversationMember || message.isSystemEvent) return
        val current = optimisticReactionOverrides[message.id] ?: message.reactions
        val next = current.toMutableMap()
        if (next[currentUserId] == emoji) next.remove(currentUserId) else next[currentUserId] = emoji
        optimisticReactionOverrides = optimisticReactionOverrides + (message.id to next)
        onToggleReaction(conversation, message, emoji)
        reactingMessage = null
    }
    LaunchedEffect(messages) {
        val syncedIds = optimisticReactionOverrides.keys.filter { messageId ->
            messages.firstOrNull { it.id == messageId }?.reactions == optimisticReactionOverrides[messageId]
        }.toSet()
        if (syncedIds.isNotEmpty()) optimisticReactionOverrides = optimisticReactionOverrides - syncedIds
    }
    val allMessages = remember(messages, olderMessages, locallyDeletedMessageIds) {
        (olderMessages + messages)
            .filterNot { it.id in locallyDeletedMessageIds }
            .distinctBy { it.id }
            .sortedBy { it.createdAt?.toDate()?.time ?: Long.MIN_VALUE }
    }

    var pinExpiryTick by remember(conversation.id) { mutableStateOf(System.currentTimeMillis()) }
    val activePinnedMessages = remember(allMessages, pinExpiryTick) {
        allMessages.filter { message ->
            val pinnedAtMillis = message.pinnedAt?.toDate()?.time
            message.isPinned && pinnedAtMillis != null &&
                pinExpiryTick - pinnedAtMillis < 24L * 60L * 60L * 1000L &&
                pinExpiryTick >= pinnedAtMillis
        }.sortedByDescending { it.pinnedAt?.toDate()?.time ?: 0L }
    }
    val latestPinnedMessage = activePinnedMessages.firstOrNull()
    LaunchedEffect(allMessages, pinExpiryTick) {
        val nextExpiry = activePinnedMessages.minOfOrNull {
            (it.pinnedAt?.toDate()?.time ?: pinExpiryTick) + 24L * 60L * 60L * 1000L
        } ?: return@LaunchedEffect
        val waitMillis = (nextExpiry - System.currentTimeMillis()).coerceAtLeast(1L)
        kotlinx.coroutines.delay(waitMillis)
        pinExpiryTick = System.currentTimeMillis()
    }
    val visibleMessages = remember(allMessages) {
        val firstVisibleImageByGroup = allMessages
            .filter { !it.imageGroupId.isNullOrBlank() && !it.imageBase64.isNullOrBlank() }
            .groupBy { it.imageGroupId }
            .mapValues { (_, group) -> group.first().id }
        val seenImageGroups = mutableSetOf<String>()
        allMessages.filter { message ->
            val groupId = message.imageGroupId
            if (groupId.isNullOrBlank()) true
            else if (firstVisibleImageByGroup[groupId] == message.id) seenImageGroups.add(groupId)
            else false
        }
    }
    val readerReadAtMillis = remember(receiptConversation.readAtByUid) {
        receiptConversation.readAtByUid.mapNotNull { (readerUid, rawTime) ->
            runCatching { readerUid to java.time.Instant.parse(rawTime).toEpochMilli() }.getOrNull()
        }.toMap()
    }
    val latestSeenOutgoingMessageId = remember(allMessages, readerReadAtMillis, currentUserId, receiptConversation.participantUids) {
        allMessages.lastOrNull { candidate ->
            val sentAt = candidate.createdAt?.toDate()?.time
            candidate.senderUid == currentUserId && sentAt != null &&
                candidate.participantUids.any { readerUid ->
                    readerUid != currentUserId &&
                        (readerReadAtMillis[readerUid] ?: Long.MIN_VALUE) >= sentAt
                }
        }?.id
    }
    val messageListOffset = 1 + if (isSelfConversation) 1 else 0
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)

    LaunchedEffect(imeBottom, messages.lastOrNull()?.id) {
        if (imeBottom > 0 && visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex + messageListOffset)
        }
    }

    LaunchedEffect(conversation.id, messagesLoaded, messages.lastOrNull()?.id) {
        if (messagesLoaded) onMarkRead(receiptConversation)
    }

    LaunchedEffect(conversation.id, messagesLoaded, visibleMessages.lastOrNull()?.id) {
        if (messagesLoaded && visibleMessages.isNotEmpty()) {
            val lastItemIndex = visibleMessages.lastIndex + messageListOffset
            if (!initialScrollDone) {
                // Position the first frame at the latest message without showing a scroll from history.
                androidx.compose.runtime.withFrameNanos { }
                listState.scrollToItem(lastItemIndex)
                initialScrollDone = true
            } else {
                val lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                val latestMessageWasSentByMe = messages.lastOrNull()?.senderUid == currentUserId
                val shouldFollowLatest = lastVisibleIndex >= lastItemIndex - 1 || latestMessageWasSentByMe
                if (shouldFollowLatest) listState.animateScrollToItem(lastItemIndex)
            }
        }
    }

    LaunchedEffect(
        pendingReplyScrollTarget, messagesLoaded, visibleMessages.size,
        hasMoreOlderMessages
    ) {
        val targetId = pendingReplyScrollTarget ?: return@LaunchedEffect
        if (!messagesLoaded || loadingOlderMessages) return@LaunchedEffect
        val targetIndex = visibleMessages.indexOfFirst { it.id == targetId }
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex + messageListOffset)
            highlightedMessageId = targetId
            kotlinx.coroutines.delay(1400)
            highlightedMessageId = null
            pendingReplyScrollTarget = null
        } else if (hasMoreOlderMessages) {
            val oldest = allMessages.firstOrNull()?.createdAt?.toDate()?.toInstant()?.toString()
            if (oldest == null) {
                hasMoreOlderMessages = false
            } else {
                loadingOlderMessages = true
                try {
                    val older = onLoadOlderMessages(conversation.id, oldest)
                    val existingIds = allMessages.mapTo(mutableSetOf()) { it.id }
                    val newOlder = older.filterNot { it.id in existingIds }
                    if (newOlder.isNotEmpty()) {
                        olderMessages = newOlder + olderMessages
                    } else {
                        hasMoreOlderMessages = false
                    }
                    if (older.size < 100) hasMoreOlderMessages = false
                } catch (_: Exception) {
                    hasMoreOlderMessages = false
                } finally {
                    loadingOlderMessages = false
                }
            }
        } else {
            pendingReplyScrollTarget = null
        }
    }

    LaunchedEffect(conversation.id, visibleMessages.size) {
        androidx.compose.runtime.snapshotFlow {
            val lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val lastItemIndex = visibleMessages.lastIndex + messageListOffset
            visibleMessages.isNotEmpty() && lastVisibleIndex >= lastItemIndex
        }.distinctUntilChanged().collect { atBottom ->
            if (atBottom) onMarkRead(receiptConversation)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .pointerInput(reactingMessage?.id, showAllReactionEmoji) {
                detectTapGestures {
                    if (!showAllReactionEmoji && reactingMessage != null) reactingMessage = null
                }
            }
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
                    if (isGroupConversation &&
                        canManageThisGroup
                    ) {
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
                    Box {
                        IconButton(
                            onClick = { conversationMenuExpanded = true },
                            modifier = Modifier.testTag("chat_conversation_menu_btn")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Conversation options",
                                tint = if (dark) EmpyrGoldBright else cs.onSurfaceVariant)
                        }
                        DropdownMenu(expanded = conversationMenuExpanded,
                            onDismissRequest = { conversationMenuExpanded = false }) {
                            if (isGroupConversation) {
                                if (canManageThisGroup) {
                                    DropdownMenuItem(text = { Text("Edit group") }, onClick = {
                                        conversationMenuExpanded = false; showEditGroup = true
                                    })
                                }
                                if (canManageThisGroup) {
                                    DropdownMenuItem(text = { Text("Add members") }, onClick = {
                                        conversationMenuExpanded = false; showAddMembers = true
                                    })
                                    DropdownMenuItem(text = { Text("Manage members") }, onClick = {
                                        conversationMenuExpanded = false; showManageMembers = true
                                    })
                                }
                            } else if (otherUid.isNotBlank()) {
                                DropdownMenuItem(text = { Text("View profile") }, onClick = {
                                    conversationMenuExpanded = false; onOpenMemberProfile(otherUid)
                                })
                            }
                        }
                    }
                }
            }
        )

        latestPinnedMessage?.let { pinned ->
            val pinnedByName = if (pinned.pinnedByUid == currentUserId) {
                "You"
            } else {
                pinned.pinnedByUid?.let { receiptConversation.participantNames[it] }.orEmpty().ifBlank { "A member" }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surface)
                    .clickable { pendingReplyScrollTarget = pinned.id }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Default.PushPin,
                    contentDescription = "Pinned message",
                    tint = if (dark) EmpyrGoldBright else cs.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("Pinned message", style = MaterialTheme.typography.labelMedium, color = if (dark) EmpyrGoldBright else cs.primary)
                    Text("$pinnedByName pinned a message", style = MaterialTheme.typography.bodySmall, color = cs.onSurface, maxLines = 1)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = "Go to pinned message", tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }

        if (isGroupConversation && canManageThisGroup) {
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
                    onClick = { selectedMemberRemovalUids = emptySet(); showManageMembers = true },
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
            if (!messagesLoaded && visibleMessages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = if (dark) EmpyrGoldBright else cs.primary)
                }
            } else if (messageLoadError != null && visibleMessages.isEmpty()) {
                EmpyrErrorBanner(messageLoadError ?: "Messages couldn't be loaded. Pull to refresh to try again.", Modifier.padding(16.dp))
            } else if (visibleMessages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize()) {
                    EmpyrEmptyState(
                        icon = Icons.Default.Chat,
                        title = "Start the Conversation",
                        description = when {
                            isSelfConversation -> "This is your own space. Feel free to save notes, share photos, keep reminders, and send messages to yourself whenever you need a place to keep things."
                            isGroupConversation -> "Send the first message to $headerTitle."
                            else -> "Send a private message to $headerTitle."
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
                    item(key = "load-older-messages") {
                        if (hasMoreOlderMessages) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                TextButton(
                                    enabled = !loadingOlderMessages,
                                    onClick = {
                                        val oldest = allMessages.firstOrNull()?.createdAt?.toDate()?.toInstant()?.toString()
                                        if (oldest == null) {
                                            hasMoreOlderMessages = false
                                        } else {
                                            messageScope.launch {
                                                loadingOlderMessages = true
                                                try {
                                                    val older = onLoadOlderMessages(conversation.id, oldest)
                                                    val existingIds = allMessages.mapTo(mutableSetOf()) { it.id }
                                                    val newOlder = older.filterNot { it.id in existingIds }
                                                    if (newOlder.isNotEmpty()) {
                                                        olderMessages = newOlder + olderMessages
                                                        androidx.compose.runtime.withFrameNanos { }
                                                        listState.scrollToItem(newOlder.size + messageListOffset)
                                                    }
                                                    if (older.size < 100) hasMoreOlderMessages = false
                                                } catch (_: Exception) {
                                                    // Keep the control available so the user can retry.
                                                } finally {
                                                    loadingOlderMessages = false
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Text(if (loadingOlderMessages) "Loading earlier messages..." else "Load earlier messages")
                                }
                            }
                        } else {
                            Spacer(Modifier.height(1.dp))
                        }
                    }
                    if (isSelfConversation) {
                        item(key = "self-space-welcome") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = cs.surfaceVariant
                            ) {
                                Text(
                                    "This is your own space. Feel free to save notes, share photos, keep reminders, and send messages to yourself whenever you need a place to keep things.",
                                    modifier = Modifier.padding(14.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                    items(visibleMessages.size, key = { index -> visibleMessages[index].id }) { index ->
                        val msg = visibleMessages[index]
                        val imageGroup = remember(allMessages, msg.id) {
                            if (msg.imageGroupId.isNullOrBlank()) listOf(msg)
                            else allMessages.filter { it.imageGroupId == msg.imageGroupId }
                        }
                        val mine = msg.senderUid == currentUserId
                        val visibleReactions = optimisticReactionOverrides[msg.id] ?: msg.reactions
                        var swipeOffset by remember(msg.id) { mutableStateOf(0f) }
                        val animatedSwipeOffset by animateFloatAsState(targetValue = swipeOffset, label = "reply_swipe_${msg.id}")
                        val sentDate = msg.createdAt?.toDate()
                        val nextDate = visibleMessages.getOrNull(index + 1)?.createdAt?.toDate()
                        val dateKey = sentDate?.let { SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(it) }
                        val nextDateKey = nextDate?.let { SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(it) }
                        val showDateSeparator = sentDate != null && (index == 0 || dateKey != visibleMessages.getOrNull(index - 1)?.createdAt?.toDate()?.let { SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(it) })
                        val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
                        val timeStr = sentDate?.let { timeFormat.format(it) }.orEmpty()
                        val nextTimeStr = nextDate?.let { timeFormat.format(it) }.orEmpty()
                        // Show one timestamp at the end of each consecutive same-minute message group.
                        val showTime = timeStr.isNotBlank() && (nextTimeStr != timeStr || nextDateKey != dateKey)
                        val seenReaderUids = if (mine && sentDate != null && !msg.isSending) {
                            msg.participantUids.filter { readerUid ->
                                readerUid != currentUserId &&
                                    (readerReadAtMillis[readerUid] ?: Long.MIN_VALUE) >= sentDate.time
                            }
                        } else emptyList()
                        val showSeenReceipt = seenReaderUids.isNotEmpty() &&
                            (msg.id == latestSeenOutgoingMessageId || revealedSeenMessageId == msg.id)
                        val revealSeenOnTap = {
                            if (seenReaderUids.isNotEmpty() && msg.id != latestSeenOutgoingMessageId) {
                                revealedSeenMessageId = if (revealedSeenMessageId == msg.id) null else msg.id
                            }
                        }

                        if (msg.isSystemEvent) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (showDateSeparator) {
                                    Text(
                                        text = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(sentDate!!),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = cs.surfaceVariant,
                                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = msg.body,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (dark) EmpyrGoldBright else cs.primary
                                    )
                                }
                                if (timeStr.isNotBlank()) {
                                    Text(
                                        text = timeStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth()
                                    .graphicsLayer { translationX = animatedSwipeOffset }
                                .pointerInput(msg.id, mine) {
                                    var dragDistance = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = { dragDistance = 0f; swipeOffset = 0f },
                                        onHorizontalDrag = { change, amount ->
                                            if (!mine && amount > 0f) {
                                                dragDistance = (dragDistance + amount).coerceAtLeast(0f)
                                                swipeOffset = dragDistance.coerceAtMost(104f)
                                                change.consume()
                                            }
                                        },
                                        onDragEnd = {
                                            if (!mine && dragDistance > 72f) replyingTo = msg
                                            swipeOffset = 0f
                                        },
                                        onDragCancel = { swipeOffset = 0f }
                                    )
                                }
                                .background(
                                    when {
                                        highlightedMessageId == msg.id -> cs.tertiaryContainer.copy(alpha = 0.35f)
                                        swipeOffset > 54f -> EmpyrGold.copy(alpha = 0.12f)
                                        else -> Color.Transparent
                                    },
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(3.dp),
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
                                Column(
                                    modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    horizontalAlignment = if (mine) Alignment.End else Alignment.Start
                                ) {
                                    if (msg.isPinned) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.PushPin,
                                                contentDescription = "Pinned message",
                                                modifier = Modifier.size(12.dp),
                                                tint = if (dark) EmpyrGoldBright else cs.primary
                                            )
                                            Text(
                                                "Pinned",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant
                                            )
                                        }
                                    }
                                    val displayImages = imageGroup.filter { !it.imageBase64.isNullOrBlank() }
                                    if (displayImages.isNotEmpty()) {
                                        displayImages.chunked(2).forEachIndexed { rowIndex, rowImages ->
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                rowImages.forEach { imageMessage ->
                                                    val encoded = imageMessage.imageBase64.orEmpty()
                                                    val bitmap = remember(imageMessage.id, encoded) {
                                                        runCatching {
                                                            val bytes = Base64.decode(encoded, Base64.DEFAULT)
                                                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                                        }.getOrNull()
                                                    }
                                                    if (bitmap != null) {
                                                        Image(
                                                            bitmap = bitmap,
                                                            contentDescription = "Open attached image",
                                                            modifier = Modifier
                                                                .then(if (rowImages.size == 1) Modifier.fillMaxWidth() else Modifier.weight(1f))
                                                                .aspectRatio(1f)
                                                                .combinedClickable(
                                                                    onClick = {
                                                                        viewingImageGroup = imageGroup.mapNotNull { it.imageBase64 }
                                                                        viewingImageIndex = imageGroup.indexOfFirst { it.id == imageMessage.id }.coerceAtLeast(0)
                                                                    },
                                                                    onLongClick = { if (isCurrentConversationMember && !imageMessage.isSystemEvent) { reactingMessage = imageMessage; showAllReactionEmoji = false } }
                                                                ),
                                                            contentScale = ContentScale.Crop
                                                        )
                                                    }
                                                }

                                            }
                                        }
                                    }
                                    if (msg.body.isNotBlank() && msg.body != "Photo") {
                                        Surface(
                                            modifier = Modifier
                                                .combinedClickable(
                                                    onClick = { revealSeenOnTap() },
                                                    onLongClick = { if (isCurrentConversationMember && !msg.isSystemEvent) { reactingMessage = msg; showAllReactionEmoji = false } }
                                                )
                                                ,
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (mine) EmpyrGold else cs.surface,
                                            border = BorderStroke(1.dp, if (mine) EmpyrGoldBright.copy(alpha = 0.72f) else cs.outlineVariant.copy(alpha = 0.72f)),
                                            shadowElevation = if (mine) 2.dp else 1.dp
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                if (!msg.replyToMessageId.isNullOrBlank() && !msg.replyToMessageId.equals("null", ignoreCase = true)) {
                                                    val quotedMine = msg.replyToSenderUid == currentUserId
                                                    Surface(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                            val targetIndex = visibleMessages.indexOfFirst { it.id == msg.replyToMessageId }
                                                            if (targetIndex >= 0) {
                                                                messageScope.launch {
                                                                    listState.animateScrollToItem(targetIndex + messageListOffset)
                                                                    highlightedMessageId = msg.replyToMessageId
                                                                    kotlinx.coroutines.delay(1200)
                                                                    highlightedMessageId = null
                                                                }
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = if (quotedMine) EmpyrGold else cs.surfaceVariant
                                                    ) {
                                                        Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                                            Text(
                                                                "Replying to " + (
                                                                    msg.replyToSenderScreenName
                                                                        ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                                                        ?: directoryMembers.firstOrNull { it.ownerUid == msg.replyToSenderUid }
                                                                            ?.publicScreenName?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                                                        ?: "Member"
                                                                ),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (quotedMine) EmpyrObsidian.copy(alpha = 0.75f) else cs.onSurfaceVariant
                                                            )
                                                            Text(
                                                                msg.replyToBody.orEmpty(),
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = if (quotedMine) EmpyrObsidian else cs.onSurface,
                                                                maxLines = 2
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = remember(msg.id, msg.body, msg.mentionedNames) { buildMentionAnnotatedText(msg.body, msg.mentionedNames) },
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                                    color = if (mine) EmpyrObsidian else cs.onSurface
                                                )
                                            }
                                        }
                                    } else if (msg.imageBase64.isNullOrBlank()) {
                                        Surface(
                                            modifier = Modifier.combinedClickable(
                                                onClick = { revealSeenOnTap() },
                                                onLongClick = { if (isCurrentConversationMember && !msg.isSystemEvent) { reactingMessage = msg; showAllReactionEmoji = false } }
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (mine) EmpyrGold else cs.surface,
                                            border = BorderStroke(1.dp, if (mine) EmpyrGoldBright.copy(alpha = 0.72f) else cs.outlineVariant.copy(alpha = 0.72f)),
                                            shadowElevation = if (mine) 2.dp else 1.dp
                                        ) {
                                            Text(
                                                text = remember(msg.id, msg.body, msg.mentionedNames) { buildMentionAnnotatedText(msg.body, msg.mentionedNames) },
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                                color = if (mine) EmpyrObsidian else cs.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            if (visibleReactions.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!mine) Spacer(Modifier.width(37.dp))
                                    visibleReactions.entries.groupBy({ it.value }, { it.key }).forEach { (emoji, users) ->
                                        val reactedByMe = currentUserId in users
                                        Surface(
                                            modifier = Modifier.padding(end = 4.dp).combinedClickable(
                                                onClick = { chooseMessageReaction(msg, emoji) },
                                                onLongClick = { reactionPeopleMessage = emoji to users },
                                            ),
                                            shape = RoundedCornerShape(50),
                                            color = if (reactedByMe) EmpyrGold.copy(alpha = 0.22f) else cs.surfaceVariant,
                                            border = BorderStroke(1.dp, if (reactedByMe) EmpyrGoldBright else cs.outlineVariant)
                                        ) {
                                            Text(
                                                text = "$emoji  ${users.size}",
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                                                color = cs.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            if (showTime || msg.editedAt != null || msg.isSending || showSeenReceipt) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!mine) Spacer(Modifier.width(37.dp))
                                    if (msg.editedAt != null) {
                                        Text(
                                            text = "Edited",
                                            modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant
                                        )
                                    }
                                    if (showSeenReceipt && isGroupConversation) {
                                        Row(
                                            modifier = Modifier.weight(1f).wrapContentWidth(Alignment.End, unbounded = true),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            seenReaderUids.forEach { readerUid ->
                                                val readerPhoto = directoryMembers.firstOrNull { it.ownerUid == readerUid }
                                                    ?.photoData?.takeIf { it.isNotBlank() }
                                                    ?: receiptConversation.participantPhotos[readerUid]?.takeIf { it.isNotBlank() }
                                                val readerInitials = receiptConversation.participantInitials[readerUid]
                                                    ?: receiptConversation.participantNames[readerUid]?.trim()
                                                        ?.split(Regex("\\s+"))?.filter { it.isNotBlank() }
                                                        ?.take(2)?.joinToString("") { it.first().uppercase() }
                                                        ?: "EM"
                                                MemberAvatarBadge(
                                                    initials = readerInitials,
                                                    size = 20.dp,
                                                    photoData = readerPhoto,
                                                    modifier = Modifier.padding(start = 2.dp)
                                                )
                                            }
                                        }
                                    } else if (showSeenReceipt) {
                                        Text(
                                            text = "Seen",
                                            modifier = Modifier.padding(top = 1.dp, end = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant
                                        )
                                    }
                                    if (showTime || msg.isSending || showSeenReceipt) {
                                        Text(
                                            text = if (msg.isSending) "Sending" else timeStr,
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
            }
        }

        if (viewingImageGroup.isNotEmpty()) {
            val encodedImage = viewingImageGroup.getOrNull(viewingImageIndex).orEmpty()
            val fullImage = remember(encodedImage) {
                runCatching {
                    val bytes = Base64.decode(encodedImage, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
            Dialog(onDismissRequest = { viewingImageGroup = emptyList() }) {
                var zoomScale by remember(encodedImage) { mutableStateOf(1f) }
                var panX by remember(encodedImage) { mutableStateOf(0f) }
                var panY by remember(encodedImage) { mutableStateOf(0f) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 760.dp)
                        .background(Color.Transparent)
                        .pointerInput(viewingImageIndex, viewingImageGroup) {
                            var swipeDistanceX = 0f
                            var swipeTriggered = false
                            detectTransformGestures { _, panChange, zoomChange, _ ->
                                val nextScale = (zoomScale * zoomChange).coerceIn(1f, 5f)
                                zoomScale = nextScale
                                if (nextScale > 1f) {
                                    val maxPanX = size.width * (nextScale - 1f) / 2f
                                    val maxPanY = size.height * (nextScale - 1f) / 2f
                                    panX = (panX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                    panY = (panY + panChange.y).coerceIn(-maxPanY, maxPanY)
                                    swipeDistanceX = 0f
                                } else {
                                    panX = 0f
                                    panY = 0f
                                    if (kotlin.math.abs(zoomChange - 1f) < 0.015f) {
                                        swipeDistanceX += panChange.x
                                        if (!swipeTriggered && swipeDistanceX < -72f && viewingImageIndex < viewingImageGroup.lastIndex) {
                                            viewingImageIndex += 1
                                            swipeTriggered = true
                                        } else if (!swipeTriggered && swipeDistanceX > 72f && viewingImageIndex > 0) {
                                            viewingImageIndex -= 1
                                            swipeTriggered = true
                                        }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (fullImage != null) {
                        Image(
                            bitmap = fullImage,
                            contentDescription = "Full attached image",
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    translationX = panX
                                    translationY = panY
                                }
                                .clipToBounds(),
                            contentScale = ContentScale.Fit
                        )
                    }
                    Text(
                        text = "${viewingImageIndex + 1} / ${viewingImageGroup.size}  •  Pinch to zoom",
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (isCurrentConversationMember && showAllReactionEmoji) {
            val message = reactingMessage
            if (message != null) {
                Dialog(onDismissRequest = { showAllReactionEmoji = false; reactingMessage = null }) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = cs.surface,
                        tonalElevation = 6.dp
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Choose an emoji", style = MaterialTheme.typography.titleMedium, color = cs.onSurface, modifier = Modifier.weight(1f))
                                IconButton(onClick = { showAllReactionEmoji = false }) {
                                    Text("✕", color = cs.onSurfaceVariant)
                                }
                            }
                            AndroidView(
                                modifier = Modifier.fillMaxWidth().height(420.dp),
                                factory = { context ->
                                    EmojiPickerView(context).apply {
                                        emojiGridColumns = 8
                                        setOnEmojiPickedListener { item ->
                                            chooseMessageReaction(message, item.emoji)
                                            showAllReactionEmoji = false
                                        }
                                    }
                                },
                                update = { picker ->
                                    picker.setOnEmojiPickedListener { item ->
                                        chooseMessageReaction(message, item.emoji)
                                        showAllReactionEmoji = false
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
        editingMessage?.let { message ->
            AlertDialog(
                onDismissRequest = { editingMessage = null },
                containerColor = cs.surface,
                title = { Text("Edit message", color = cs.onSurface) },
                text = {
                    OutlinedTextField(
                        value = editMessageText,
                        onValueChange = { editMessageText = it.take(2000) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 5,
                        placeholder = { Text("Message") }
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = editMessageText.trim().isNotEmpty() && editMessageText.trim() != message.body,
                        onClick = {
                            onEditMessage(conversation, message, editMessageText)
                            editingMessage = null
                        }
                    ) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { editingMessage = null }) { Text("Cancel") } }
            )
        }
        deletingMessage?.let { message ->
            AlertDialog(
                onDismissRequest = { deletingMessage = null },
                containerColor = cs.surface,
                title = { Text("Delete this message?", color = cs.onSurface) },
                text = { Text("This permanently removes your message from the conversation for everyone.", color = cs.onSurfaceVariant) },
                confirmButton = {
                    TextButton(onClick = {
                        locallyDeletedMessageIds = locallyDeletedMessageIds + message.id
                        olderMessages = olderMessages.filterNot { it.id == message.id }
                        onDeleteMessage(conversation, message)
                        deletingMessage = null
                    }) { Text("Delete", color = cs.error) }
                },
                dismissButton = { TextButton(onClick = { deletingMessage = null }) { Text("Cancel") } }
            )
        }
        if (deletingInProgress) {
            AlertDialog(
                onDismissRequest = {},
                containerColor = cs.surface,
                title = { Text("Deleting a message", color = cs.onSurface) },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Please wait while your message is being deleted.", color = cs.onSurfaceVariant)
                    }
                },
                confirmButton = {}
            )
        }

        if (showAddMembers && isGroupConversation) {
            var memberQuery by remember { mutableStateOf("") }
            var selectedUids by remember { mutableStateOf(setOf<String>()) }
            val existingUids = receiptConversation.participantUids.toSet()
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
                        enabled = selectedUids.isNotEmpty() && !addingMembersInProgress,
                        onClick = {
                            val selected = directoryMembers.filter { it.ownerUid in selectedUids }
                            onAddGroupMembers(conversation.id, selected)
                        }
                    ) {
                        if (addingMembersInProgress) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text("Adding members...")
                            }
                        } else {
                            Text("Add ${selectedUids.size} Member${if (selectedUids.size == 1) "" else "s"}")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { if (!addingMembersInProgress) showAddMembers = false }, enabled = !addingMembersInProgress) { Text("Cancel") }
                }
            )
        }

        if (showManageMembers && isGroupConversation) {
            val currentMembers = receiptConversation.participantUids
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
                title = { Text("Remove Group Members", color = cs.onSurface) },
                text = {
                    Column(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Select one or more members to remove. Their accounts and other conversations will remain unchanged.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        if (currentMembers.isEmpty()) {
                            Text("No other members in this group.", color = cs.onSurfaceVariant)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${selectedMemberRemovalUids.size} selected", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    selectedMemberRemovalUids = if (selectedMemberRemovalUids.size == currentMembers.size) emptySet() else currentMembers.map { it.ownerUid }.toSet()
                                }) { Text(if (selectedMemberRemovalUids.size == currentMembers.size) "Clear all" else "Select all") }
                            }
                            currentMembers.forEach { member ->
                                val selected = member.ownerUid in selectedMemberRemovalUids
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        selectedMemberRemovalUids = if (selected) selectedMemberRemovalUids - member.ownerUid else selectedMemberRemovalUids + member.ownerUid
                                    },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = selected,
                                        onCheckedChange = { checked ->
                                            selectedMemberRemovalUids = if (checked) selectedMemberRemovalUids + member.ownerUid else selectedMemberRemovalUids - member.ownerUid
                                        }
                                    )
                                    MemberAvatarBadge(initials = member.avatarInitials, size = 34.dp, photoData = member.photoData)
                                    Spacer(Modifier.width(10.dp))
                                    Text(member.publicScreenName, color = cs.onSurface, modifier = Modifier.weight(1f), maxLines = 1)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = selectedMemberRemovalUids.isNotEmpty(), onClick = { confirmBulkMemberRemoval = true }) {
                        Text("Remove ${selectedMemberRemovalUids.size}")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showManageMembers = false; selectedMemberRemovalUids = emptySet() }) { Text("Done") }
                }
            )
        }

        if (confirmBulkMemberRemoval) {
            AlertDialog(
                onDismissRequest = { confirmBulkMemberRemoval = false },
                containerColor = cs.surface,
                title = { Text("Remove ${selectedMemberRemovalUids.size} members?", color = cs.onSurface) },
                text = {
                    Text("These members will be removed from this group only. Their EMPYR accounts and other conversations will remain unchanged.", color = cs.onSurfaceVariant)
                },
                confirmButton = {
                    TextButton(onClick = {
                        onRemoveGroupMembers(conversation.id, selectedMemberRemovalUids.toList())
                        selectedMemberRemovalUids = emptySet()
                        confirmBulkMemberRemoval = false
                        showManageMembers = false
                    }) { Text("Remove", color = cs.error) }
                },
                dismissButton = { TextButton(onClick = { confirmBulkMemberRemoval = false }) { Text("Cancel") } }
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

        if (!isLeaving && pendingImagesBase64.isNotEmpty()) {
            TextButton(onClick = { pendingImagesBase64 = emptyList() }, modifier = Modifier.fillMaxWidth()) {
                Text("Remove ${pendingImagesBase64.size} attached image${if (pendingImagesBase64.size == 1) "" else "s"}")
            }
        }
        if (!isLeaving && replyingTo != null) {
            val reply = replyingTo!!
            Row(Modifier.fillMaxWidth().background(cs.surfaceVariant).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val replySenderName = reply.senderScreenName
                        .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                        ?: directoryMembers.firstOrNull { it.ownerUid == reply.senderUid }
                            ?.publicScreenName?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                        ?: "Member"
                    Text("Replying to $replySenderName", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    Text(reply.body.ifBlank { "Photo" }, style = MaterialTheme.typography.bodySmall, maxLines = 1, color = cs.onSurfaceVariant)
                }
                TextButton(onClick = { replyingTo = null }) { Text("Cancel") }
            }
        }
        if (!isLeaving && isCurrentConversationMember && mentionSuggestions.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().background(cs.surfaceVariant).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                mentionSuggestions.forEach { member ->
                    TextButton(
                        onClick = {
                            val at = draft.lastIndexOf('@')
                            if (at >= 0) {
                                draft = draft.substring(0, at) + member.publicScreenName + " "
                                selectedMentions = selectedMentions + (member.ownerUid to member.publicScreenName)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            MemberAvatarBadge(
                                initials = member.avatarInitials,
                                size = 30.dp,
                                photoData = member.photoData
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(member.publicScreenName, color = cs.onSurface)
                        }
                    }
                }
            }
        }
        if (!isLeaving && isCurrentConversationMember) Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(cs.surface).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
            IconButton(onClick = { if (!loadingImage) imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !loadingImage) {
                Icon(Icons.Default.AddAPhoto, contentDescription = "Attach image", tint = if (dark) EmpyrGoldBright else cs.primary)
            }
            OutlinedTextField(
                value = draft,
                onValueChange = { next ->
                    draft = next
                    selectedMentions = selectedMentions.filterValues { name -> next.contains(name, ignoreCase = true) }
                },
                placeholder = { Text(if (loadingImage) "Preparing image..." else "Type a message...") },
                modifier = Modifier.weight(1f).testTag("chat_message_input"),
                shape = RoundedCornerShape(12.dp),
                maxLines = 4
            )
            IconButton(onClick = {
                val text = draft.trim()
                if (text.isNotEmpty() || pendingImagesBase64.isNotEmpty()) {
                    val mentions = selectedMentions.filterValues { name -> text.contains(name, ignoreCase = true) }
                    // Sending a reply should follow the newly sent message at the bottom.
                    // pendingReplyScrollTarget is reserved for tapping an existing reply preview.
                    onSendContent(conversation, text, pendingImagesBase64, replyingTo, mentions)
                    replyingTo = null
                    draft = ""
                    selectedMentions = emptyMap()
                    pendingImagesBase64 = emptyList()
                }
            }, enabled = draft.isNotBlank() || pendingImagesBase64.isNotEmpty(), modifier = Modifier.testTag("chat_send_btn")) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = if (draft.isNotBlank() || pendingImagesBase64.isNotEmpty()) (if (dark) EmpyrGoldBright else cs.primary) else cs.onSurfaceVariant)
            }
            }
            ComposerOverlayVisibility(
                visible = isCurrentConversationMember && reactingMessage != null && !showAllReactionEmoji,
                modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 10.dp).zIndex(3f)
            ) {
                val actionMessage = reactingMessage
                if (actionMessage != null) {
                    val ownsMessage = actionMessage.senderUid == currentUserId
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cs.surface,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.75f)),
                        shadowElevation = 12.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 5.dp)
                        ) {
                            // Row 1: reactions stay on one horizontal line, with the full picker at the end.
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf("❤️", "😂", "😮", "😢", "👍", "👎").forEach { emoji ->
                                    Box(
                                        modifier = Modifier.size(38.dp).clickable {
                                            chooseMessageReaction(actionMessage, emoji)
                                        },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(emoji, fontSize = 23.sp)
                                    }
                                }
                                Box(
                                    modifier = Modifier.size(38.dp).clickable { showAllReactionEmoji = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "More reactions", tint = cs.primary, modifier = Modifier.size(25.dp))
                                }
                            }
                            Box(
                                modifier = Modifier.fillMaxWidth().height(1.dp).background(cs.outlineVariant.copy(alpha = 0.7f))
                            )
                            // Row 2: all four actions remain visible and in one horizontal line.
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).heightIn(min = 58.dp).clickable { reactingMessage = null }.padding(vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                    Text("Cancel", style = MaterialTheme.typography.labelSmall, color = cs.onSurface, maxLines = 1, softWrap = false)
                                }
                                Box(Modifier.width(1.dp).height(34.dp).background(cs.outlineVariant.copy(alpha = 0.65f)))
                                Column(
                                    modifier = Modifier.weight(1f).heightIn(min = 58.dp)
                                        .clickable(enabled = ownsMessage && actionMessage.imageBase64.isNullOrBlank()) {
                                            editingMessage = actionMessage
                                            editMessageText = actionMessage.body
                                            reactingMessage = null
                                        }.padding(vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, tint = if (ownsMessage && actionMessage.imageBase64.isNullOrBlank()) cs.onSurfaceVariant else cs.onSurfaceVariant.copy(alpha = 0.35f), modifier = Modifier.size(19.dp))
                                    Text("Edit", style = MaterialTheme.typography.labelSmall, color = cs.onSurface, maxLines = 1, softWrap = false)
                                }
                                Box(Modifier.width(1.dp).height(34.dp).background(cs.outlineVariant.copy(alpha = 0.65f)))
                                Column(
                                    modifier = Modifier.weight(1f).heightIn(min = 58.dp).clickable {
                                        onTogglePin(conversation, actionMessage)
                                        reactingMessage = null
                                    }.padding(vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.PushPin, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                    Text(if (actionMessage.isPinned) "Unpin" else "Pin", style = MaterialTheme.typography.labelSmall, color = cs.onSurface, maxLines = 1, softWrap = false)
                                }
                                Box(Modifier.width(1.dp).height(34.dp).background(cs.outlineVariant.copy(alpha = 0.65f)))
                                Column(
                                    modifier = Modifier.weight(1f).heightIn(min = 58.dp)
                                        .clickable(enabled = ownsMessage) {
                                            deletingMessage = actionMessage
                                            reactingMessage = null
                                        }.padding(vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = if (ownsMessage) cs.error else cs.error.copy(alpha = 0.35f), modifier = Modifier.size(19.dp))
                                    Text("Delete", style = MaterialTheme.typography.labelSmall, color = cs.error, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }
        reactionPeopleMessage?.let { (emoji, userIds) ->
            ChatReactionPeopleDialog(
                emoji = emoji,
                userIds = userIds,
                directoryMembers = directoryMembers,
                conversation = conversation,
                onDismiss = { reactionPeopleMessage = null }
            )
        }
    }
}


@Composable
private fun ChatReactionPeopleDialog(
    emoji: String,
    userIds: List<String>,
    directoryMembers: List<DirectoryMember>,
    conversation: Conversation,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val people = userIds.distinct().map { uid -> uid to directoryMembers.firstOrNull { it.ownerUid == uid } }
        .sortedBy { (uid, member) ->
            (member?.publicScreenName ?: conversation.participantNames[uid] ?: "EMPYR Member").lowercase(Locale.getDefault())
        }
    Dialog(onDismissRequest = onDismiss) {
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = cs.surface, tonalElevation = 8.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("$emoji  Reactions", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                if (people.isEmpty()) Text("No reactions yet.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                people.forEach { (uid, member) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MemberAvatarBadge(
                            initials = member?.avatarInitials ?: conversation.participantInitials[uid] ?: "EM",
                            photoData = member?.photoData ?: conversation.participantPhotos[uid],
                            size = 38.dp
                        )
                        Text(
                            member?.publicScreenName?.takeIf { it.isNotBlank() }
                                ?: conversation.participantNames[uid]?.takeIf { it.isNotBlank() }
                                ?: "EMPYR Member",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface
                        )
                        Text(emoji, style = MaterialTheme.typography.titleMedium)
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Close") }
            }
        }
    }
}
