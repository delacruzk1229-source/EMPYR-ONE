package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DirectoryMember
import com.example.data.Recognition
import com.example.data.UiState
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrLoadingBox
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrDivider
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrGoldDeep
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrWhite

@Composable
fun RecognitionScreen(
    recognitionsState: UiState<List<Recognition>>,
    directoryMembers: List<DirectoryMember> = emptyList(),
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val categories = listOf("ALL", "LEGACY", "LEADERSHIP", "EXCELLENCE", "INNOVATION", "SERVICE")
    var selectedCategory by remember { mutableStateOf("ALL") }

    val list = (recognitionsState as? UiState.Success)?.data.orEmpty()
    val filtered by remember(list, selectedCategory) {
        derivedStateOf {
            if (selectedCategory == "ALL") list else list.filter { it.category == selectedCategory }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian)
    ) {
        EmpyrTopBar(
            title = "Recognition Center",
            subtitle = "Hall of distinction & laureate honors",
            onBack = onBack
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category },
                    label = { Text(category) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = EmpyrCard,
                        labelColor = empyrSecondaryTextColor(),
                        selectedContainerColor = EmpyrGoldContainer,
                        selectedLabelColor = empyrGoldTextColor()
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedCategory == category,
                        borderColor = EmpyrDivider,
                        selectedBorderColor = EmpyrGold
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        when (recognitionsState) {
            is UiState.Loading -> EmpyrLoadingBox("Loading honors ledger...")
            is UiState.Error -> EmpyrErrorBanner(recognitionsState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    EmpyrEmptyState(
                        icon = Icons.Default.WorkspacePremium,
                        title = "No Honors Listed",
                        description = "Conferred distinctions and commendations will appear here."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(filtered, key = { it.id }) { honor ->
                            val medallionIcon = when (honor.category) {
                                "LEGACY" -> Icons.Default.EmojiEvents
                                "SERVICE" -> Icons.Default.MilitaryTech
                                else -> Icons.Default.WorkspacePremium
                            }
                            EmpyrSurfaceCard(featured = honor.category == "LEGACY") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(EmpyrGoldBright, EmpyrGoldDeep)))
                                            .border(1.5.dp, EmpyrGoldBright, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(medallionIcon, contentDescription = null, tint = EmpyrObsidian, modifier = Modifier.size(28.dp))
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusPill(label = honor.category, tone = StatusTone.GOLD)
                                            StatusPill(label = honor.seasonLabel, tone = StatusTone.NEUTRAL)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = honor.awardTitle.uppercase(),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = CinzelFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = empyrGoldTextColor()
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                val recipient = directoryMembers.firstOrNull {
                                    it.memberId.equals(honor.recipientMemberId, ignoreCase = true) ||
                                        it.publicScreenName.equals(honor.recipientName, ignoreCase = true)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    MemberAvatarBadge(
                                        initials = recipient?.avatarInitials ?: honor.recipientName.take(2),
                                        photoData = recipient?.photoData,
                                        size = 44.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(honor.recipientName, style = MaterialTheme.typography.titleLarge, color = empyrPrimaryTextColor())
                                }
                                Text(
                                    text = "${honor.starshipName} • ${honor.recipientMemberId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = empyrIvoryTextColor().copy(alpha = 0.8f)
                                )
                                Spacer(Modifier.height(10.dp))
                                GoldHairlineDivider()
                                Spacer(Modifier.height(10.dp))
                                Text(honor.citation, style = MaterialTheme.typography.bodyMedium, color = empyrSecondaryTextColor())
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}
