package com.example.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.graphicsLayer
import android.graphics.PathMeasure
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.Conversation
import com.example.data.DirectoryMember
import com.example.data.EmpyrRepository
import com.example.data.EmpyrSocialRepository
import com.example.data.OFFICIAL_STARSHIP_ID
import com.example.data.UiState
import com.example.notifications.EmpyrNotificationHelper
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrLoadingBox
import com.example.ui.components.MetallicShimmerText
import com.example.ui.components.FlowingGoldLoadingScreen
import com.example.ui.theme.EmpyrGoldSpecular
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.AnnouncementPopupScreen
import com.example.ui.screens.AnnouncementsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BirthdayCenterScreen
import com.example.ui.screens.BirthdayPopupOverlay
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.CommunityFeedScreen
import com.example.ui.screens.CompleteRegistrationScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DirectoryScreen
import com.example.ui.screens.EventsScreen
import com.example.ui.screens.MessagingInboxScreen
import com.example.ui.screens.MemberProfilePopup
import com.example.ui.screens.MoodCheckScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QrVerificationScreen
import com.example.ui.screens.RecognitionScreen
import com.example.ui.screens.ResourcesScreen
import com.example.ui.screens.StarshipDetailScreen
import com.example.ui.screens.StarshipsScreen
import com.example.ui.screens.daysUntilBirthday
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.LocalEmpyrDarkTheme
import com.example.ui.viewmodel.EmpyrViewModel
import com.example.ui.viewmodel.PostLoginStep
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

object EmpyrRoutes {
    const val MAIN = "main"
    const val STARSHIP_DETAIL = "starship_detail/{starshipId}"
    const val ANNOUNCEMENTS = "announcements"
    const val EVENTS = "events"
    const val RECOGNITION = "recognition"
    const val RESOURCES = "resources"
    const val BIRTHDAYS = "birthdays"
    const val CALENDAR = "calendar"
    const val MESSAGES = "messages"
    const val CHAT = "chat/{convId}"
    const val MEMBER_PROFILE = "member_profile/{memberUid}"
    const val NOTIFICATIONS = "notifications"
    const val VERIFY = "verify?token={token}"
    const val ADMIN = "admin?tab={tab}"

    fun starshipDetail(id: String) = "starship_detail/$id"
    fun chat(convId: String) = "chat/$convId"
    fun memberProfile(uid: String) = "member_profile/$uid"
    fun verify(token: String = "") = "verify?token=$token"
    fun admin(tab: String = "MEMBERS") = "admin?tab=$tab"
}

private data class PrimaryTab(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)


@Composable
private fun IconOutlineShine(
    imageVector: ImageVector,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val paths = remember(imageVector) {
        fun collectPaths(node: Any): List<androidx.compose.ui.graphics.Path> {
            if (node is VectorPath) {
                return listOfNotNull(
                    runCatching { PathParser().addPathNodes(node.pathData).toPath() }.getOrNull()
                )
            }
            val childField = node.javaClass.declaredFields.firstOrNull {
                java.util.List::class.java.isAssignableFrom(it.type)
            } ?: return emptyList()
            return runCatching {
                childField.isAccessible = true
                (childField.get(node) as? List<*>)?.filterNotNull()?.flatMap(::collectPaths).orEmpty()
            }.getOrDefault(emptyList())
        }
        collectPaths(imageVector.root)
    }
    Canvas(modifier = modifier) {
        val scaleX = size.width / imageVector.viewportWidth
        val scaleY = size.height / imageVector.viewportHeight
        val scale = minOf(scaleX, scaleY)
        if (scale <= 0f) return@Canvas

        val segmentLength = 3.8.dp.toPx() / scale
        val strokeWidth = 1.25.dp.toPx() / scale
        drawContext.transform.scale(scaleX, scaleY, pivot = androidx.compose.ui.geometry.Offset.Zero)
        paths.forEach { path ->
            val measure = PathMeasure().apply { setPath(path.asAndroidPath(), false) }
            val pathLength = measure.length
            if (pathLength > segmentLength) {
                val phase = -(progress * pathLength)
                drawPath(
                    path = path,
                    color = EmpyrGoldBright,
                    style = Stroke(
                        width = strokeWidth,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(segmentLength, (pathLength - segmentLength).coerceAtLeast(1f)),
                            phase
                        )
                    )
                )
            }
        }
    }
}

