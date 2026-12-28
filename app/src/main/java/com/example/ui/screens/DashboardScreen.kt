package com.example.ui.screens

import com.example.ui.theme.empyrBaseGoldTextColor

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Announcement
import com.example.data.DirectoryMember
import com.example.data.EmpyrEvent
import com.example.data.EmpyrNotification
import com.example.data.OFFICIAL_STARSHIP_NAME
import com.example.data.Recognition
import com.example.data.Starship
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AsyncBannerImage
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.MetallicEmblem3D
import com.example.ui.components.MetallicShimmerText
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.statusToneFor
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrMetallicSurfaceGradient
import com.example.ui.theme.EmpyrSilverBevelGradient
import com.example.ui.theme.EmpyrSilverDark
import com.example.ui.theme.EmpyrSilverLight
import com.example.ui.theme.EmpyrWhite
import com.example.ui.theme.LocalEmpyrDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    profileState: UiState<UserProfile?>,
    isAdmin: Boolean,
    isApprovedMember: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    starshipsState: UiState<List<Starship>>,
    directoryState: UiState<List<DirectoryMember>>,
    announcementsState: UiState<List<Announcement>>,
    eventsState: UiState<List<EmpyrEvent>>,
    recognitionsState: UiState<List<Recognition>>,
    notificationsState: UiState<List<EmpyrNotification>>,
    unreadMessagesCount: Int = 0,
    fallbackDisplayName: String? = null,
    onOpenDirectory: () -> Unit,
    onOpenStarships: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenBirthdays: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenEvents: () -> Unit,
    onOpenRecognitions: () -> Unit,
    onOpenResources: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAdmin: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    val welcomeSmoke by rememberInfiniteTransition(label = "home_welcome_smoke").animateFloat(
        initialValue = -0.25f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "home_welcome_smoke_offset"
    )
    val welcomeSmokeDrift by rememberInfiniteTransition(label = "home_welcome_smoke_drift").animateFloat(
        initialValue = 1.15f,
        targetValue = -0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 23000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "home_welcome_smoke_drift_offset"
    )
    val welcomeShine by rememberInfiniteTransition(label = "home_welcome_shine").animateFloat(
        initialValue = -0.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "home_welcome_shine_offset"
    )

    val profile = (profileState as? UiState.Success)?.data
    val welcomeMemberName = remember(profile, fallbackDisplayName) {
        val fromProfile = profile?.let { p ->
            p.empyrScreenName?.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
                ?: p.fullName?.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
                ?: p.displayName.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
                ?: p.username?.takeIf { it.isNotBlank() }
                ?: p.email?.substringBefore("@")
                    ?.replace(".", " ")
                    ?.split(" ")
                    ?.filter { it.isNotBlank() }
                    ?.joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
                    ?.takeIf { it.isNotBlank() }
        }
        fromProfile
            ?: fallbackDisplayName?.takeIf { it.isNotBlank() && !it.equals("EMPYR Member", ignoreCase = true) }
            ?: "Member"
    }
    val members = (directoryState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val recognitions = (recognitionsState as? UiState.Success)?.data.orEmpty()
    val unreadNotifs = (notificationsState as? UiState.Success)?.data.orEmpty().count { !it.read }

    val activeMembersCount = members.count { it.status.equals("ACTIVE", ignoreCase = true) }
    val upcomingEventsCount = events.count { it.status == "UPCOMING" }
    val pinnedAnnouncement = announcements.firstOrNull { it.pinned } ?: announcements.firstOrNull()
    val featuredEvent = events.firstOrNull { it.status == "UPCOMING" }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Brand Header Row with Original Emblem, Notifications & Profile
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        MetallicEmblem3D(size = 44.dp, showLightSweep = false, ringWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "EMPYR CONNECT",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = CinzelFontFamily,
                                    fontSize = 17.sp,
                                    letterSpacing = 1.4.sp,
                                    fontWeight = FontWeight.Black
                                ),
                                color = if (dark) EmpyrGoldBright else cs.primary,
                                maxLines = 1
                            )
                            MetallicShimmerText(
                                text = OFFICIAL_STARSHIP_NAME,
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                                maxLines = 1,
                                durationMillis = 4400
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            IconButton(
                                onClick = onOpenNotifications,
                                modifier = Modifier
                                    .shadow(if (dark) 4.dp else 1.dp, CircleShape)
                                    .clip(CircleShape)
                                    .background(cs.surface)
                                    .border(1.dp, EmpyrGold.copy(alpha = 0.45f), CircleShape)
                                    .testTag("dashboard_notifications_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Notifications",
                                    tint = if (dark) EmpyrGoldBright else cs.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (unreadNotifs > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(EmpyrGoldBright)
                                        .border(1.dp, cs.background, CircleShape)
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenProfile)
                                .testTag("dashboard_avatar_button")
                        ) {
                            MemberAvatarBadge(
                                initials = profile?.avatarInitials ?: "EC",
                                size = 48.dp,
                                highlightGold = isAdmin,
                                photoData = profile?.photoData
                            )
                        }
                    }
                }
            }

            // Personalized Welcome Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .shadow(
                            elevation = if (dark) 12.dp else 4.dp,
                            shape = RoundedCornerShape(20.dp),
                            ambientColor = EmpyrGold.copy(alpha = 0.25f)
                        )
                        .clip(RoundedCornerShape(20.dp))
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(EmpyrGoldBright.copy(alpha = 0.8f), EmpyrSilverDark.copy(alpha = 0.4f), EmpyrGold.copy(alpha = 0.35f))
                            ),
                            shape = RoundedCornerShape(20.dp)
                        )
                ) {
                    AsyncBannerImage(
                        resId = R.drawable.img_empyr_hero,
                        contentDescription = "EMPYR black and gold flowing welcome card background",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.04f
                                scaleY = 1.04f
                                translationX = (welcomeSmoke - 0.5f) * 8.dp.toPx()
                                translationY = (welcomeSmokeDrift - 0.5f) * 4.dp.toPx()
                            }
                    )
                    // The supplied artwork stays clean; only a very light overlay protects text contrast.
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color(0x1A050505))
                    )
                    // Bright gold-white sweep with blurred, feathered horizontal edges.
                    // The full-card gradient avoids a hard-edged vertical shine strip.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = (welcomeShine - 0.5f) * size.width * 1.7f
                            }
                            .background(
                                Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.00f to Color.Transparent,
                                        0.34f to Color.Transparent,
                                        0.44f to Color(0x18FFE6A0),
                                        0.49f to Color(0x55FFF8E8),
                                        0.52f to Color(0x44FFE3A0),
                                        0.58f to Color(0x18FFD36A),
                                        0.68f to Color.Transparent,
                                        1.00f to Color.Transparent
                                    )
                                )
                            )
                            .blur(24.dp)
                    )
                    Box(
                        modifier = Modifier.fillMaxSize().padding(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    label = if (isAdmin) "Admin" else (profile?.tier ?: "Member"),
                                    tone = StatusTone.GOLD
                                )
                                StatusPill(
                                    label = profile?.membershipStatus ?: "PENDING",
                                    tone = statusToneFor(profile?.membershipStatus ?: "PENDING")
                                )
                            }
                            Column {
                                Text(
                                    text = "WELCOME BACK,",
                                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                                    color = empyrGoldTextColor()
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = welcomeMemberName,
                                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 24.sp),
                                    color = EmpyrWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${profile?.position ?: "Member"} • $OFFICIAL_STARSHIP_NAME",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmpyrSilverLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Overview Stats
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Overview")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile("Members", members.size.toString(), Modifier.weight(1f), onOpenDirectory)
                        MetricTile("Active", activeMembersCount.toString(), Modifier.weight(1f), onOpenDirectory)
                        MetricTile("Events", upcomingEventsCount.toString(), Modifier.weight(1f), onOpenEvents)
                    }
                }
            }

            // Admin Shortcut
            if (isAdmin) {
                item {
                    EmpyrSurfaceCard(
                        featured = false,
                        goldAccent = true,
                        onClick = onOpenAdmin,
                        modifier = Modifier.testTag("dashboard_admin_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EmpyrGoldContainer)
                                    .border(1.dp, EmpyrGold.copy(alpha = 0.65f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = empyrGoldTextColor(), modifier = Modifier.size(26.dp))
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ADMIN CONSOLE",
                                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                                    color = if (dark) EmpyrGoldBright else cs.primary
                                )
                                Text(
                                    text = "Manage members, announcements, events & activity logs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Quick Access (Messages strictly hidden for Pending applicants)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Quick Access")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickAccessTile("Community", Icons.Default.PhotoLibrary, onOpenCommunity, Modifier.weight(1f).testTag("quick_community"))
                        QuickAccessTile("Calendar", Icons.Default.CalendarMonth, onOpenCalendar, Modifier.weight(1f).testTag("quick_calendar"))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickAccessTile("Announcements", Icons.Default.Campaign, onOpenAnnouncements, Modifier.weight(1f).testTag("quick_announcements"))
                        QuickAccessTile("Birthdays", Icons.Default.Cake, onOpenBirthdays, Modifier.weight(1f).testTag("quick_birthdays"))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickAccessTile("Members", Icons.Default.Groups, onOpenDirectory, Modifier.weight(1f).testTag("quick_directory"))
                        QuickAccessTile("Starship", Icons.Default.RocketLaunch, onOpenStarships, Modifier.weight(1f).testTag("quick_starships"))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickAccessTile("Events", Icons.Default.Event, onOpenEvents, Modifier.weight(1f).testTag("quick_events"))
                        QuickAccessTile("Recognition", Icons.Default.WorkspacePremium, onOpenRecognitions, Modifier.weight(1f).testTag("quick_recognition"))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickAccessTile("Resources", Icons.Default.FolderCopy, onOpenResources, Modifier.weight(1f).testTag("quick_resources"))
                        if (isApprovedMember) {
                            QuickAccessTile("Messages", Icons.Default.ChatBubble, onOpenMessages, Modifier.weight(1f).testTag("quick_messages"))
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Latest Announcement
            pinnedAnnouncement?.let { notice ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "Latest Announcement",
                            actionLabel = "View All",
                            onAction = onOpenAnnouncements
                        )
                        EmpyrSurfaceCard(
                            featured = true,
                            onClick = onOpenAnnouncements,
                            modifier = Modifier.testTag("dashboard_pinned_announcement")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.PushPin, contentDescription = null, tint = empyrGoldTextColor(), modifier = Modifier.size(15.dp))
                                    StatusPill(label = notice.category, tone = statusToneFor(notice.priority))
                                }
                                Text(notice.publishedLabel, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(notice.title, style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = notice.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(12.dp))
                            GoldHairlineDivider()
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${notice.authorName} • ${notice.authorRole}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "READ MORE",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (dark) EmpyrGoldBright else cs.primary
                                )
                            }
                        }
                    }
                }
            }

            // Upcoming Event
            featuredEvent?.let { evt ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "Upcoming Event",
                            actionLabel = "Calendar",
                            onAction = onOpenCalendar
                        )
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(if (dark) 10.dp else 3.dp, RoundedCornerShape(18.dp))
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(onClick = onOpenEvents)
                                .testTag("dashboard_featured_event"),
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surface,
                            border = BorderStroke(1.dp, if (dark) EmpyrSilverBevelGradient else Brush.linearGradient(listOf(EmpyrGold.copy(alpha = 0.4f), cs.outlineVariant)))
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(136.dp)
                                ) {
                                    AsyncBannerImage(
                                        resId = R.drawable.img_empyr_summit,
                                        contentDescription = "EMPYR event banner",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Brush.verticalGradient(listOf(Color(0x22080808), Color(0xF0191919))))
                                            .padding(14.dp)
                                    ) {
                                        StatusPill(label = evt.category, tone = StatusTone.GOLD, modifier = Modifier.align(Alignment.TopStart))
                                        Text(
                                            text = "${evt.dateLabel} • ${evt.timeLabel}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = empyrGoldTextColor(),
                                            modifier = Modifier.align(Alignment.BottomStart)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(evt.title, style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                                    Spacer(Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Event, contentDescription = null, tint = empyrBaseGoldTextColor(), modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(evt.location, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${evt.registeredCount}/${evt.capacity} Going",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.onSurface
                                        )
                                        StatusPill(label = evt.dressCode, tone = StatusTone.NEUTRAL)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Recognition
            recognitions.firstOrNull()?.let { rec ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = "Recent Recognition", actionLabel = "View All", onAction = onOpenRecognitions)
                        EmpyrSurfaceCard(onClick = onOpenRecognitions) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = empyrGoldTextColor(), modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.awardTitle, style = MaterialTheme.typography.titleSmall, color = if (dark) EmpyrGoldBright else cs.primary)
                                    Text("Awarded to ${rec.recipientName} • ${rec.seasonLabel}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Branded Footer (exact new tagline, non-italic)
            item {
                Spacer(Modifier.height(6.dp))
                GoldHairlineDivider()
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "TOGETHER WE RISE.\nPowered by EMPYR INTERNATIONAL.",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp, lineHeight = 16.sp),
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(stiffness = 800f, dampingRatio = 0.7f),
        label = "metric_press"
    )

    Surface(
        modifier = modifier
            .heightIn(min = 62.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (dark) 6.dp else 2.dp, RoundedCornerShape(14.dp), ambientColor = EmpyrGold.copy(alpha = 0.16f))
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = empyrGoldTextColor().copy(alpha = 0.25f)),
                onClick = onClick
            ),
        shape = RoundedCornerShape(14.dp),
        color = if (dark) Color(0xFF100D08) else cs.surface,
        border = BorderStroke(
            1.dp,
            if (dark) Brush.linearGradient(listOf(EmpyrGoldBright.copy(alpha = 0.88f), EmpyrGold.copy(alpha = 0.72f), EmpyrSilverDark.copy(alpha = 0.42f)))
            else Brush.linearGradient(listOf(EmpyrGold.copy(alpha = 0.62f), EmpyrGoldBright.copy(alpha = 0.32f), cs.outlineVariant))
        )
    ) {
        Box(
            modifier = if (dark) Modifier.background(EmpyrMetallicSurfaceGradient) else Modifier.background(cs.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = CinzelFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (dark) EmpyrGoldBright else cs.primary,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.7.sp),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickAccessTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressY by animateFloatAsState(
        targetValue = if (pressed) 2f else 0f,
        animationSpec = spring(stiffness = 800f, dampingRatio = 0.7f),
        label = "quick_press"
    )

    Surface(
        modifier = modifier
            .heightIn(min = 64.dp)
            .graphicsLayer { translationY = pressY * density }
            .shadow(if (dark) 5.dp else 2.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = empyrGoldTextColor().copy(alpha = 0.25f)),
                onClick = onClick
            ),
        shape = RoundedCornerShape(14.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, if (dark) Brush.linearGradient(listOf(EmpyrSilverLight.copy(alpha = 0.25f), cs.outlineVariant)) else Brush.linearGradient(listOf(EmpyrGold.copy(alpha = 0.35f), cs.outlineVariant)))
    ) {
        Box(
            modifier = if (dark) Modifier.background(EmpyrMetallicSurfaceGradient) else Modifier.background(cs.surface)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (dark) EmpyrGoldContainer else cs.primaryContainer)
                        .border(0.75.dp, EmpyrGold.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = if (dark) EmpyrGoldBright else cs.primary, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (dark) EmpyrIvory else cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
