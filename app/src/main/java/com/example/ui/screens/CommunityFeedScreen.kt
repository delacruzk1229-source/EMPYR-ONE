package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.emoji2.emojipicker.EmojiPickerView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CommunityComment
import com.example.data.CommunityImage
import com.example.data.CommunityPost
import com.example.data.DirectoryMember
import com.example.data.OFFICIAL_STARSHIP_NAME
import com.example.data.UiState
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.OutlinedGoldButton
import com.example.ui.components.compressImageUriToBase64
import com.example.ui.components.decodeBase64ToBitmap
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.InterFontFamily
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityFeedScreen(
    postsState: UiState<List<CommunityPost>>,
    currentUserId: String,
    currentUserPhotoData: String? = null,
    directoryMembers: List<DirectoryMember> = emptyList(),
    isApprovedMember: Boolean,
    isAdmin: Boolean,
    isRefreshing: Boolean,
    showContinueToDashboard: Boolean = false,
    onContinueToDashboard: () -> Unit = {},
    onRefresh: () -> Unit,
    onLoadImage: suspend (String) -> CommunityImage?,
    onCreatePost: (caption: String, images: List<Pair<String, Float>>, onProgress: (Int) -> Unit, onDone: (Result<CommunityPost>) -> Unit) -> Unit,
    onToggleLike: (CommunityPost, (Result<Boolean>) -> Unit) -> Unit,
    onUpdateCaption: (String, String) -> Unit,
    onDeletePost: (String, (Result<Unit>) -> Unit) -> Unit,
    observeComments: (String) -> Flow<List<CommunityComment>>,
    onAddComment: (CommunityPost, String, (Result<CommunityComment>) -> Unit) -> Unit,
    onEditComment: (CommunityComment, String, (Result<Unit>) -> Unit) -> Unit,
    onDeleteComment: (CommunityComment, (Result<Unit>) -> Unit) -> Unit,
    onTogglePostReaction: (CommunityPost, String, (Result<Unit>) -> Unit) -> Unit,
    onToggleCommentReaction: (CommunityComment, String, (Result<Unit>) -> Unit) -> Unit,
    openPostId: String? = null,
    onOpenPostHandled: () -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var filter by remember { mutableStateOf("LATEST") }
    var draftImages by remember { mutableStateOf<List<Pair<String, Float>>>(emptyList()) }
    var showUploadDialog by remember { mutableStateOf(false) }
    var uploadCaption by remember { mutableStateOf("") }
    var shareThoughts by remember { mutableStateOf("") }
    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableStateOf(0) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    var pendingScrollToPostId by remember { mutableStateOf<String?>(null) }
    var deletePostTarget by remember { mutableStateOf<CommunityPost?>(null) }
    var isDeletingPost by remember { mutableStateOf(false) }
    var deletingPostId by remember { mutableStateOf<String?>(null) }
    var hiddenPostIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var deletePostError by remember { mutableStateOf<String?>(null) }
    var optimisticPosts by remember { mutableStateOf<List<CommunityPost>>(emptyList()) }
    var optimisticLikeStates by remember { mutableStateOf<Map<String, CommunityPost>>(emptyMap()) }
    var pendingLikeIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var optimisticCommentCounts by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var optimisticPostReactions by remember { mutableStateOf<Map<String, String?>>(emptyMap()) }
    var reactingTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var reactionPickerTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var reactionPickerComment by remember { mutableStateOf<CommunityComment?>(null) }
    var reactionPeople by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    val feedListState = rememberLazyListState()

    var editingPost by remember { mutableStateOf<CommunityPost?>(null) }
    var editCaption by remember { mutableStateOf("") }
    var commentPost by remember { mutableStateOf<CommunityPost?>(null) }
    var fullScreenBitmaps by remember { mutableStateOf<List<android.graphics.Bitmap>>(emptyList()) }
    var fullScreenImageIndex by remember { mutableStateOf(0) }

    val imageCache = remember { mutableStateMapOf<String, CommunityImage?>() }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            uploadError = null
            scope.launch {
                val compressed = mutableListOf<Pair<String, Float>>()
                for (uri in uris) {
                    compressImageUriToBase64(context, uri).fold(
                        onSuccess = { compressed.add(it) },
                        onFailure = { uploadError = it.message }
                    )
                }
                if (compressed.isNotEmpty()) {
                    draftImages = compressed
                    if (!showUploadDialog) uploadCaption = shareThoughts
                    showUploadDialog = true
                }
            }
        }
    }

    val serverPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val serverPostIds = remember(serverPosts) { serverPosts.mapTo(mutableSetOf()) { it.id } }
    LaunchedEffect(serverPostIds) {
        optimisticPosts = optimisticPosts.filterNot { it.id in serverPostIds }
    }
    // The repository already requests server posts in created_at.desc order.
    // Keep that authoritative order instead of sorting by client-parsed timestamps:
    // rows whose timestamp cannot be parsed would otherwise jump to the bottom
    // when the realtime refresh replaces the optimistic post.
    LaunchedEffect(serverPosts, optimisticCommentCounts) {
        val confirmedIds = optimisticLikeStates.filter { (postId, optimistic) ->
            val serverPost = serverPosts.firstOrNull { it.id == postId }
            serverPost != null &&
                serverPost.isLikedByCurrentUser == optimistic.isLikedByCurrentUser &&
                serverPost.likesCount == optimistic.likesCount
        }.keys
        if (confirmedIds.isNotEmpty()) {
            optimisticLikeStates = optimisticLikeStates - confirmedIds
        }
        val confirmedCommentIds = optimisticCommentCounts.filter { (postId, targetCount) ->
            serverPosts.firstOrNull { it.id == postId }?.commentsCount == targetCount
        }.keys
        if (confirmedCommentIds.isNotEmpty()) {
            optimisticCommentCounts = optimisticCommentCounts - confirmedCommentIds
        }
    }
    val allPosts = remember(serverPosts, optimisticPosts, serverPostIds, optimisticLikeStates, optimisticCommentCounts, optimisticPostReactions) {
        optimisticPosts.filterNot { it.id in serverPostIds } +
            serverPosts.map { post ->
                val likedPost = optimisticLikeStates[post.id] ?: post
                val ownReactionOverride = optimisticPostReactions[post.id]
                val mergedReactions = if (optimisticPostReactions.containsKey(post.id)) {
                    if (ownReactionOverride == null) likedPost.reactions - currentUserId else likedPost.reactions + (currentUserId to ownReactionOverride)
                } else likedPost.reactions
                val reactedPost = likedPost.copy(reactions = mergedReactions)
                val commentCount = optimisticCommentCounts[post.id]
                if (commentCount != null && commentCount != reactedPost.commentsCount) {
                    reactedPost.copy(commentsCount = commentCount.coerceAtLeast(0L))
                } else reactedPost
            }
    }
    val filteredPosts = remember(allPosts, filter, currentUserId, hiddenPostIds) {
        val visiblePosts = allPosts.filterNot { it.id in hiddenPostIds }
        when (filter) {
            "MOST_LIKED" -> visiblePosts.sortedByDescending { it.likesCount }
            "MINE" -> visiblePosts.filter { it.authorUid == currentUserId }
            else -> visiblePosts
        }
    }

    LaunchedEffect(openPostId) {
        if (!openPostId.isNullOrBlank()) filter = "LATEST"
    }

    LaunchedEffect(openPostId, filteredPosts) {
        val targetId = openPostId
        if (!targetId.isNullOrBlank()) {
            val targetIndex = filteredPosts.indexOfFirst { it.id == targetId }
            if (targetIndex >= 0) {
                feedListState.animateScrollToItem(targetIndex)
                onOpenPostHandled()
            }
        }
    }

    fun togglePostLike(post: CommunityPost) {
        if (post.id in pendingLikeIds) return
        val nextLiked = !post.isLikedByCurrentUser
        val nextCount = (post.likesCount + if (nextLiked) 1L else -1L).coerceAtLeast(0L)
        val optimistic = post.copy(
            isLikedByCurrentUser = nextLiked,
            likesCount = nextCount
        )
        optimisticLikeStates = optimisticLikeStates + (post.id to optimistic)
        pendingLikeIds = pendingLikeIds + post.id
        onToggleLike(post) { result ->
            pendingLikeIds = pendingLikeIds - post.id
            result.fold(
                onSuccess = { confirmedLiked ->
                    val confirmedCount = (post.likesCount +
                        if (confirmedLiked) 1L else -1L).coerceAtLeast(0L)
                    optimisticLikeStates = optimisticLikeStates + (
                        post.id to post.copy(
                            isLikedByCurrentUser = confirmedLiked,
                            likesCount = confirmedCount
                        )
                    )
                },
                onFailure = {
                    optimisticLikeStates = optimisticLikeStates - post.id
                }
            )
        }
    }

    // One tap copies another reaction or removes the user's own matching reaction.
    fun togglePostReaction(post: CommunityPost, emoji: String, removeIfSame: Boolean = false) {
        val before = optimisticPostReactions[post.id] ?: post.reactions[currentUserId]
        val next = if (before == emoji) null else emoji
        optimisticPostReactions = optimisticPostReactions + (post.id to next)
        onTogglePostReaction(post, emoji) { result ->
            if (result.isFailure) optimisticPostReactions = optimisticPostReactions - post.id
        }
    }

    fun publishPost(caption: String, images: List<Pair<String, Float>>, onSuccess: (CommunityPost) -> Unit) {
        isUploading = true
        uploadProgress = 1
        uploadError = null
        filter = "LATEST"
        onCreatePost(caption, images, { percent -> uploadProgress = percent.coerceIn(1, 100) }) { result ->
            result.fold(
                onSuccess = { post ->
                    uploadProgress = 100
                    images.forEachIndexed { index, (encoded, ratio) ->
                        post.imageIds.getOrNull(index)?.let { imageId ->
                            imageCache[imageId] = CommunityImage(
                                id = imageId,
                                ownerUid = post.authorUid,
                                imageBase64 = encoded,
                                aspectRatio = ratio.toDouble()
                            )
                        }
                    }
                    optimisticPosts = listOf(post) + optimisticPosts.filterNot { it.id == post.id }
                    pendingScrollToPostId = post.id
                    onSuccess(post)
                },
                onFailure = {
                    isUploading = false
                    uploadError = it.message ?: "Post failed."
                }
            )
        }
    }

    LaunchedEffect(filteredPosts.firstOrNull()?.id, pendingScrollToPostId) {
        val newPostId = pendingScrollToPostId
        if (newPostId != null && filteredPosts.firstOrNull()?.id == newPostId) {
            feedListState.animateScrollToItem(0)
            pendingScrollToPostId = null
            isUploading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .pointerInput(reactingTarget) {
                awaitPointerEventScope {
                    var downTime: Long? = null
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.pressed && !change.previousPressed) {
                            downTime = change.uptimeMillis
                        } else if (!change.pressed && change.previousPressed) {
                            val startedAt = downTime
                            if (startedAt != null &&
                                change.uptimeMillis - startedAt < viewConfiguration.longPressTimeoutMillis
                            ) {
                                reactingTarget = null
                            }
                            downTime = null
                        }
                    }
                }
            }
    ) {
        EmpyrTopBar(
            title = "Feeds",
            subtitle = "EMPYR INTERNATIONAL community feed",
            trailing = {
                if (isApprovedMember) {
                    IconButton(onClick = {
                        uploadCaption = shareThoughts
                        showUploadDialog = true
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = "Create a post", tint = empyrGoldTextColor())
                    }
                }
            }
        )

        if (showContinueToDashboard) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                MetallicGoldButton(
                    text = "Go to Home Dashboard",
                    onClick = onContinueToDashboard,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("LATEST" to "LATEST", "MOST_LIKED" to "MOST LIKED", "MINE" to "MY POST").forEach { (id, label) ->
                FilterChip(
                    modifier = Modifier.weight(1f),
                    selected = filter == id,
                    onClick = { filter = id },
                    label = {
                        Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp)
                        )
                    }
                )
            }
        }

        uploadError?.let { err ->
            EmpyrErrorBanner(err, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        if (isApprovedMember) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = shareThoughts,
                    onValueChange = { shareThoughts = it.take(2000) },
                    placeholder = { Text("Share your thoughts...", maxLines = 1) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                IconButton(onClick = {
                    uploadCaption = shareThoughts
                    showUploadDialog = true
                }) {
                    Icon(Icons.Default.PostAdd, contentDescription = "Create a feed post", tint = empyrGoldTextColor())
                }
                TextButton(
                    enabled = shareThoughts.isNotBlank() && !isUploading,
                    onClick = {
                        val caption = shareThoughts.trim()
                        publishPost(caption, emptyList()) { shareThoughts = "" }
                    }
                ) { Text("Post", color = empyrGoldTextColor()) }
            }
        }

        if (isUploading && !showUploadDialog) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(progress = uploadProgress / 100f, modifier = Modifier.fillMaxWidth(), color = empyrGoldTextColor())
                Text("$uploadProgress%", color = empyrGoldTextColor(), style = MaterialTheme.typography.labelSmall)
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            if (postsState is UiState.Error) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmpyrErrorBanner(postsState.message)
                }
            } else if (filteredPosts.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = empyrGoldTextColor(),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = when {
                            allPosts.isEmpty() -> "Be the first to share a moment with the EMPYR community!"
                            allPosts.any { it.imageIds.isNotEmpty() } ->
                                "Explore the moments shared by our members. Add yours to the feed!"
                            else ->
                                "See what’s happening in the EMPYR community. Share your moment, too!"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = InterFontFamily),
                        color = cs.onSurface,
                        textAlign = TextAlign.Center
                    )
                    if (isApprovedMember) {
                        Spacer(Modifier.height(18.dp))
                        OutlinedGoldButton(
                            text = "Upload Photo",
                            icon = Icons.Default.AddPhotoAlternate,
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )
                    } else {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Photo uploads are available once your membership is approved.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = feedListState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(filteredPosts, key = { it.id }) { post ->
                        CommunityPostCard(
                            post = post,
                            authorPhotoData = post.authorPhotoData ?: directoryMembers.firstOrNull { it.ownerUid == post.authorUid }?.photoData,
                            imageCache = imageCache,
                            onLoadImage = onLoadImage,
                            canManage = post.authorUid == currentUserId,
                            canInteract = isApprovedMember,
                            isLikePending = post.id in pendingLikeIds,
                            onLike = { togglePostReaction(post, "❤️") },
                             onRemoveReaction = { emoji -> togglePostReaction(post, emoji, removeIfSame = true) },
                            onComment = { commentPost = post },
                            currentUserId = currentUserId,
                            showQuickReactions = isApprovedMember && reactingTarget == ("post" to post.id),
                            onLongPressReaction = { if (isApprovedMember) reactingTarget = "post" to post.id },
                            onShowReactionPeople = { emoji, userIds -> reactionPeople = emoji to userIds },
                            onDismissQuickReactions = { if (reactingTarget == ("post" to post.id)) reactingTarget = null },
                            onReact = { emoji -> togglePostReaction(post, emoji); reactingTarget = null },
                            onOpenReactionPicker = { reactionPickerTarget = "post" to post.id },
                            onEdit = {
                                editingPost = post
                                editCaption = post.caption
                            },
                            onDelete = { deletePostTarget = post },
                            onOpenImage = { images, index -> fullScreenBitmaps = images; fullScreenImageIndex = index }
                        )
                    }
                }
            }
        }
    }

    if (showUploadDialog) {
        AlertDialog(
            onDismissRequest = { if (!isUploading) showUploadDialog = false },
            title = { Text("Share to EMPYR Community") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    uploadError?.let { EmpyrErrorBanner(it) }
                    Text(
                        text = "${draftImages.size} photo${if (draftImages.size > 1) "s" else ""} selected",
                        style = MaterialTheme.typography.labelMedium,
                        color = empyrGoldTextColor()
                    )
                    if (draftImages.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            draftImages.chunked(2).forEach { imageRow ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    imageRow.forEach { (encoded, _) ->
                                        val preview = remember(encoded) { decodeBase64ToBitmap(encoded) }
                                        if (preview != null) {
                                            Image(
                                                bitmap = preview.asImageBitmap(),
                                                contentDescription = "Selected community photo preview",
                                                contentScale = ContentScale.Fit,
                                                modifier = (if (imageRow.size == 1) Modifier.fillMaxWidth() else Modifier.weight(1f))
                                                    .aspectRatio(preview.width.toFloat() / preview.height.coerceAtLeast(1))
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                        }
                                    }
                                    if (imageRow.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                            if (draftImages.size > 1) {
                                Text(
                                    text = "${draftImages.size} photos • grouped together in your post",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = uploadCaption,
                        onValueChange = { uploadCaption = it },
                        label = { Text("Caption") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x26C69A2B))
                            .clickable(enabled = !isUploading) {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                            tint = empyrGoldTextColor()
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Add photos", color = empyrGoldTextColor(), style = MaterialTheme.typography.labelLarge)
                    }
                    if (isUploading) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(progress = uploadProgress / 100f, modifier = Modifier.fillMaxWidth(), color = empyrGoldTextColor())
                            Text("$uploadProgress% complete", style = MaterialTheme.typography.bodySmall, color = empyrGoldTextColor())
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isUploading,
                    onClick = {
                        publishPost(uploadCaption, draftImages) {
                            uploadCaption = ""
                            shareThoughts = ""
                            draftImages = emptyList()
                            showUploadDialog = false
                        }
                    }
                ) { Text("Post", color = empyrGoldTextColor()) }
            },
            dismissButton = {
                TextButton(enabled = !isUploading, onClick = { showUploadDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingPost?.let { target ->
        AlertDialog(
            onDismissRequest = { editingPost = null },
            title = { Text("Edit Caption") },
            text = {
                OutlinedTextField(
                    value = editCaption,
                    onValueChange = { editCaption = it },
                    label = { Text("Caption") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateCaption(target.id, editCaption)
                    editingPost = null
                }) { Text("Save", color = empyrGoldTextColor()) }
            },
            dismissButton = {
                TextButton(onClick = { editingPost = null }) { Text("Cancel") }
            }
        )
    }

    deletePostTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!isDeletingPost) deletePostTarget = null },
            title = { Text("Delete this post?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(deletePostError ?: "This will permanently remove your post and its attached images.")
                    if (isDeletingPost) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Deleting, please wait...", color = empyrGoldTextColor())
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !isDeletingPost, onClick = {
                    isDeletingPost = true
                    deletingPostId = target.id
                    deletePostError = null
                    // Hide the post immediately; restore it if the server rejects deletion.
                    hiddenPostIds = hiddenPostIds + target.id
                    onDeletePost(target.id) { result ->
                        isDeletingPost = false
                        deletingPostId = null
                        result.fold(
                            onSuccess = {
                                optimisticPosts = optimisticPosts.filterNot { it.id == target.id }
                                deletePostTarget = null
                            },
                            onFailure = {
                                hiddenPostIds = hiddenPostIds - target.id
                                deletePostError = it.message ?: "Could not delete this post."
                            }
                        )
                    }
                }) {
                    Text(if (isDeletingPost) "Deleting..." else "Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(enabled = !isDeletingPost, onClick = { deletePostTarget = null }) { Text("Cancel") } }
        )
    }

    commentPost?.let { post ->
        val comments by observeComments(post.id).collectAsStateWithLifecycle(initialValue = emptyList())
        var newComment by remember { mutableStateOf("") }
        var optimisticComments by remember(post.id) { mutableStateOf<List<CommunityComment>>(emptyList()) }
        var optimisticCommentReactions by remember(post.id) { mutableStateOf<Map<String, String?>>(emptyMap()) }
        var hiddenCommentIds by remember(post.id) { mutableStateOf<Set<String>>(emptySet()) }
        var editingComment by remember { mutableStateOf<CommunityComment?>(null) }
        var editCommentBody by remember { mutableStateOf("") }
        var isSavingComment by remember { mutableStateOf(false) }
        var editCommentError by remember { mutableStateOf<String?>(null) }
        var deletingComment by remember { mutableStateOf<CommunityComment?>(null) }
        var commentManageTarget by remember { mutableStateOf<String?>(null) }
        var showPostReactionDetails by remember { mutableStateOf(false) }
        fun toggleCommentReaction(comment: CommunityComment, emoji: String, removeIfSame: Boolean = false) {
            val before = optimisticCommentReactions[comment.id] ?: comment.reactions[currentUserId]
            val next = if (before == emoji) null else emoji
            optimisticCommentReactions = optimisticCommentReactions + (comment.id to next)
            onToggleCommentReaction(comment, emoji) { result ->
                if (result.isFailure) optimisticCommentReactions = optimisticCommentReactions - comment.id
            }
        }
        val visibleComments = (comments.associateBy { it.id } + optimisticComments.associateBy { it.id })
            .values.map { comment ->
                val ownOverride = optimisticCommentReactions[comment.id]
                val merged = if (optimisticCommentReactions.containsKey(comment.id)) {
                    if (ownOverride == null) comment.reactions - currentUserId else comment.reactions + (currentUserId to ownOverride)
                } else comment.reactions
                comment.copy(reactions = merged)
            }
            .filterNot { it.id in hiddenCommentIds }
            .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        ModalBottomSheet(onDismissRequest = { commentPost = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { showPostReactionDetails = true },
                    color = cs.surfaceVariant.copy(alpha = 0.45f), shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("People Who Reacted", style = MaterialTheme.typography.titleSmall, color = cs.onSurface, modifier = Modifier.weight(1f))
                            Text("View all", style = MaterialTheme.typography.labelMedium, color = empyrGoldTextColor())
                        }
                        if (post.reactions.isEmpty()) Text("No reactions yet.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                post.reactions.values.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.forEach { (emoji, count) ->
                                    Surface(color = cs.surface, shape = RoundedCornerShape(18.dp)) {
                                        Text("$emoji $count", modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy((-7).dp), verticalAlignment = Alignment.CenterVertically) {
                                post.reactions.keys.distinct().take(7).forEach { uid ->
                                    val member = directoryMembers.firstOrNull { it.ownerUid == uid }
                                    MemberAvatarBadge(initials = member?.avatarInitials ?: "EM", photoData = member?.photoData, size = 28.dp)
                                }
                                if (post.reactions.size > 7) Text("+${post.reactions.size - 7}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
                Text("Comments (${visibleComments.size})", style = MaterialTheme.typography.titleMedium)
                visibleComments.forEachIndexed { commentIndex, c ->
                    val commentDate = c.createdAt?.toDate()
                    val commentDateKey = commentDate?.let { SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(it) }
                    val previousCommentDateKey = visibleComments.getOrNull(commentIndex - 1)?.createdAt?.toDate()?.let { SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(it) }
                    if (commentDate != null && commentDateKey != previousCommentDateKey) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                            Text(SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(commentDate), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurfaceVariant)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .combinedClickable(
                                onClick = {
                                    if (reactingTarget == ("comment" to c.id)) reactingTarget = null
                                    if (commentManageTarget == c.id) commentManageTarget = null
                                },
                                onLongClick = {
                                    if (isApprovedMember || (currentUserId.isNotBlank() && c.authorUid == currentUserId)) {
                                        reactingTarget = "comment" to c.id
                                        commentManageTarget = c.id
                                    }
                                }
                            ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        val commenterPhoto = c.authorPhotoData
                            ?: if (c.authorUid == currentUserId) currentUserPhotoData
                            else directoryMembers.firstOrNull { it.ownerUid == c.authorUid }?.photoData
                        MemberAvatarBadge(initials = c.authorInitials, photoData = commenterPhoto, size = 34.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(c.authorScreenName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = empyrGoldTextColor(), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                val commentTime = c.createdAt?.toDate()?.let {
                                    SimpleDateFormat("h:mm a", Locale.getDefault()).format(it)
                                }.orEmpty()
                                if (commentTime.isNotBlank()) Text(commentTime, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            Text(
                                c.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (c.reactions.isNotEmpty()) {
                                    c.reactions.values.groupingBy { it }.eachCount().forEach { (emoji, count) ->
                                        Text(
                                            "$emoji  $count",
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(if (c.reactions[currentUserId] == emoji) cs.primary.copy(alpha = 0.18f) else cs.surfaceVariant.copy(alpha = 0.65f))
                                                .combinedClickable(
                                                    enabled = isApprovedMember,
                                                    onClick = { toggleCommentReaction(c, emoji) },
                                                    onLongClick = {
                                                        reactionPeople = emoji to c.reactions.filterValues { it == emoji }.keys.toList()
                                                    },
                                                )
                                                .padding(horizontal = 9.dp, vertical = 5.dp),
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                                            color = cs.onSurface
                                        )
                                    }
                                }
                            }
                            if (isApprovedMember && reactingTarget == ("comment" to c.id)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                                        .background(cs.surfaceVariant.copy(alpha = 0.55f)).padding(horizontal = 5.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf("❤️", "😂", "😮", "😢", "👍", "🔥").forEach { emoji ->
                                        Box(Modifier.size(34.dp).clickable { toggleCommentReaction(c, emoji); reactingTarget = null; commentManageTarget = null }, contentAlignment = Alignment.Center) {
                                            Text(emoji, fontSize = 23.sp)
                                        }
                                    }
                                    Box(Modifier.size(36.dp).clickable { reactionPickerComment = c; reactionPickerTarget = "comment" to c.id; commentManageTarget = null }, contentAlignment = Alignment.Center) {
                                        Text("＋", fontSize = 25.sp, color = cs.primary, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            when {
                                c.isSending -> Text("Sending...", style = MaterialTheme.typography.labelSmall, color = empyrGoldTextColor())
                                c.isSaving -> Text("Saving...", style = MaterialTheme.typography.labelSmall, color = empyrGoldTextColor())
                                c.isDeleting -> Text("Deleting...", style = MaterialTheme.typography.labelSmall, color = cs.error)
                            }
                            if (commentManageTarget == c.id && !c.isSending && !c.isSaving && !c.isDeleting) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { reactingTarget = null; commentManageTarget = null }) {
                                        Text("Cancel")
                                    }
                                    if (c.authorUid == currentUserId) {
                                        TextButton(onClick = {
                                            editingComment = c
                                            editCommentBody = c.body
                                            reactingTarget = null
                                        }) {
                                            Text("Edit")
                                        }
                                        TextButton(onClick = {
                                            deletingComment = c
                                            reactingTarget = null
                                        }) {
                                            Text("Delete", color = cs.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (isApprovedMember) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newComment,
                            onValueChange = { newComment = it },
                            placeholder = { Text("Write a comment...") },
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            enabled = newComment.isNotBlank(),
                            onClick = {
                                val body = newComment.trim()
                                if (body.isNotEmpty()) {
                                    val localId = "local_${java.util.UUID.randomUUID()}"
                                    val pending = CommunityComment(
                                        id = localId, postId = post.id, authorUid = currentUserId,
                                        authorScreenName = (directoryMembers.firstOrNull { it.ownerUid == currentUserId }?.publicScreenName
                                            ?: "You"),
                                        authorInitials = "EM", authorPhotoData = currentUserPhotoData,
                                        body = body, createdAt = com.google.firebase.Timestamp.now(), isSending = true
                                    )
                                    optimisticComments = optimisticComments + pending
                                    newComment = ""
                                    onAddComment(post, body) { result ->
                                        result.fold(
                                            onSuccess = { saved ->
                                                optimisticComments = optimisticComments.filterNot { it.id == localId } + saved
                                                val currentCount = maxOf(
                                                    optimisticCommentCounts[post.id] ?: post.commentsCount,
                                                    post.commentsCount
                                                )
                                                optimisticCommentCounts = optimisticCommentCounts +
                                                    (post.id to (currentCount + 1L))
                                            },
                                            onFailure = {
                                                optimisticComments = optimisticComments.filterNot { it.id == localId }
                                            }
                                        )
                                    }
                                }
                            }
                        ) { Text("Send", color = empyrGoldTextColor()) }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        if (showPostReactionDetails) {
            CommunityPostReactionDetailsDialog(reactions = post.reactions, directoryMembers = directoryMembers, onDismiss = { showPostReactionDetails = false })
        }

        editingComment?.let { target ->
            AlertDialog(
                onDismissRequest = { if (!isSavingComment) editingComment = null },
                title = { Text("Edit Comment") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editCommentBody,
                            onValueChange = { editCommentBody = it.take(600); editCommentError = null },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Comment") },
                            enabled = !isSavingComment
                        )
                        if (isSavingComment) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = empyrGoldTextColor())
                                Text("Saving...", style = MaterialTheme.typography.labelMedium, color = empyrGoldTextColor())
                            }
                        }
                        editCommentError?.let { Text(it, color = cs.error, style = MaterialTheme.typography.bodySmall) }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = editCommentBody.isNotBlank() && !isSavingComment,
                        onClick = {
                            val updatedBody = editCommentBody.trim()
                            isSavingComment = true
                            editCommentError = null
                            optimisticComments = optimisticComments.filterNot { it.id == target.id } +
                                target.copy(body = updatedBody, isSaving = true)
                            onEditComment(target, updatedBody) { result ->
                                isSavingComment = false
                                result.fold(
                                    onSuccess = {
                                        optimisticComments = optimisticComments.map {
                                            if (it.id == target.id) it.copy(body = updatedBody, isSaving = false) else it
                                        }
                                        editingComment = null
                                    },
                                    onFailure = { error ->
                                        optimisticComments = optimisticComments.filterNot { it.id == target.id }
                                        editCommentError = error.message ?: "Comment could not be saved. Please try again."
                                    }
                                )
                            }
                        }
                    ) { Text(if (isSavingComment) "Saving..." else "Save", color = empyrGoldTextColor()) }
                },
                dismissButton = {
                    TextButton(enabled = !isSavingComment, onClick = { editingComment = null }) { Text("Cancel") }
                }
            )
        }

        deletingComment?.let { target ->
            AlertDialog(
                onDismissRequest = { deletingComment = null },
                title = { Text("Delete comment?") },
                text = { Text("This comment will be permanently deleted.") },
                confirmButton = {
                    TextButton(onClick = {
                        optimisticComments = optimisticComments.filterNot { it.id == target.id } +
                            target.copy(isDeleting = true)
                        deletingComment = null
                        onDeleteComment(target) { result ->
                            result.fold(
                                onSuccess = {
                                    hiddenCommentIds = hiddenCommentIds + target.id
                                    optimisticComments = optimisticComments.filterNot { it.id == target.id }
                                    val currentCount = maxOf(
                                        optimisticCommentCounts[post.id] ?: post.commentsCount,
                                        post.commentsCount
                                    )
                                    optimisticCommentCounts = optimisticCommentCounts +
                                        (post.id to (currentCount - 1L).coerceAtLeast(0L))
                                },
                                onFailure = {
                                    optimisticComments = optimisticComments.filterNot { it.id == target.id }
                                }
                            )
                        }
                    }) { Text("Delete", color = cs.error) }
                },
                dismissButton = { TextButton(onClick = { deletingComment = null }) { Text("Cancel") } }
            )
        }
    }

    reactionPickerTarget?.let { target ->
        Dialog(onDismissRequest = { reactionPickerTarget = null; reactionPickerComment = null; reactingTarget = null }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                tonalElevation = 6.dp
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Choose an emoji", style = MaterialTheme.typography.titleMedium, color = cs.onSurface, modifier = Modifier.weight(1f))
                        IconButton(onClick = { reactionPickerTarget = null; reactionPickerComment = null; reactingTarget = null }) {
                            Text("✕", color = cs.onSurfaceVariant)
                        }
                    }
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().height(420.dp),
                        factory = { pickerContext ->
                            EmojiPickerView(pickerContext).apply {
                                emojiGridColumns = 8
                                setOnEmojiPickedListener { item ->
                                    if (target.first == "post") {
                                        allPosts.firstOrNull { it.id == target.second }?.let { togglePostReaction(it, item.emoji) }
                                    } else {
                                        reactionPickerComment?.let { comment ->
                                            if (comment.reactions[currentUserId] != item.emoji) {
                                                onToggleCommentReaction(comment, item.emoji) { }
                                            }
                                        }
                                    }
                                    reactionPickerTarget = null
                                    reactionPickerComment = null
                                    reactingTarget = null
                                }
                            }
                        },
                        update = { picker ->
                            picker.setOnEmojiPickedListener { item ->
                                if (target.first == "post") {
                                    allPosts.firstOrNull { it.id == target.second }?.let { togglePostReaction(it, item.emoji) }
                                } else {
                                    reactionPickerComment?.let { comment ->
                                            if (comment.reactions[currentUserId] != item.emoji) {
                                                onToggleCommentReaction(comment, item.emoji) { }
                                            }
                                        }
                                }
                                reactionPickerTarget = null
                                reactionPickerComment = null
                                reactingTarget = null
                            }
                        }
                    )
                }
            }
        }
    }

    reactionPeople?.let { (emoji, userIds) ->
        CommunityReactionPeopleDialog(emoji, userIds, directoryMembers) { reactionPeople = null }
    }

    if (fullScreenBitmaps.isNotEmpty()) {
        val bmp = fullScreenBitmaps.getOrNull(fullScreenImageIndex)
        Dialog(onDismissRequest = { fullScreenBitmaps = emptyList() }) {
            var zoomScale by remember(fullScreenImageIndex) { mutableStateOf(1f) }
            var panX by remember(fullScreenImageIndex) { mutableStateOf(0f) }
            var panY by remember(fullScreenImageIndex) { mutableStateOf(0f) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 760.dp)
                    .background(Color.Transparent, RoundedCornerShape(12.dp))
                    .pointerInput(fullScreenImageIndex, fullScreenBitmaps.size) {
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
                                zoomScale = 1f
                                panX = 0f
                                panY = 0f
                                if (kotlin.math.abs(zoomChange - 1f) < 0.015f) {
                                    swipeDistanceX += panChange.x
                                    if (!swipeTriggered && swipeDistanceX < -72f &&
                                        fullScreenImageIndex < fullScreenBitmaps.lastIndex
                                    ) {
                                        fullScreenImageIndex += 1
                                        swipeTriggered = true
                                    } else if (!swipeTriggered && swipeDistanceX > 72f &&
                                        fullScreenImageIndex > 0
                                    ) {
                                        fullScreenImageIndex -= 1
                                        swipeTriggered = true
                                    }
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Full screen community photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = panX
                                translationY = panY
                            }
                    )
                }
                if (fullScreenBitmaps.size > 1) {
                    if (fullScreenImageIndex > 0) {
                        IconButton(
                            onClick = { fullScreenImageIndex -= 1 },
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous photo", tint = Color.White)
                        }
                    }
                    if (fullScreenImageIndex < fullScreenBitmaps.lastIndex) {
                        IconButton(
                            onClick = { fullScreenImageIndex += 1 },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next photo", tint = Color.White)
                        }
                    }
                    Text(
                        text = "${fullScreenImageIndex + 1} / ${fullScreenBitmaps.size}  •  Pinch to zoom",
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Text(
                        text = "Pinch to zoom",
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun CommunityPostCard(
    post: CommunityPost,
    authorPhotoData: String?,
    imageCache: MutableMap<String, CommunityImage?>,
    onLoadImage: suspend (String) -> CommunityImage?,
    canManage: Boolean,
    canInteract: Boolean,
    onLike: () -> Unit,
    onRemoveReaction: (String) -> Unit,
    currentUserId: String,
    showQuickReactions: Boolean,
    onLongPressReaction: () -> Unit,
    onShowReactionPeople: (String, List<String>) -> Unit,
    onDismissQuickReactions: () -> Unit,
    onReact: (String) -> Unit,
    onOpenReactionPicker: () -> Unit,
    isLikePending: Boolean,
    onComment: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenImage: (List<android.graphics.Bitmap>, Int) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ts = remember(post.createdAt) {
        post.createdAt?.toDate()?.let {
            SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(it)
        } ?: "Just now"
    }

    EmpyrSurfaceCard(contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    MemberAvatarBadge(initials = post.authorInitials, photoData = authorPhotoData, size = 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(post.authorScreenName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = cs.onSurface)
                        Text("$OFFICIAL_STARSHIP_NAME • $ts", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
                if (canManage) {
                    Row {
                        IconButton(onClick = { onDismissQuickReactions(); onEdit() }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit post", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDismissQuickReactions(); onDelete() }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete post", tint = cs.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (post.imageIds.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    post.imageIds.chunked(2).forEach { imageRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            imageRow.forEach { imgId ->
                                LaunchedEffect(imgId) {
                                    if (!imageCache.containsKey(imgId)) imageCache[imgId] = onLoadImage(imgId)
                                }
                                val imgDoc = imageCache[imgId]
                                val bmp = remember(imgDoc?.imageBase64) { decodeBase64ToBitmap(imgDoc?.imageBase64) }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = post.caption.ifBlank { "Community photo" },
                                        contentScale = ContentScale.Fit,
                                        modifier = (if (imageRow.size == 1) Modifier.fillMaxWidth() else Modifier.weight(1f))
                                            .aspectRatio(bmp.width.toFloat() / bmp.height.coerceAtLeast(1))
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                onDismissQuickReactions()
                                                val loaded = post.imageIds.mapNotNull { id ->
                                                    imageCache[id]?.imageBase64?.let(::decodeBase64ToBitmap)
                                                }
                                                val tappedIndex = post.imageIds.takeWhile { it != imgId }
                                                    .count { id -> imageCache[id]?.imageBase64?.let(::decodeBase64ToBitmap) != null }
                                                onOpenImage(if (loaded.isEmpty()) listOf(bmp) else loaded, tappedIndex.coerceIn(0, (loaded.size - 1).coerceAtLeast(0)))
                                            }
                                    )
                                } else {
                                    Box(
                                        modifier = (if (imageRow.size == 1) Modifier.fillMaxWidth() else Modifier.weight(1f))
                                            .height(180.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = empyrGoldTextColor())
                                    }
                                }
                            }
                            if (imageRow.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    if (post.imageIds.size > 1) {
                        Text(
                            text = "${post.imageIds.size} photos",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }

            if (post.caption.isNotBlank()) {
                Text(
                    post.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurface,
                    modifier = Modifier.clickable(onClick = onDismissQuickReactions)
                )
            }

            val additionalReactions = post.reactions.filterValues { it != "❤️" }
            if (additionalReactions.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    additionalReactions.values.groupingBy { it }.eachCount().forEach { (emoji, count) ->
                        Text(
                            "$emoji  $count",
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (post.reactions[currentUserId] == emoji) cs.primary.copy(alpha = 0.18f) else cs.surfaceVariant.copy(alpha = 0.65f))
                                .combinedClickable(
                                    enabled = canInteract,
                                    onClick = { onDismissQuickReactions(); onReact(emoji) },
                                    onLongClick = onLongPressReaction
                                )
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                            color = cs.onSurface
                        )
                    }
                }
            }
            if (showQuickReactions) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(cs.surfaceVariant.copy(alpha = 0.55f)).padding(horizontal = 5.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("❤️", "😂", "😮", "😢", "👍", "🔥").forEach { emoji ->
                        Box(Modifier.size(34.dp).clickable { onReact(emoji) }, contentAlignment = Alignment.Center) {
                            Text(emoji, fontSize = 23.sp)
                        }
                    }
                    Box(Modifier.size(36.dp).clickable(onClick = onOpenReactionPicker), contentAlignment = Alignment.Center) {
                        Text("＋", fontSize = 25.sp, color = cs.primary, maxLines = 1, softWrap = false)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .combinedClickable(
                            enabled = canInteract && !isLikePending,
                            onClick = { onLike() },
                            onLongClick = onLongPressReaction
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        "❤️",
                        fontSize = 20.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (post.reactions[currentUserId] == "❤️") cs.primary.copy(alpha = 0.18f)
                                else Color.Transparent
                            )
                            .padding(1.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${post.reactions.values.count { it == "❤️" }}",
                        modifier = Modifier.combinedClickable(
                            onClick = { onLike() },
                            onLongClick = onLongPressReaction
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurface
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDismissQuickReactions(); onComment() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = "Comments",
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${post.commentsCount}", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                }
            }
        }
    }
}


@Composable
private fun CommunityReactionPeopleDialog(emoji: String, userIds: List<String>, directoryMembers: List<DirectoryMember>, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val people = userIds.distinct().map { uid -> uid to directoryMembers.firstOrNull { it.ownerUid == uid } }.sortedBy { it.second?.publicScreenName?.lowercase(Locale.getDefault()) ?: "" }
    Dialog(onDismissRequest = onDismiss) {
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = cs.surface, tonalElevation = 8.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("$emoji  Reactions", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                if (people.isEmpty()) Text("No reactions yet.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                people.forEach { (_, member) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MemberAvatarBadge(initials = member?.avatarInitials ?: "EM", photoData = member?.photoData, size = 38.dp)
                        Text(member?.publicScreenName?.takeIf { it.isNotBlank() } ?: "EMPYR Member", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                        Text(emoji, style = MaterialTheme.typography.titleMedium)
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Close") }
            }
        }
    }
}

@Composable
private fun CommunityPostReactionDetailsDialog(reactions: Map<String, String>, directoryMembers: List<DirectoryMember>, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val grouped = reactions.entries.groupBy({ it.value }, { it.key }).toSortedMap()
    Dialog(onDismissRequest = onDismiss) {
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = cs.surface, tonalElevation = 8.dp) {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("People Who Reacted", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                if (grouped.isEmpty()) Text("No reactions yet.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                grouped.forEach { (emoji, userIds) ->
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(emoji, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.width(8.dp))
                            Text("${userIds.size} ${if (userIds.size == 1) "person" else "people"}", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        }
                        userIds.distinct().map { uid -> uid to directoryMembers.firstOrNull { it.ownerUid == uid } }
                            .sortedBy { (_, member) -> member?.publicScreenName?.lowercase(Locale.getDefault()) ?: "" }
                            .forEach { (_, member) ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MemberAvatarBadge(initials = member?.avatarInitials ?: "EM", photoData = member?.photoData, size = 36.dp)
                                    Text(member?.publicScreenName?.takeIf { it.isNotBlank() } ?: "EMPYR Member", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                                }
                            }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Close") }
            }
        }
    }
}
