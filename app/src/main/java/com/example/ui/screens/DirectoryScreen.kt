package com.example.ui.screens

import com.example.ui.theme.empyrBaseGoldTextColor

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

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
import androidx.compose.material.icons.filled.Chat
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.sp
import com.example.data.DirectoryMember
import com.example.data.OFFICIAL_STARSHIP_NAME
import com.example.data.Starship
import com.example.data.UiState
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrLoadingBox
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.StatusPill
import com.example.ui.components.statusToneFor
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.LocalEmpyrDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectoryScreen(
    directoryState: UiState<List<DirectoryMember>>,
    starshipsState: UiState<List<Starship>>,
    currentUserId: String = "",
    isApprovedMember: Boolean = false,
    onMessageMember: ((DirectoryMember) -> Unit)? = null,
    onPrepareMessageMember: ((DirectoryMember) -> Unit)? = null,
    onOpenSelfConversation: (() -> Unit)? = null,
    initialSelectedMemberUid: String? = null,
    onBack: (() -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf("ALL") }
    var selectedMember by remember { mutableStateOf<DirectoryMember?>(null) }

    val statusOptions = listOf("ALL", "ACTIVE", "HONORARY", "PENDING")
    val members = (directoryState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(initialSelectedMemberUid, members) {
        val uid = initialSelectedMemberUid
        if (!uid.isNullOrBlank()) {
            selectedMember = members.firstOrNull { it.ownerUid == uid }
        }
    }

    val filteredMembers by remember(members, searchQuery, selectedStatus) {
        derivedStateOf {
            members.filter { m ->
                val matchesStatus = selectedStatus == "ALL" || m.status.equals(selectedStatus, ignoreCase = true)
                val q = searchQuery.trim().lowercase()
                val matchesQuery = q.isEmpty() ||
                    m.publicScreenName.lowercase().contains(q) ||
                    m.fullName.lowercase().contains(q) ||
                    m.memberId.lowercase().contains(q) ||
                    m.position.lowercase().contains(q) ||
                    m.division.lowercase().contains(q)
                matchesStatus && matchesQuery
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        val profileCountLabel = when (members.size) {
            0 -> "No approved members yet"
            1 -> "1 official EMPYR profile"
            else -> "${members.size} official EMPYR profiles"
        }
        EmpyrTopBar(
            title = "Members",
            subtitle = profileCountLabel,
            onBack = onBack
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search name, ID, or position", color = cs.onSurfaceVariant, maxLines = 1, fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = empyrBaseGoldTextColor()) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = cs.onSurfaceVariant)
                    }
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall,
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
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 16.dp)
                .testTag("directory_search_input")
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            statusOptions.forEach { st ->
                FilterChip(
                    selected = selectedStatus == st,
                    onClick = { selectedStatus = st },
                    label = {
                        Text(
                            text = if (st == "ALL") "ALL" else st,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = cs.surface,
                        labelColor = cs.onSurfaceVariant,
                        selectedContainerColor = if (dark) EmpyrGoldContainer else cs.primaryContainer,
                        selectedLabelColor = if (dark) EmpyrGoldBright else cs.primary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedStatus == st,
                        borderColor = cs.outlineVariant,
                        selectedBorderColor = EmpyrGold
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        when (directoryState) {
            is UiState.Loading -> EmpyrLoadingBox("Loading member directory...")
            is UiState.Error -> EmpyrErrorBanner(directoryState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                if (filteredMembers.isEmpty()) {
                    EmpyrEmptyState(
                        icon = Icons.Default.Groups,
                        title = "No Matching Members",
                        description = if (members.isEmpty()) {
                            "Approved members will appear here once approved by an administrator."
                        } else {
                            "Try adjusting your search or filter."
                        }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredMembers, key = { it.id }) { member ->
                            LaunchedEffect(member.ownerUid, isApprovedMember) {
                                if (isApprovedMember && member.ownerUid.isNotBlank() && member.ownerUid != currentUserId &&
                                    (member.status == "ACTIVE" || member.status == "HONORARY")) {
                                    onPrepareMessageMember?.invoke(member)
                                }
                            }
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
                                        highlightGold = member.tier in setOf("FOUNDER", "CO-FOUNDER", "COMMANDER", "ADMIN"),
                                        photoData = member.photoData
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = member.publicScreenName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = cs.onSurface,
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
                                            color = if (dark) EmpyrGoldBright else cs.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "$OFFICIAL_STARSHIP_NAME • ${member.memberId}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    // Every approved member sees a message shortcut on their own directory card.
                                    // Their own shortcut opens the persistent My Notes conversation.
                                    val isOwnMemberCard = member.ownerUid.isNotBlank() && member.ownerUid == currentUserId
                                    val canOpenOwnNotes = isApprovedMember && isOwnMemberCard && onOpenSelfConversation != null
                                    val canMessageOtherMember = isApprovedMember &&
                                        onMessageMember != null &&
                                        member.ownerUid.isNotBlank() &&
                                        !isOwnMemberCard &&
                                        (member.status == "ACTIVE" || member.status == "HONORARY")
                                    if (canOpenOwnNotes || canMessageOtherMember) {
                                        IconButton(
                                            onClick = {
                                                if (canOpenOwnNotes) onOpenSelfConversation?.invoke()
                                                else onMessageMember?.invoke(member)
                                            },
                                            modifier = Modifier.size(48.dp).testTag("message_member_${member.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Chat,
                                                contentDescription = if (isOwnMemberCard) "Open My Notes" else "Message ${member.publicScreenName}",
                                                tint = if (dark) EmpyrGoldBright else cs.primary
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
        val isOwnMemberCard = member.ownerUid.isNotBlank() && member.ownerUid == currentUserId
        val canMessage = isApprovedMember && (
            (isOwnMemberCard && onOpenSelfConversation != null) ||
            (!isOwnMemberCard && onMessageMember != null && (member.status == "ACTIVE" || member.status == "HONORARY"))
        )

        ModalBottomSheet(
            onDismissRequest = { selectedMember = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = cs.surface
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
                        highlightGold = member.tier in setOf("FOUNDER", "CO-FOUNDER", "COMMANDER", "ADMIN"),
                        photoData = member.photoData
                    )
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(member.publicScreenName, style = MaterialTheme.typography.headlineMedium, color = cs.onSurface)
                        Text(member.position, style = MaterialTheme.typography.titleSmall, color = if (dark) EmpyrGoldBright else cs.primary)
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
                DetailInfoRow("Member ID", member.memberId)
                DetailInfoRow("Starship", OFFICIAL_STARSHIP_NAME)
                DetailInfoRow("Division", member.division)
                DetailInfoRow("Member Since", member.joinedYear.toString())
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Awards", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = if (dark) EmpyrGoldBright else cs.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${member.awardsCount}", style = MaterialTheme.typography.titleSmall, color = if (dark) EmpyrGoldBright else cs.primary)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("ABOUT", style = MaterialTheme.typography.labelMedium, color = if (dark) EmpyrGold else cs.primary)
                Spacer(Modifier.height(6.dp))
                Text(
                    member.bio.ifBlank { "Member of EMPYR INTERNATIONAL." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurface
                )
                if (canMessage) {
                    Spacer(Modifier.height(18.dp))
                    MetallicGoldButton(
                        text = if (isOwnMemberCard) "Open My Notes" else "Send Private Message",
                        icon = Icons.Default.Chat,
                        onClick = {
                            selectedMember = null
                            if (isOwnMemberCard) onOpenSelfConversation?.invoke()
                            else onMessageMember?.invoke(member)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("member_sheet_message_btn")
                    )
                }
            }
        }
    }
}

@Composable
fun DetailInfoRow(label: String, value: String) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
    }
}



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberProfilePopup(
    member: DirectoryMember,
    onDismiss: () -> Unit,
    onMessage: (() -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surface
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
                    highlightGold = member.tier in setOf("FOUNDER", "CO-FOUNDER", "COMMANDER", "ADMIN"),
                    photoData = member.photoData
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(member.publicScreenName, style = MaterialTheme.typography.headlineMedium, color = cs.onSurface)
                    Text(member.position, style = MaterialTheme.typography.titleSmall, color = if (dark) EmpyrGoldBright else cs.primary)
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
            DetailInfoRow("Member ID", member.memberId)
            DetailInfoRow("Starship", OFFICIAL_STARSHIP_NAME)
            DetailInfoRow("Division", member.division)
            DetailInfoRow("Member Since", member.joinedYear.toString())
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Awards", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = if (dark) EmpyrGoldBright else cs.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${member.awardsCount}", style = MaterialTheme.typography.titleSmall, color = if (dark) EmpyrGoldBright else cs.primary)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("ABOUT", style = MaterialTheme.typography.labelMedium, color = if (dark) EmpyrGold else cs.primary)
            Spacer(Modifier.height(6.dp))
            Text(
                member.bio.ifBlank { "Member of EMPYR INTERNATIONAL." },
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurface
            )
            if (onMessage != null) {
                Spacer(Modifier.height(18.dp))
                MetallicGoldButton(
                    text = "Send Private Message",
                    icon = Icons.Default.Chat,
                    onClick = {
                        onDismiss()
                        onMessage()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("message_profile_action_btn")
                )
            }
        }
    }
}
