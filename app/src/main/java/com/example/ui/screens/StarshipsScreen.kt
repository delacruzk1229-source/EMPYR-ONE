package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DirectoryMember
import com.example.data.Starship
import com.example.data.UiState
import com.example.ui.components.AsyncBannerImage
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrLoadingBox
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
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
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrWhite

@Composable
fun StarshipsScreen(
    starshipsState: UiState<List<Starship>>,
    directoryState: UiState<List<DirectoryMember>>,
    onSelectStarship: (String) -> Unit
) {
    val members = (directoryState as? UiState.Success)?.data.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian)
    ) {
        EmpyrTopBar(
            title = "Starship Fleet",
            subtitle = "Dedicated charters & global divisions"
        )

        when (starshipsState) {
            is UiState.Loading -> EmpyrLoadingBox("Loading Starship fleet...")
            is UiState.Error -> EmpyrErrorBanner(starshipsState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                val ships = starshipsState.data
                if (ships.isEmpty()) {
                    EmpyrEmptyState(
                        icon = Icons.Default.RocketLaunch,
                        title = "No Starships Chartered",
                        description = "Official Starships will appear here once provisioned by an administrator."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Flagship banner
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            ) {
                                AsyncBannerImage(
                                    resId = R.drawable.img_starship_banner,
                                    contentDescription = "EMPYR flagship starship",
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(listOf(Color(0x200B0B0B), Color(0xE80B0B0B)))
                                        )
                                        .padding(18.dp)
                                ) {
                                    Column(modifier = Modifier.align(Alignment.BottomStart)) {
                                        Text(
                                            text = "GLOBAL CONSTELLATION",
                                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                                            color = EmpyrGoldBright
                                        )
                                        val shipWord = if (ships.size == 1) "Active Starship" else "Active Starships"
                                        val totalFellows = ships.sumOf { it.memberCount }
                                        val fellowWord = if (totalFellows == 1L) "Affiliated Fellow" else "Affiliated Fellows"
                                        Text(
                                            text = "${ships.size} $shipWord • $totalFellows $fellowWord",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = EmpyrWhite
                                        )
                                    }
                                }
                            }
                        }

                        items(ships, key = { it.id }) { ship ->
                            val rosterCount = members.count { it.starshipId == ship.id }
                            EmpyrSurfaceCard(
                                featured = ship.code == "EMP-01",
                                onClick = { onSelectStarship(ship.id) },
                                modifier = Modifier.testTag("starship_card_${ship.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(label = ship.code, tone = StatusTone.GOLD)
                                    StatusPill(label = ship.status, tone = statusToneFor(ship.status))
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = ship.name.uppercase(),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = CinzelFontFamily,
                                        letterSpacing = 1.4.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EmpyrIvory
                                )
                                if (ship.motto.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "\"${ship.motto}\"",
                                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                        color = EmpyrGoldBright
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = ship.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = EmpyrGraySecondary,
                                    maxLines = 2,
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
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Shield, contentDescription = null, tint = EmpyrGold, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(ship.commanderName, style = MaterialTheme.typography.labelLarge, color = EmpyrWhite)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Groups, contentDescription = null, tint = EmpyrGraySecondary, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("${ship.memberCount} (${rosterCount} listed)", style = MaterialTheme.typography.bodySmall, color = EmpyrGraySecondary)
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian)
    ) {
        EmpyrTopBar(
            title = starship?.name ?: "Starship",
            subtitle = starship?.code ?: "Charter Profile",
            onBack = onBack
        )

        if (starship == null) {
            EmpyrEmptyState(
                icon = Icons.Default.RocketLaunch,
                title = "Starship Not Found",
                description = "This Starship charter may have been updated or archived.",
                actionLabel = "Back to Fleet",
                onAction = onBack
            )
            return
        }

        val assigned = members.filter { it.starshipId == starship.id }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    AsyncBannerImage(
                        resId = R.drawable.img_starship_banner,
                        contentDescription = starship.name,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color(0x180B0B0B), Color(0xF00B0B0B))))
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.TopStart),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill(label = starship.code, tone = StatusTone.GOLD)
                            StatusPill(label = starship.status, tone = statusToneFor(starship.status))
                        }
                        Column(modifier = Modifier.align(Alignment.BottomStart)) {
                            Text(
                                text = starship.name.uppercase(),
                                style = MaterialTheme.typography.displayMedium.copy(fontFamily = CinzelFontFamily),
                                color = EmpyrWhite
                            )
                            Text(
                                text = "\"${starship.motto}\"",
                                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                color = EmpyrGoldBright
                            )
                        }
                    }
                }
            }

            item {
                EmpyrSurfaceCard(featured = true) {
                    SectionHeader(title = "Charter Identity")
                    Spacer(Modifier.height(8.dp))
                    Text(starship.description, style = MaterialTheme.typography.bodyMedium, color = EmpyrIvory)
                    Spacer(Modifier.height(14.dp))
                    GoldHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    DetailInfoRow("Commanding Officer", starship.commanderName)
                    DetailInfoRow("Region", starship.region)
                    DetailInfoRow("Headquarters", starship.headquarters)
                    DetailInfoRow("Specialty", starship.specialty)
                    DetailInfoRow("Chartered", starship.foundedYear.toString())
                    DetailInfoRow("Total Strength", "${starship.memberCount} ${if (starship.memberCount == 1L) "Member" else "Members"}")
                }
            }

            item {
                SectionHeader(title = "Official Roster (${assigned.size})")
            }

            if (assigned.isEmpty()) {
                item {
                    EmpyrEmptyState(
                        icon = Icons.Default.Groups,
                        title = "No Published Members",
                        description = "Directory profiles affiliated with ${starship.name} will appear here."
                    )
                }
            } else {
                items(assigned, key = { it.id }) { member ->
                    EmpyrSurfaceCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MemberAvatarBadge(initials = member.avatarInitials, size = 46.dp, highlightGold = member.tier == "FOUNDER")
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(member.fullName, style = MaterialTheme.typography.titleMedium, color = EmpyrWhite)
                                Text("${member.position} • ${member.memberId}", style = MaterialTheme.typography.bodySmall, color = EmpyrGoldBright)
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
