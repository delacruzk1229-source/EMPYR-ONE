package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DirectoryMember
import com.example.data.Starship
import com.example.data.UiState
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrLoadingBox
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.statusToneFor
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrDivider
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectoryScreen(
    directoryState: UiState<List<DirectoryMember>>,
    starshipsState: UiState<List<Starship>>
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStarshipId by remember { mutableStateOf("ALL") }
    var selectedStatus by remember { mutableStateOf("ALL") }
    var selectedMember by remember { mutableStateOf<DirectoryMember?>(null) }

    val statusOptions = listOf("ALL", "ACTIVE", "PENDING", "SUSPENDED")
    val starships = (starshipsState as? UiState.Success)?.data.orEmpty()
    val members = (directoryState as? UiState.Success)?.data.orEmpty()

    val filteredMembers by remember(members, searchQuery, selectedStarshipId, selectedStatus) {
        derivedStateOf {
            members.filter { m ->
                val matchesShip = selectedStarshipId == "ALL" || m.starshipId == selectedStarshipId
                val matchesStatus = selectedStatus == "ALL" || m.status.equals(selectedStatus, ignoreCase = true)
                val q = searchQuery.trim().lowercase()
                val matchesQuery = q.isEmpty() ||
                    m.fullName.lowercase().contains(q) ||
                    m.memberId.lowercase().contains(q) ||
                    m.position.lowercase().contains(q) ||
                    m.starshipName.lowercase().contains(q) ||
                    m.division.lowercase().contains(q)
                matchesShip && matchesStatus && matchesQuery
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian)
    ) {
        val profileCountLabel = when (members.size) {
            0 -> "No official EMPYR profiles yet"
            1 -> "1 official EMPYR profile"
            else -> "${members.size} official EMPYR profiles"
        }
        EmpyrTopBar(
            title = "Member Directory",
            subtitle = profileCountLabel
        )

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search name, ID, position, or Starship", color = EmpyrGraySecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = EmpyrGold) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = EmpyrGraySecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = EmpyrCard,
                unfocusedContainerColor = EmpyrCard,
                focusedBorderColor = EmpyrGold,
                unfocusedBorderColor = EmpyrDivider,
                focusedTextColor = EmpyrWhite,
                unfocusedTextColor = EmpyrWhite,
                cursorColor = EmpyrGoldBright
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("directory_search_input")
        )

        Spacer(Modifier.height(10.dp))

        // Starship Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedStarshipId == "ALL",
                    onClick = { selectedStarshipId = "ALL" },
                    label = { Text("ALL FLEET") },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = EmpyrCard,
                        labelColor = EmpyrGraySecondary,
                        selectedContainerColor = EmpyrGoldContainer,
                        selectedLabelColor = EmpyrGoldBright
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedStarshipId == "ALL",
                        borderColor = EmpyrDivider,
                        selectedBorderColor = EmpyrGold
                    )
                )
            }
            items(starships, key = { it.id }) { ship ->
                FilterChip(
                    selected = selectedStarshipId == ship.id,
                    onClick = { selectedStarshipId = ship.id },
                    label = { Text(ship.name.substringBefore(" ").uppercase()) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = EmpyrCard,
                        labelColor = EmpyrGraySecondary,
                        selectedContainerColor = EmpyrGoldContainer,
                        selectedLabelColor = EmpyrGoldBright
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedStarshipId == ship.id,
                        borderColor = EmpyrDivider,
                        selectedBorderColor = EmpyrGold
                    )
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Membership Status Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(statusOptions) { st ->
                FilterChip(
                    selected = selectedStatus == st,
                    onClick = { selectedStatus = st },
                    label = { Text(if (st == "ALL") "ALL STATUS" else st) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = EmpyrCard,
                        labelColor = EmpyrGraySecondary,
                        selectedContainerColor = EmpyrGoldContainer,
                        selectedLabelColor = EmpyrGoldBright
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedStatus == st,
                        borderColor = EmpyrDivider,
                        selectedBorderColor = EmpyrGold
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        when (directoryState) {
            is UiState.Loading -> EmpyrLoadingBox("Loading official directory...")
            is UiState.Error -> EmpyrErrorBanner(directoryState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                if (filteredMembers.isEmpty()) {
                    EmpyrEmptyState(
                        icon = Icons.Default.Groups,
                        title = "No Matching Members",
                        description = if (members.isEmpty()) {
                            "The official member roster will appear here once published by leadership."
                        } else {
                            "Try adjusting your search or filters."
                        }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredMembers, key = { it.id }) { member ->
                            EmpyrSurfaceCard(
                                onClick = { selectedMember = member },
                                modifier = Modifier.testTag("directory_card_${member.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatarBadge(
                                        initials = member.avatarInitials,
                                        size = 52.dp,
                                        highlightGold = member.tier == "FOUNDER"
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = member.fullName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = EmpyrWhite,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            StatusPill(label = member.tier, tone = statusToneFor(member.tier))
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = member.position,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = EmpyrGoldBright,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = EmpyrGraySecondary, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "${member.starshipName} • ${member.memberId}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EmpyrGraySecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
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

    selectedMember?.let { member ->
        ModalBottomSheet(
            onDismissRequest = { selectedMember = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = EmpyrCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MemberAvatarBadge(
                        initials = member.avatarInitials,
                        size = 64.dp,
                        highlightGold = member.tier == "FOUNDER"
                    )
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(member.fullName, style = MaterialTheme.typography.headlineMedium, color = EmpyrWhite)
                        Text(member.position, style = MaterialTheme.typography.titleSmall, color = EmpyrGoldBright)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(label = member.tier, tone = statusToneFor(member.tier))
                            StatusPill(label = member.status, tone = statusToneFor(member.status))
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                GoldHairlineDivider(strong = true)
                Spacer(Modifier.height(16.dp))
                DetailInfoRow("Official ID", member.memberId)
                DetailInfoRow("Starship Affiliation", member.starshipName)
                DetailInfoRow("Division", member.division)
                DetailInfoRow("Member Since", member.joinedYear.toString())
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Honors & Awards", style = MaterialTheme.typography.bodyMedium, color = EmpyrGraySecondary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = EmpyrGoldBright, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${member.awardsCount}", style = MaterialTheme.typography.titleSmall, color = EmpyrGoldBright)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("EXECUTIVE PROFILE", style = MaterialTheme.typography.labelMedium, color = EmpyrGold)
                Spacer(Modifier.height(6.dp))
                Text(
                    member.bio.ifBlank { "Verified member of EMPYR International." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmpyrIvory
                )
            }
        }
    }
}

@Composable
fun DetailInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = EmpyrGraySecondary)
        Text(value, style = MaterialTheme.typography.titleSmall, color = EmpyrIvory)
    }
}
