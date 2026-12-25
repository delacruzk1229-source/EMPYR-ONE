package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Announcement
import com.example.data.DirectoryMember
import com.example.data.EmpyrEvent
import com.example.data.Recognition
import com.example.data.Starship
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AsyncBannerImage
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.statusToneFor
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrDivider
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrHeroOverlay
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrWhite

@Composable
fun DashboardScreen(
    profileState: UiState<UserProfile?>,
    isAdmin: Boolean,
    starshipsState: UiState<List<Starship>>,
    directoryState: UiState<List<DirectoryMember>>,
    announcementsState: UiState<List<Announcement>>,
    eventsState: UiState<List<EmpyrEvent>>,
    recognitionsState: UiState<List<Recognition>>,
    onOpenDirectory: () -> Unit,
    onOpenStarships: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenEvents: () -> Unit,
    onOpenRecognitions: () -> Unit,
    onOpenResources: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAdmin: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val starships = (starshipsState as? UiState.Success)?.data.orEmpty()
    val members = (directoryState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val recognitions = (recognitionsState as? UiState.Success)?.data.orEmpty()

    val pinnedAnnouncement = announcements.firstOrNull { it.pinned } ?: announcements.firstOrNull()
    val featuredEvent = events.firstOrNull { it.status == "UPCOMING" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Brand Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AsyncBannerImage(
                        resId = R.drawable.ic_empyr_crest,
                        contentDescription = "EMPYR official logo",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(1.dp, EmpyrGold.copy(alpha = 0.55f), CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "EMPYR ONE",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = CinzelFontFamily,
                                letterSpacing = 2.4.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EmpyrGoldBright
                        )
                        Text(
                            text = "EMPYR INTERNATIONAL",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                            color = EmpyrGraySecondary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpenProfile)
                        .testTag("dashboard_avatar_button")
                ) {
                    MemberAvatarBadge(
                        initials = profile?.avatarInitials ?: "EM",
                        size = 48.dp,
                        highlightGold = isAdmin
                    )
                }
            }
        }

        // Personalized Hero Welcome Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(listOf(EmpyrGoldBright.copy(alpha = 0.7f), EmpyrDivider)),
                        shape = RoundedCornerShape(20.dp)
                    )
            ) {
                AsyncBannerImage(
                    resId = R.drawable.img_empyr_hero,
                    contentDescription = "EMPYR headquarters hero",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(EmpyrHeroOverlay)
                        .padding(20.dp)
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
                                label = if (isAdmin) "Executive Admin" else (profile?.tier ?: "Member"),
                                tone = StatusTone.GOLD
                            )
                            StatusPill(
                                label = profile?.membershipStatus ?: "ACTIVE",
                                tone = statusToneFor(profile?.membershipStatus ?: "ACTIVE")
                            )
                        }
                        Column {
                            Text(
                                text = "WELCOME BACK,",
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                                color = EmpyrGoldBright
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = profile?.displayName?.ifBlank { "Member" } ?: "EMPYR Member",
                                style = MaterialTheme.typography.displayMedium.copy(fontSize = 24.sp),
                                color = EmpyrWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${profile?.position ?: "Registered Fellow"} • ${profile?.starshipName ?: "EMPYR Fleet"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmpyrIvory.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Organization KPI Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile("Members", members.size.toString(), Modifier.weight(1f), onOpenDirectory)
                MetricTile("Starships", starships.size.toString(), Modifier.weight(1f), onOpenStarships)
                MetricTile("Events", events.count { it.status == "UPCOMING" }.toString(), Modifier.weight(1f), onOpenEvents)
                MetricTile("Honors", recognitions.size.toString(), Modifier.weight(1f), onOpenRecognitions)
            }
        }

        // Executive Admin Banner (Only for Admin Role)
        if (isAdmin) {
            item {
                EmpyrSurfaceCard(
                    featured = true,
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
                                .border(1.dp, EmpyrGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = EmpyrGoldBright, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ADMINISTRATOR COMMAND",
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                                color = EmpyrGoldBright
                            )
                            Text(
                                text = "Approve members, edit Starships, publish notices & review audit logs",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmpyrGraySecondary
                            )
                        }
                    }
                }
            }
        }

        // Quick Access Module Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Executive Modules")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAccessTile("Announcements", Icons.Default.Campaign, onOpenAnnouncements, Modifier.weight(1f).testTag("quick_announcements"))
                    QuickAccessTile("Recognition", Icons.Default.WorkspacePremium, onOpenRecognitions, Modifier.weight(1f).testTag("quick_recognition"))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAccessTile("Resources", Icons.Default.FolderCopy, onOpenResources, Modifier.weight(1f).testTag("quick_resources"))
                    QuickAccessTile("Digital Card", Icons.Default.Badge, onOpenProfile, Modifier.weight(1f).testTag("quick_digital_card"))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAccessTile("Directory", Icons.Default.Groups, onOpenDirectory, Modifier.weight(1f).testTag("quick_directory"))
                    QuickAccessTile("Starships", Icons.Default.RocketLaunch, onOpenStarships, Modifier.weight(1f).testTag("quick_starships"))
                }
            }
        }

        // Pinned Executive Directive
        pinnedAnnouncement?.let { notice ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Executive Directive",
                        actionLabel = "All Notices",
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PushPin, contentDescription = null, tint = EmpyrGoldBright, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                StatusPill(label = notice.priority, tone = statusToneFor(notice.priority))
                            }
                            Text(notice.publishedLabel, style = MaterialTheme.typography.labelSmall, color = EmpyrGraySecondary)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(notice.title, style = MaterialTheme.typography.titleLarge, color = EmpyrWhite)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = notice.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmpyrGraySecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(12.dp))
                        GoldHairlineDivider()
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "${notice.authorName} • ${notice.authorRole}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmpyrGoldBright
                        )
                    }
                }
            }
        }

        // Featured Upcoming Summit
        featuredEvent?.let { evt ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Upcoming Convocation",
                        actionLabel = "Calendar",
                        onAction = onOpenEvents
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenEvents)
                            .testTag("dashboard_featured_event"),
                        shape = RoundedCornerShape(18.dp),
                        color = EmpyrCard,
                        border = BorderStroke(1.dp, EmpyrDivider)
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(132.dp)
                            ) {
                                AsyncBannerImage(
                                    resId = R.drawable.img_empyr_summit,
                                    contentDescription = "EMPYR summit venue",
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(listOf(Color(0x220B0B0B), Color(0xEE171717)))
                                        )
                                        .padding(14.dp)
                                ) {
                                    StatusPill(
                                        label = evt.category,
                                        tone = StatusTone.GOLD,
                                        modifier = Modifier.align(Alignment.TopStart)
                                    )
                                    Text(
                                        text = "${evt.dateLabel} • ${evt.timeLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmpyrGoldBright,
                                        modifier = Modifier.align(Alignment.BottomStart)
                                    )
                                }
                            }
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(evt.title, style = MaterialTheme.typography.titleLarge, color = EmpyrWhite)
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Event, contentDescription = null, tint = EmpyrGold, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(evt.location, style = MaterialTheme.typography.bodySmall, color = EmpyrGraySecondary)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${evt.registeredCount}/${evt.capacity} Confirmed",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmpyrIvory
                                    )
                                    StatusPill(label = evt.dressCode, tone = StatusTone.NEUTRAL)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Additional Recent Updates
        if (announcements.size > 1) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Recent Organization Updates")
                    announcements.drop(1).take(2).forEach { ann ->
                        EmpyrSurfaceCard(onClick = onOpenAnnouncements) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(label = ann.category, tone = StatusTone.NEUTRAL)
                                Text(ann.publishedLabel, style = MaterialTheme.typography.labelSmall, color = EmpyrGraySecondary)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(ann.title, style = MaterialTheme.typography.titleMedium, color = EmpyrWhite)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                ann.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = EmpyrGraySecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = EmpyrCard,
        border = BorderStroke(1.dp, EmpyrDivider)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge.copy(fontFamily = CinzelFontFamily),
                color = EmpyrGoldBright
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                color = EmpyrGraySecondary,
                maxLines = 1
            )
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
    Surface(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = EmpyrCard,
        border = BorderStroke(1.dp, EmpyrDivider)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(EmpyrGoldContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = EmpyrGoldBright, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = EmpyrIvory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