private val primaryTabs = listOf(
    PrimaryTab(0, "HOME", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    PrimaryTab(1, "MEMBERS", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_directory"),
    PrimaryTab(2, "MESSAGES", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_messages"),
    PrimaryTab(3, "FEEDS", Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_community"),
    PrimaryTab(4, "PROFILE", Icons.Filled.Badge, Icons.Outlined.Badge, "nav_profile")
)

@Composable
fun AppContent(
    isDarkTheme: Boolean = true,
    onThemeModeChanged: (String) -> Unit = {},
    deepLinkVerifyToken: String? = null,
    onConsumeDeepLink: () -> Unit = {},
    onSignedOut: () -> Unit = {}
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val nextUser = auth.currentUser
            if (currentUser != null && nextUser == null) {
                onSignedOut()
            }
            currentUser = nextUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Crossfade(targetState = currentUser, label = "auth_gate") { user ->
        if (user == null) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedEmpyrShell(
                    currentUserId = uid,
                    userEmail = user.email,
                    userEmailVerified = user.isEmailVerified,
                    displayName = user.displayName,
                    isDarkTheme = isDarkTheme,
                    onThemeModeChanged = onThemeModeChanged,
                    deepLinkVerifyToken = deepLinkVerifyToken,
                    onConsumeDeepLink = onConsumeDeepLink,
                    onSignedOut = { currentUser = Firebase.auth.currentUser }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedEmpyrShell(
    currentUserId: String,
    userEmail: String?,
    userEmailVerified: Boolean,
    displayName: String?,
    isDarkTheme: Boolean,
    onThemeModeChanged: (String) -> Unit,
    deepLinkVerifyToken: String?,
    onConsumeDeepLink: () -> Unit,
    onSignedOut: () -> Unit
) {
    val viewModel: EmpyrViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                EmpyrViewModel(
                    repository = EmpyrRepository(),
                    socialRepository = EmpyrSocialRepository(),
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userEmailVerified = userEmailVerified,
                    initialDisplayName = displayName
                )
            }
        }
    )

    // Auto-detect device IANA time zone on ON_RESUME
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTimeZone()
                EmpyrNotificationHelper.syncFcmToken(context, currentUserId)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val canApproveNameChanges by viewModel.canApproveNameChanges.collectAsStateWithLifecycle()
    val canEditFullNameWithoutLimit by viewModel.canEditOwnFullNameWithoutLimit.collectAsStateWithLifecycle()
    val nameChangeRequestsState by viewModel.nameChangeRequests.collectAsStateWithLifecycle()
    val isApprovedMember by viewModel.isApprovedMember.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val timeZoneId by viewModel.timeZoneId.collectAsStateWithLifecycle()
    val postLoginStep by viewModel.postLoginStep.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val starshipsState by viewModel.starships.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryMembers.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcements.collectAsStateWithLifecycle()
    val eventsState by viewModel.events.collectAsStateWithLifecycle()
    val userRegsState by viewModel.userRegistrations.collectAsStateWithLifecycle()
    val recognitionsState by viewModel.recognitions.collectAsStateWithLifecycle()
    val resourcesState by viewModel.resources.collectAsStateWithLifecycle()
    val birthdaysState by viewModel.birthdays.collectAsStateWithLifecycle()
    val communityPostsState by viewModel.communityPosts.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversations.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
    val downloadPortalConfig by viewModel.downloadPortalConfig.collectAsStateWithLifecycle()
    val unreadMessagesCount = remember(conversationsState, currentUserId) {
        (conversationsState as? UiState.Success)?.data.orEmpty()
            .sumOf { (it.unreadCounts[currentUserId] ?: 0L).coerceAtLeast(0L) }
            .toInt()
    }
    val allUsersState by viewModel.allUsersForAdmin.collectAsStateWithLifecycle()
    val allRegsState by viewModel.allRegistrationsForAdmin.collectAsStateWithLifecycle()

    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    val navController = rememberNavController()
    var selectedMemberProfileUid by remember { mutableStateOf<String?>(null) }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { primaryTabs.size })
    var tabCoverVisible by remember { mutableStateOf(false) }
    val tabCoverAlpha by animateFloatAsState(
        targetValue = if (tabCoverVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 140),
        label = "direct_tab_transition_cover"
    )

    val snackbarHostState = remember { SnackbarHostState() }
    val shellScope = rememberCoroutineScope()
    val currentRouteRef by rememberUpdatedState(currentRoute)
    val activeChatConvIdRef by rememberUpdatedState(navBackStackEntry?.arguments?.getString("convId"))
    val preferencesRef by rememberUpdatedState(preferences)

    var askedNotificationPermission by remember(currentUserId) { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            EmpyrNotificationHelper.syncFcmToken(context, currentUserId)
        }
    }

    LaunchedEffect(currentUserId, postLoginStep) {
        if (postLoginStep == PostLoginStep.READY) {
            EmpyrNotificationHelper.ensureChannels(context)
            EmpyrNotificationHelper.syncFcmToken(context, currentUserId)
            if (!askedNotificationPermission &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !EmpyrNotificationHelper.hasNotificationPermission(context)
            ) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val seenUnreadByConv = remember(currentUserId) { mutableMapOf<String, Long>() }
    var initializedConvAlerts by remember(currentUserId) { mutableStateOf(false) }
    LaunchedEffect(conversationsState, currentUserId) {
        val list = (conversationsState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (!initializedConvAlerts) {
            list.forEach { conv ->
                seenUnreadByConv[conv.id] = (conv.unreadCounts[currentUserId] ?: 0L).coerceAtLeast(0L)
            }
            initializedConvAlerts = true
            return@LaunchedEffect
        }
        val prefs = preferencesRef
        list.forEach { conv ->
            val unread = (conv.unreadCounts[currentUserId] ?: 0L).coerceAtLeast(0L)
            val prevUnread = seenUnreadByConv[conv.id] ?: 0L
            seenUnreadByConv[conv.id] = unread
            val isViewingThisChat = currentRouteRef == EmpyrRoutes.CHAT && activeChatConvIdRef == conv.id
            if (prefs.notificationsEnabled &&
                prefs.messageNotifications &&
                !isViewingThisChat &&
                unread > prevUnread &&
                conv.lastSenderUid != currentUserId &&
                conv.lastMessage.isNotBlank()
            ) {
                val title = if (conv.isGroup) {
                    conv.groupName?.takeIf { it.isNotBlank() } ?: "Group Chat"
                } else {
                    conv.participantNames[conv.lastSenderUid]?.takeIf { it.isNotBlank() } ?: "New Message"
                }
                EmpyrNotificationHelper.showSystemNotification(
                    context = context,
                    title = title,
                    body = conv.lastMessage,
                    channelId = EmpyrNotificationHelper.CHANNEL_MESSAGES,
                    notificationId = conv.id.hashCode() and 0x7FFFFFFF
                )
            }
        }
    }

    val seenNotifIds = remember(currentUserId) { mutableSetOf<String>() }
    var initializedNotifAlerts by remember(currentUserId) { mutableStateOf(false) }
    LaunchedEffect(notificationsState, currentUserId) {
        val list = (notificationsState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (!initializedNotifAlerts) {
            seenNotifIds.addAll(list.map { it.id })
            initializedNotifAlerts = true
            return@LaunchedEffect
        }
        val prefs = preferencesRef
        list.forEach { notif ->
            if (seenNotifIds.add(notif.id) && !notif.read && prefs.notificationsEnabled) {
                EmpyrNotificationHelper.showSystemNotification(
                    context = context,
                    title = notif.title.ifBlank { "EMPYR CONNECT" },
                    body = notif.body.ifBlank { "You have a new update." },
                    channelId = EmpyrNotificationHelper.CHANNEL_GENERAL,
                    notificationId = notif.id.hashCode() and 0x7FFFFFFF
                )
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.statusMessage.collect { msg ->
            val normalized = msg.trim()
            val lower = normalized.lowercase()
            val isCancellationNotice =
                ("request canceled" in lower || "request cancelled" in lower) &&
                    ("empyr connect" in lower || lower.contains("credential") || lower.contains("sign-in"))
            if (!isCancellationNotice) {
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    // Handle QR verification deep link once shell is ready
    LaunchedEffect(deepLinkVerifyToken, postLoginStep) {
        if (!deepLinkVerifyToken.isNullOrBlank() && postLoginStep == PostLoginStep.READY) {
            navController.navigate(EmpyrRoutes.verify(deepLinkVerifyToken))
            onConsumeDeepLink()
        }
    }

    var tabTransitionInProgress by remember { mutableStateOf(false) }
    val navigateToTab: (Int) -> Unit = { index ->
        if (!tabTransitionInProgress) {
            shellScope.launch {
                tabTransitionInProgress = true
                val target = index.coerceIn(0, primaryTabs.lastIndex)
                // Use one cover transition whether returning from a chat/detail route
                // or switching directly between tabs. This also animates when the
                // Messages tab is tapped while a private/group conversation is open.
                tabCoverVisible = true
                delay(140)
                if (currentRouteRef != EmpyrRoutes.MAIN) {
                    navController.popBackStack(EmpyrRoutes.MAIN, inclusive = false)
                }
                if (target != pagerState.currentPage) {
                    pagerState.scrollToPage(target)
                }
                delay(45)
                tabCoverVisible = false
                tabTransitionInProgress = false
            }
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val todayCelebrants = remember(birthdaysState, timeZoneId) {
        (birthdaysState as? UiState.Success)?.data.orEmpty()
            .filter { !it.hidden && daysUntilBirthday(it.month, it.day, timeZoneId) == 0 }
    }

    // EXACT POST-LOGIN SEQUENCE (runs once per cold-start session, never restarted on tab navigation)
    when (postLoginStep) {
        PostLoginStep.LOADING -> {
            FlowingGoldLoadingScreen()
            return
        }
        PostLoginStep.COMPLETE_REGISTRATION -> {
            if (profile != null) {
                CompleteRegistrationScreen(
                    profile = profile,
                    isBusy = isBusy,
                    onSubmit = viewModel::completeMemberRegistration,
                    onFinished = { viewModel.advancePostLoginStep(PostLoginStep.MOOD_CHECK) }
                )
            } else {
                FlowingGoldLoadingScreen()
            }
            return
        }
        PostLoginStep.MOOD_CHECK -> {
            MoodCheckScreen(
                onSaveMood = { mood -> viewModel.saveMood(mood) },
                onSkip = { viewModel.skipDailyCheckIn() }
            )
            return
        }
        PostLoginStep.ANNOUNCEMENT_POPUP -> {
            AnnouncementPopupScreen(
                announcements = announcements,
                onContinue = {
                    val next = if (todayCelebrants.isNotEmpty()) PostLoginStep.BIRTHDAY_POPUP else PostLoginStep.COMMUNITY_INTRO
                    viewModel.advancePostLoginStep(next)
                }
            )
            return
        }
        PostLoginStep.BIRTHDAY_POPUP -> {
            if (todayCelebrants.isEmpty()) {
                LaunchedEffect(Unit) {
                    viewModel.advancePostLoginStep(PostLoginStep.COMMUNITY_INTRO)
                }
                FlowingGoldLoadingScreen()
            } else {
                BirthdayPopupOverlay(
                    celebrants = todayCelebrants,
                    allPublicBirthdays = (birthdaysState as? UiState.Success)?.data.orEmpty(),
                    timeZoneId = timeZoneId,
                    onSendWish = { rec, msg -> viewModel.sendBirthdayWish(rec, msg) },
                    onViewAllBirthdays = { /* The complete list is displayed in the popup. */ },
                    onContinue = { viewModel.advancePostLoginStep(PostLoginStep.COMMUNITY_INTRO) }
                )
            }
            return
        }
        PostLoginStep.COMMUNITY_INTRO -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(cs.background)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                CommunityFeedScreen(
                    postsState = communityPostsState,
                    currentUserId = currentUserId,
                    currentUserPhotoData = (profileState as? UiState.Success)?.data?.photoData,
                    directoryMembers = (directoryState as? UiState.Success)?.data.orEmpty(),
                    isApprovedMember = isApprovedMember,
                    isAdmin = isAdmin,
                    isRefreshing = isRefreshing,
                    showContinueToDashboard = true,
                    onContinueToDashboard = { viewModel.advancePostLoginStep(PostLoginStep.READY) },
                    onRefresh = viewModel::triggerRefresh,
                    onLoadImage = viewModel::loadCommunityImage,
                    onCreatePost = viewModel::createCommunityPost,
                    onToggleLike = viewModel::toggleLike,
                    onUpdateCaption = viewModel::updatePostCaption,
                    onDeletePost = viewModel::deleteCommunityPost,
                    observeComments = viewModel::observeComments,
                    onAddComment = viewModel::addComment,
                    onEditComment = viewModel::editOwnComment,
                    onDeleteComment = viewModel::deleteOwnComment
                )
            }
            return
        }
        PostLoginStep.READY -> Unit
    }

    val showChromeBar = currentRoute == EmpyrRoutes.MAIN || currentRoute == null

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = cs.background,
            contentWindowInsets = WindowInsets.statusBars,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = cs.surface,
                        contentColor = if (dark) EmpyrGoldBright else cs.primary,
                        actionColor = EmpyrGold
                    )
                }
            },
            bottomBar = {
                if (showChromeBar && !useRail) {
                    Column {
                        GoldHairlineDivider(strong = true)
                        NavigationBar(
                            containerColor = cs.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            primaryTabs.forEach { tab ->
                                val selected = pagerState.currentPage == tab.index
                                val shineTransition = rememberInfiniteTransition(label = "nav_icon_outline_shine_${tab.index}")
                                val shineProgress by shineTransition.animateFloat(
                                    initialValue = 0f,
                                    targetValue = 1f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(durationMillis = 2200),
                                        repeatMode = RepeatMode.Restart
                                    ),
                                    label = "nav_icon_outline_shine_progress_${tab.index}"
                                )
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.index) },
                                    icon = {
                                        val navIcon: @Composable () -> Unit = {
                                            val iconVector = if (selected) tab.selectedIcon else tab.unselectedIcon
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = iconVector,
                                                    contentDescription = tab.label,
                                                    modifier = Modifier.size(27.dp)
                                                )
                                                IconOutlineShine(
                                                    imageVector = iconVector,
                                                    progress = shineProgress,
                                                    modifier = Modifier.size(27.dp)
                                                )
                                            }
                                        }
                                        if (tab.index == 2 && unreadMessagesCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = EmpyrGoldBright, contentColor = cs.background) {
                                                        Text(if (unreadMessagesCount > 99) "99+" else unreadMessagesCount.toString())
                                                    }
                                                }
                                            ) { navIcon() }
                                        } else {
                                            navIcon()
                                        }
                                    },
                                    label = null,
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = if (dark) EmpyrGoldBright else cs.primary,
                                        selectedTextColor = if (dark) EmpyrGoldBright else cs.primary,
                                        indicatorColor = if (dark) EmpyrGoldContainer else cs.primaryContainer,
                                        unselectedIconColor = cs.onSurfaceVariant,
                                        unselectedTextColor = cs.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChromeBar && useRail) {
                    NavigationRail(
                        containerColor = cs.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = pagerState.currentPage == tab.index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.index) },
                                icon = {
                                    if (tab.index == 2 && unreadMessagesCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = EmpyrGoldBright, contentColor = cs.background) {
                                                    Text(if (unreadMessagesCount > 99) "99+" else unreadMessagesCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { MetallicShimmerText(tab.label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), maxLines = 1, durationMillis = 4200) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = if (dark) EmpyrGoldBright else cs.primary,
                                    selectedTextColor = if (dark) EmpyrGoldBright else cs.primary,
                                    indicatorColor = if (dark) EmpyrGoldContainer else cs.primaryContainer,
                                    unselectedIconColor = cs.onSurfaceVariant,
                                    unselectedTextColor = cs.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (!showChromeBar && currentRoute != EmpyrRoutes.CHAT) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = EmpyrRoutes.MAIN,
                        modifier = Modifier.fillMaxSize().background(cs.background),
                        enterTransition = { fadeIn(animationSpec = tween(190)) },
                        exitTransition = { fadeOut(animationSpec = tween(140)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(190)) },
                        popExitTransition = { fadeOut(animationSpec = tween(140)) }
                    ) {
                        // Main 5-tab swipeable HorizontalPager: Swipe LEFT = Next, Swipe RIGHT = Previous
                        composable(EmpyrRoutes.MAIN) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                                // Require a deliberate drag to change the main tab and never fling
                                // across multiple destinations. Nested horizontal scrollers retain
                                // their normal Compose nested-scroll priority.
                                flingBehavior = PagerDefaults.flingBehavior(
                                    state = pagerState,
                                    pagerSnapDistance = PagerSnapDistance.atMost(1),
                                    snapPositionalThreshold = 0.88f
                                )
                            ) { page ->
                                when (page) {
                                    0 -> DashboardScreen(
                                        profileState = profileState,
                                        isAdmin = isAdmin,
                                        isApprovedMember = isApprovedMember,
                                        isRefreshing = isRefreshing,
                                        onRefresh = viewModel::triggerRefresh,
                                        starshipsState = starshipsState,
                                        directoryState = directoryState,
                                        announcementsState = announcementsState,
                                        eventsState = eventsState,
                                        recognitionsState = recognitionsState,
                                        notificationsState = notificationsState,
                                        unreadMessagesCount = unreadMessagesCount,
                                        fallbackDisplayName = displayName?.takeIf { it.isNotBlank() }
                                            ?: userEmail?.substringBefore("@")
                                                ?.replace(".", " ")
                                                ?.split(" ")
                                                ?.filter { it.isNotBlank() }
                                                ?.joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } },
                                        onOpenDirectory = { navigateToTab(1) },
                                        onOpenStarships = { navController.navigate(EmpyrRoutes.starshipDetail(OFFICIAL_STARSHIP_ID)) },
                                        onOpenCommunity = { navigateToTab(3) },
                                        onOpenMessages = { navigateToTab(2) },
                                        onOpenCalendar = { navController.navigate(EmpyrRoutes.CALENDAR) },
                                        onOpenBirthdays = { navController.navigate(EmpyrRoutes.BIRTHDAYS) },
                                        onOpenNotifications = { navController.navigate(EmpyrRoutes.NOTIFICATIONS) },
                                        onOpenAnnouncements = { navController.navigate(EmpyrRoutes.ANNOUNCEMENTS) },
                                        onOpenEvents = { navController.navigate(EmpyrRoutes.EVENTS) },
                                        onOpenRecognitions = { navController.navigate(EmpyrRoutes.RECOGNITION) },
                                        onOpenResources = { navController.navigate(EmpyrRoutes.RESOURCES) },
                                        onOpenProfile = { navigateToTab(4) },
                                        onOpenAdmin = { navController.navigate(EmpyrRoutes.admin("MEMBERS")) }
                                    )
                                    1 -> DirectoryScreen(
                                        directoryState = directoryState,
                                        starshipsState = starshipsState,
                                        currentUserId = currentUserId,
                                        isApprovedMember = isApprovedMember,
                                        onMessageMember = { member ->
                                            viewModel.openOrCreateConversation(member) { convId ->
                                                navController.navigate(EmpyrRoutes.chat(convId))
                                            }
                                        },
                                        onPrepareMessageMember = viewModel::prepareMemberConversation,
                                        onOpenSelfConversation = {
                                            viewModel.openSelfConversation { convId ->
                                                navController.navigate(EmpyrRoutes.chat(convId))
                                            }
                                        }
                                    )
                                    2 -> if (isApprovedMember) {
                                        MessagingInboxScreen(
                                            currentUserId = currentUserId,
                                            currentUserPhotoData = (profileState as? UiState.Success)?.data?.photoData,
                                            conversationsState = conversationsState,
                                            directoryMembers = (directoryState as? UiState.Success)?.data.orEmpty(),
                                            isRefreshing = isRefreshing,
                                            onRefresh = viewModel::triggerRefresh,
                                            onStartChatWithMember = { member ->
                                                viewModel.openOrCreateConversation(member) { convId ->
                                                    navController.navigate(EmpyrRoutes.chat(convId))
                                                }
                                            },
                                            onOpenSelfConversation = {
                                                viewModel.openSelfConversation { convId ->
                                                    navController.navigate(EmpyrRoutes.chat(convId))
                                                }
                                            },
                                            onCreateGroupChat = { name, photoB64, selected ->
                                                viewModel.createGroupConversation(name, photoB64, selected) { convId ->
                                                    navController.navigate(EmpyrRoutes.chat(convId))
                                                }
                                            },
                                            onOpenConversation = { conv ->
                                                navController.navigate(EmpyrRoutes.chat(conv.id))
                                            },
                                            onOpenMemberProfile = { uid ->
                                                selectedMemberProfileUid = uid
                                            },
                                            onDeleteForSelf = viewModel::hideConversationForSelf,
                                    onArchive = viewModel::setConversationArchived,
                                    onPin = viewModel::setConversationPinned,
                                    onMarkRead = viewModel::markConversationRead,
                                            onBack = { navigateToTab(0) },
                                            showBackButton = false
                                        )
                                    } else {
                                        EmpyrEmptyState(
                                            icon = Icons.Outlined.ChatBubbleOutline,
                                            title = "Messages Locked",
                                            description = "Private messaging and group chats unlock once an Administrator approves your membership."
                                        )
                                    }
                                    3 -> CommunityFeedScreen(
                                        postsState = communityPostsState,
                                        currentUserId = currentUserId,
                                        currentUserPhotoData = (profileState as? UiState.Success)?.data?.photoData,
                                        directoryMembers = (directoryState as? UiState.Success)?.data.orEmpty(),
                                        isApprovedMember = isApprovedMember,
                                        isAdmin = isAdmin,
                                        isRefreshing = isRefreshing,
                                        onRefresh = viewModel::triggerRefresh,
                                        onLoadImage = viewModel::loadCommunityImage,
                                        onCreatePost = viewModel::createCommunityPost,
                                        onToggleLike = viewModel::toggleLike,
                                        onUpdateCaption = viewModel::updatePostCaption,
                                        onDeletePost = viewModel::deleteCommunityPost,
                                        observeComments = viewModel::observeComments,
                                        onAddComment = viewModel::addComment,
                                        onEditComment = viewModel::editOwnComment,
                                        onDeleteComment = viewModel::deleteOwnComment
                                    )
                                    else -> ProfileScreen(
                                        isRefreshing = isRefreshing,
                                        onRefresh = viewModel::triggerRefresh,
                                        profileState = profileState,
                                        isAdmin = isAdmin,
                                        canApproveNameChanges = canApproveNameChanges,
                                        canEditFullNameWithoutLimit = canEditFullNameWithoutLimit,
                                        nameChangeRequestsState = nameChangeRequestsState,
                                        isDarkTheme = isDarkTheme,
                                        onToggleTheme = { darkNow ->
                                            val mode = if (darkNow) "DARK" else "LIGHT"
                                            onThemeModeChanged(mode)
                                            viewModel.setThemeMode(mode)
                                        },
                                        registrationsState = userRegsState,
                                        onUpdateProfile = viewModel::updateOwnProfile,
                                        onSubmitNameChange = viewModel::submitOwnNameChange,
                                        onReviewNameChangeRequest = viewModel::reviewNameChangeRequest,
                                        onUpdatePhoto = viewModel::updateOwnPhoto,
                                        onUpdateBirthday = viewModel::updateOwnBirthday,
                                        onOpenVerifyQr = { token -> navController.navigate(EmpyrRoutes.verify(token)) },
                                        onOpenAdmin = { navController.navigate(EmpyrRoutes.admin("MEMBERS")) },
                                        onOpenSelfConversation = {
                                            viewModel.openSelfConversation { convId ->
                                                navController.navigate(EmpyrRoutes.chat(convId))
                                            }
                                        },
                                        onMessage = { msg -> shellScope.launch { snackbarHostState.showSnackbar(msg) } },
                                        onSignedOut = onSignedOut
                                    )
                                }
                            }
                        }

                        composable(
                            route = EmpyrRoutes.STARSHIP_DETAIL,
                            arguments = listOf(navArgument("starshipId") { type = NavType.StringType })
                        ) { entry ->
                            val shipId = entry.arguments?.getString("starshipId").orEmpty()
                            val ship = (starshipsState as? UiState.Success)?.data?.firstOrNull { it.id == shipId }
                                ?: (starshipsState as? UiState.Success)?.data?.firstOrNull()
                            val members = (directoryState as? UiState.Success)?.data.orEmpty()
                            StarshipDetailScreen(
                                starship = ship,
                                members = members,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(EmpyrRoutes.ANNOUNCEMENTS) {
                            AnnouncementsScreen(
                                announcementsState = announcementsState,
                                isAdmin = isAdmin,
                                onDeleteAnnouncement = viewModel::adminDeleteAnnouncement,
                                onOpenAdminPublish = { navController.navigate(EmpyrRoutes.admin("BROADCASTS")) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(EmpyrRoutes.EVENTS) {
                            EventsScreen(
                                eventsState = eventsState,
                                registrationsState = userRegsState,
                                onRsvp = viewModel::rsvpToEvent,
                                onCheckIn = viewModel::checkInToEvent,
                                onCancelRsvp = viewModel::cancelRsvp
                            )
                        }

                        composable(EmpyrRoutes.RECOGNITION) {
                            RecognitionScreen(
                                recognitionsState = recognitionsState,
                                directoryMembers = (directoryState as? UiState.Success)?.data.orEmpty(),
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(EmpyrRoutes.RESOURCES) {
                            ResourcesScreen(
                                resourcesState = resourcesState,
                                onBack = { navController.popBackStack() },
                                onMessage = { msg -> shellScope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }

                        composable(EmpyrRoutes.BIRTHDAYS) {
                            BirthdayCenterScreen(
                                birthdaysState = birthdaysState,
                                timeZoneId = timeZoneId,
                                isRefreshing = isRefreshing,
                                onRefresh = viewModel::triggerRefresh,
                                onSendWish = viewModel::sendBirthdayWish,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(EmpyrRoutes.CALENDAR) {
                            CalendarScreen(
                                eventsState = eventsState,
                                birthdaysState = birthdaysState,
                                currentTimeZoneId = timeZoneId,
                                reminderMinutes = preferences.calendarReminderMinutes,
                                isRefreshing = isRefreshing,
                                onRefresh = viewModel::triggerRefresh,
                                onSelectTimeZone = viewModel::selectTimeZone,
                                onSelectReminderMinutes = viewModel::selectReminderMinutes,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(EmpyrRoutes.NOTIFICATIONS) {
                            NotificationsScreen(
                                notificationsState = notificationsState,
                                preferences = preferences,
                                isRefreshing = isRefreshing,
                                onRefresh = viewModel::triggerRefresh,
                                onMarkRead = viewModel::markNotificationRead,
                                onUpdatePreferences = viewModel::savePreferences,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = EmpyrRoutes.VERIFY,
                            arguments = listOf(navArgument("token") {
                                type = NavType.StringType
                                defaultValue = ""
                            })
                        ) { entry ->
                            val token = entry.arguments?.getString("token").orEmpty()
                            QrVerificationScreen(
                                initialToken = token,
                                onVerifyToken = viewModel::verifyToken,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // Private Messaging (STRICTLY approved members only)
                        composable(EmpyrRoutes.MESSAGES) {
                            if (!isApprovedMember) {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            } else {
                                MessagingInboxScreen(
                                    currentUserId = currentUserId,
                                            currentUserPhotoData = (profileState as? UiState.Success)?.data?.photoData,
                                    conversationsState = conversationsState,
                                    directoryMembers = (directoryState as? UiState.Success)?.data.orEmpty(),
                                    isRefreshing = isRefreshing,
                                    onRefresh = viewModel::triggerRefresh,
                                    onStartChatWithMember = { member ->
                                        viewModel.openOrCreateConversation(member) { convId ->
                                            navController.navigate(EmpyrRoutes.chat(convId))
                                        }
                                    },
                                    onOpenSelfConversation = {
                                        viewModel.openSelfConversation { convId ->
                                            navController.navigate(EmpyrRoutes.chat(convId))
                                        }
                                    },
                                    onCreateGroupChat = { name, photoB64, selected ->
                                        viewModel.createGroupConversation(name, photoB64, selected) { convId ->
                                            navController.navigate(EmpyrRoutes.chat(convId))
                                        }
                                    },
                                    onOpenConversation = { conv ->
                                        navController.navigate(EmpyrRoutes.chat(conv.id))
                                    },
                                    onOpenMemberProfile = { uid ->
                                        selectedMemberProfileUid = uid
                                    },
                                    onDeleteForSelf = viewModel::hideConversationForSelf,
                                    onArchive = viewModel::setConversationArchived,
                                    onPin = viewModel::setConversationPinned,
                                    onMarkRead = viewModel::markConversationRead,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }

                        composable(
                            route = EmpyrRoutes.CHAT,
                            arguments = listOf(navArgument("convId") { type = NavType.StringType })
                        ) { entry ->
                            if (!isApprovedMember) {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            } else {
                                val convId = entry.arguments?.getString("convId").orEmpty()
                                val cachedConv = (conversationsState as? UiState.Success)?.data?.firstOrNull { it.id == convId }
                                val fetchedConv by produceState<Conversation?>(initialValue = cachedConv, convId, cachedConv) {
                                    if (cachedConv != null) {
                                        value = cachedConv
                                    } else {
                                        value = viewModel.fetchConversation(convId)
                                    }
                                }
                                val activeConv = cachedConv ?: fetchedConv
                                if (activeConv != null) {
                                    ChatDetailScreen(
                                        conversation = activeConv,
                                        currentUserId = currentUserId,
                                        currentUserPhotoData = (profileState as? UiState.Success)?.data?.photoData,
                                        directoryMembers = (directoryState as? UiState.Success)?.data.orEmpty(),
                                        observeMessages = viewModel::observeMessages,
                                        observeMessagesLoaded = viewModel::observeMessagesLoaded,
                                        observeConversation = viewModel::observeConversation,
                                        onMarkRead = viewModel::markConversationRead,
                                        onSendContent = viewModel::sendChatContent,
                                        onLoadOlderMessages = viewModel::loadOlderMessages,
                                        onEditMessage = viewModel::editOwnChatMessage,
                                        onDeleteMessage = viewModel::deleteOwnChatMessage,
                                        isDeletingMessage = viewModel.isDeletingChatMessage,
                                        onUpdateGroupDetails = viewModel::updateGroupDetails,
                                        onAddGroupMembers = viewModel::addGroupMembers,
                                        onRemoveGroupMember = viewModel::removeGroupMember,
                                         onRemoveGroupMembers = viewModel::removeGroupMembers,
                                        onOpenMemberProfile = { uid ->
                                            selectedMemberProfileUid = uid
                                        },
                                        canManageGroupMembers = isAdmin || run {
                                            val profile = (profileState as? UiState.Success)?.data
                                            val leadershipLabels = setOf("FOUNDER", "CO-FOUNDER", "COMMANDER")
                                            profile?.role.equals("ADMIN", ignoreCase = true) ||
                                                profile?.position?.trim()?.uppercase() in leadershipLabels ||
                                                profile?.tier?.trim()?.uppercase() in leadershipLabels
                                        },
                                        isRefreshing = isRefreshing,
                                        onRefresh = viewModel::triggerRefresh,
                                        onBack = { navController.popBackStack() }
                                    )
                                } else {
                                    EmpyrLoadingBox("Opening conversation...")
                                }
                            }
                        }

                        composable(
                            route = EmpyrRoutes.MEMBER_PROFILE,
                            arguments = listOf(navArgument("memberUid") { type = NavType.StringType })
                        ) { entry ->
                            val memberUid = entry.arguments?.getString("memberUid").orEmpty()
                            LaunchedEffect(memberUid) {
                                selectedMemberProfileUid = memberUid
                                navController.popBackStack()
                            }
                        }

                        composable(
                            route = EmpyrRoutes.ADMIN,
                            arguments = listOf(navArgument("tab") {
                                type = NavType.StringType
                                defaultValue = "MEMBERS"
                            })
                        ) { entry ->
                            val tab = entry.arguments?.getString("tab") ?: "MEMBERS"
                            AdminConsoleScreen(
                                isAdmin = isAdmin,
                                isBusy = isBusy,
                                usersState = allUsersState,
                                starshipsState = starshipsState,
                                announcementsState = announcementsState,
                                eventsState = eventsState,
                                registrationsState = allRegsState,
                                recognitionsState = recognitionsState,
                                resourcesState = resourcesState,
                                initialTab = tab,
                                onUpdateMember = viewModel::adminUpdateMember,
                                onDeleteMember = viewModel::adminDeleteMember,
                                onSaveStarship = viewModel::adminSaveStarship,
                                onPublishAnnouncement = viewModel::adminPublishAnnouncement,
                                onDeleteAnnouncement = viewModel::adminDeleteAnnouncement,
                                onUpdateAnnouncement = viewModel::adminUpdateAnnouncement,
                                onCreateEvent = viewModel::adminCreateEvent,
                                onUpdateEventStatus = viewModel::adminUpdateEventStatus,
                                onUpdateEvent = viewModel::adminUpdateEvent,
                                onDeleteEvent = viewModel::adminDeleteEvent,
                                onCheckInRegistration = viewModel::checkInToEvent,
                                onCreateRecognition = viewModel::adminCreateRecognition,
                                onUpdateRecognition = viewModel::adminUpdateRecognition,
                                onDeleteRecognition = viewModel::adminDeleteRecognition,
                                onCreateResource = viewModel::adminCreateResource,
                                onUpdateResource = viewModel::adminUpdateResource,
                                onDeleteResource = viewModel::adminDeleteResource,
                                downloadPortalConfig = downloadPortalConfig,
                                onSaveDownloadPortal = viewModel::adminSaveDownloadPortalConfig,
                                onMessage = { msg -> shellScope.launch { snackbarHostState.showSnackbar(msg) } },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                    val selectedProfile = (directoryState as? UiState.Success)?.data
                        ?.firstOrNull { it.ownerUid == selectedMemberProfileUid }
                    if (selectedProfile != null) {
                        MemberProfilePopup(
                            member = selectedProfile,
                            onDismiss = { selectedMemberProfileUid = null },
                            onMessage = if (isApprovedMember && selectedProfile.ownerUid != currentUserId) {
                                {
                                    viewModel.openOrCreateConversation(selectedProfile) { convId ->
                                        navController.navigate(EmpyrRoutes.chat(convId))
                                    }
                                }
                            } else null
                        )
                    }
                    if (tabCoverAlpha > 0.001f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = tabCoverAlpha }
                                .background(cs.background)
                        )
                    }
                }
            }
        }
    }
}
