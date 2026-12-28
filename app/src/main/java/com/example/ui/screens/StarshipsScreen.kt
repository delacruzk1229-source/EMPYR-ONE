package com.example.ui.screens

import com.example.ui.theme.empyrBaseGoldTextColor

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Announcement
import com.example.data.DirectoryMember
import com.example.data.EmpyrEvent
import com.example.data.OFFICIAL_STARSHIP_NAME
import com.example.data.Starship
import com.example.data.UiState
import com.example.ui.components.AsyncBannerImage
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.MetallicEmblem3D
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.statusToneFor
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrWhite
import com.example.ui.theme.LocalEmpyrDarkTheme

/**
 * Displays the single official Starship: EMPYR INTERNATIONAL.
 * No multi-starship selector or dropdowns.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarshipsScreen(
    starshipsState: UiState<List<Starship>>,
    directoryState: UiState<List<DirectoryMember>>,
    announcementsState: UiState<List<Announcement>>,
    eventsState: UiState<List<EmpyrEvent>>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenEvents: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current

    val officialShip = (starshipsState as? UiState.Success)?.data?.firstOrNull()
    val members = (directoryState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty().take(3)
    val events = (eventsState as? UiState.Success)?.data.orEmpty().filter { it.status == "UPCOMING" }.take(3)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        EmpyrTopBar(
            title = "Starship Center",
            subtitle = OFFICIAL_STARSHIP_NAME
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Single Official Starship Hero Card with Exact Original Emblem
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(18.dp))
                    ) {
                        AsyncBannerImage(
                            resId = R.drawable.img_starship_banner,
                            contentDescription = OFFICIAL_STARSHIP_NAME,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(listOf(Color(0x55080808), Color(0xF0080808))))
                                .padding(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                MetallicEmblem3D(size = 86.dp, showLightSweep = true, ringWidth = 2.5.dp)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = OFFICIAL_STARSHIP_NAME,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = CinzelFontFamily,
                                        letterSpacing = 2.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = empyrGoldTextColor(),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "TOGETHER WE RISE.",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp),
                                    color = empyrPrimaryTextColor().copy(alpha = 0.9f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // Starship Details
                item {
                    EmpyrSurfaceCard(featured = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(label = "OFFICIAL STARSHIP", tone = StatusTone.GOLD)
                            StatusPill(label = officialShip?.status ?: "ACTIVE", tone = statusToneFor(officialShip?.status ?: "ACTIVE"))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = officialShip?.description?.takeIf { it.isNotBlank() }
                                ?: "The single official Starship of EMPYR INTERNATIONAL, uniting every approved member across one global community.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface
                        )
                        Spacer(Modifier.height(12.dp))
                        GoldHairlineDivider()
                        Spacer(Modifier.height(10.dp))
                        DetailInfoRow("Founder", officialShip?.commanderName?.ifBlank { "Administrator" } ?: "Administrator")
                        DetailInfoRow("Region", officialShip?.region?.ifBlank { "International" } ?: "International")
                        DetailInfoRow("Approved Members", members.size.toString())
                    }
                }

                // Recent Starship Announcements
                item {
                    SectionHeader(
                        title = "Announcements",
                        actionLabel = "View All",
                        onAction = onOpenAnnouncements
                    )
                }
                if (announcements.isEmpty()) {
                    item {
                        EmpyrSurfaceCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Campaign, contentDescription = null, tint = empyrBaseGoldTextColor(), modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text("No official announcements available.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    items(announcements, key = { it.id }) { ann ->
                        EmpyrSurfaceCard(onClick = onOpenAnnouncements) {
                            Text(ann.title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(ann.body, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Upcoming Starship Activities
                item {
                    SectionHeader(
                        title = "Upcoming Activities",
                        actionLabel = "View All",
                        onAction = onOpenEvents
                    )
                }
                if (events.isEmpty()) {
                    item {
                        EmpyrSurfaceCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Event, contentDescription = null, tint = empyrBaseGoldTextColor(), modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text("No upcoming activities scheduled yet.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    items(events, key = { it.id }) { evt ->
                        EmpyrSurfaceCard(onClick = onOpenEvents) {
                            Text(evt.title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Spacer(Modifier.height(2.dp))
                            Text("${evt.dateLabel} • ${evt.timeLabel} • ${evt.location}", style = MaterialTheme.typography.bodySmall, color = if (dark) EmpyrGoldBright else cs.primary)
                        }
                    }
                }

                // Approved Members Roster
                item {
                    SectionHeader(title = "Approved Members (${members.size})")
                }
                if (members.isEmpty()) {
                    item {
                        EmpyrEmptyState(
                            icon = Icons.Default.Groups,
                            title = "No Approved Members Yet",
                            description = "Approved members of $OFFICIAL_STARSHIP_NAME will appear here."
                        )
                    }
                } else {
                    items(members, key = { it.id }) { member ->
                        EmpyrSurfaceCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MemberAvatarBadge(
                                    initials = member.avatarInitials,
                                    size = 46.dp,
                                    highlightGold = member.tier in setOf("FOUNDER", "CO-FOUNDER", "COMMANDER", "ADMIN"),
                                    photoData = member.photoData
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.publicScreenName, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                    Text("${member.position} • ${member.memberId}", style = MaterialTheme.typography.bodySmall, color = if (dark) EmpyrGoldBright else cs.primary)
                                }
                                StatusPill(label = member.tier, tone = statusToneFor(member.tier))
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
fun StarshipDetailScreen(
    starship: Starship?,
    members: List<DirectoryMember>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    StarshipsScreen(
        starshipsState = UiState.Success(listOfNotNull(starship)),
        directoryState = UiState.Success(members),
        announcementsState = UiState.Success(emptyList()),
        eventsState = UiState.Success(emptyList()),
        isRefreshing = false,
        onRefresh = {},
        onOpenAnnouncements = onBack,
        onOpenEvents = onBack
    )
}
