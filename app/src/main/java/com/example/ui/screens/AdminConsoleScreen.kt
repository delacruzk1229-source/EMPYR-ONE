package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Announcement
import com.example.data.AuditLog
import com.example.data.DownloadPortalConfig
import com.example.data.EmpyrEvent
import com.example.data.EventRegistration
import com.example.data.Starship
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.OutlinedGoldButton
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
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrUrgent
import com.example.ui.theme.EmpyrWhite

@Composable
fun AdminConsoleScreen(
    isAdmin: Boolean,
    isBusy: Boolean,
    usersState: UiState<List<UserProfile>>,
    starshipsState: UiState<List<Starship>>,
    announcementsState: UiState<List<Announcement>>,
    eventsState: UiState<List<EmpyrEvent>>,
    registrationsState: UiState<List<EventRegistration>>,
    auditLogsState: UiState<List<AuditLog>>,
    initialTab: String = "OVERVIEW",
    onSeedSampleData: () -> Unit,
    onUpdateMember: (UserProfile, String, String, String, String, String, String) -> Unit,
    onDeleteMember: (UserProfile) -> Unit = {},
    onSaveStarship: (String?, String, String, String, String, String, String, String, String, String, Long, Long) -> Unit,
    onPublishAnnouncement: (String, String, String, String, Boolean, String) -> Unit,
    onDeleteAnnouncement: (Announcement) -> Unit,
    onCreateEvent: (String, String, String, String, String, String, String, Long, String) -> Unit,
    onUpdateEventStatus: (EmpyrEvent, String) -> Unit,
    onCheckInRegistration: (EventRegistration) -> Unit,
    onCreateRecognition: (String, String, String, String, String, String, String) -> Unit,
    onCreateResource: (String, String, String, String, String, String, String, String) -> Unit,
    downloadPortalConfig: DownloadPortalConfig = DownloadPortalConfig(),
    onSaveDownloadPortal: (DownloadPortalConfig) -> Unit = {},
    onMessage: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    if (!isAdmin) {
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            EmpyrTopBar(title = "Admin Console", onBack = onBack)
            EmpyrEmptyState(
                icon = Icons.Default.Shield,
                title = "Restricted Access",
                description = "This executive console requires verified Administrator credentials.",
                actionLabel = "Return Home",
                onAction = onBack
            )
        }
        return
    }

    val tabs = listOf("OVERVIEW", "MEMBERS", "STARSHIPS", "BROADCASTS", "EVENTS", "PORTAL", "HONORS & DOCS")
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }

    var editingMember by remember { mutableStateOf<UserProfile?>(null) }
    var editingStarship by remember { mutableStateOf<Starship?>(null) }
    var showCreateStarship by remember { mutableStateOf(false) }
    var showPublishAnnouncement by remember { mutableStateOf(false) }
    var showCreateEvent by remember { mutableStateOf(false) }
    var showCreateRecognition by remember { mutableStateOf(false) }
    var showCreateResource by remember { mutableStateOf(false) }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val starships = (starshipsState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val registrations = (registrationsState as? UiState.Success)?.data.orEmpty()
    val logs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    val pendingCount = users.count { it.membershipStatus == "PENDING" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EmpyrTopBar(
            title = "Admin Command",
            subtitle = "Executive governance & organization control",
            onBack = onBack
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs) { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("admin_tab_${tab.lowercase().replace(" ", "_")}"),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        labelColor = EmpyrGraySecondary,
                        selectedContainerColor = EmpyrGoldContainer,
                        selectedLabelColor = EmpyrGoldBright
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedTab == tab,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        selectedBorderColor = EmpyrGold
                    )
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                "OVERVIEW" -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdminStatCard("Pending", "$pendingCount", Modifier.weight(1f))
                            AdminStatCard("Accounts", "${users.size}", Modifier.weight(1f))
                            AdminStatCard("RSVPs", "${registrations.count { it.attendanceStatus != "CANCELLED" }}", Modifier.weight(1f))
                        }
                    }
                    item {
                        EmpyrSurfaceCard(featured = true) {
                            SectionHeader(title = "Organization Controls")
                            Spacer(Modifier.height(10.dp))
                            MetallicGoldButton(
                                text = "Ensure Official Starship",
                                onClick = onSeedSampleData,
                                loading = isBusy,
                                icon = Icons.Default.CloudUpload,
                                modifier = Modifier.fillMaxWidth().testTag("admin_seed_btn")
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Ensures the single official EMPYR INTERNATIONAL Starship record exists in Cloud Firestore without adding sample records.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    item { SectionHeader(title = "Activity & Audit Monitor") }
                    if (logs.isEmpty()) {
                        item {
                            EmpyrEmptyState(
                                icon = Icons.Default.History,
                                title = "No Activity Yet",
                                description = "Administrative and member actions will appear in real time."
                            )
                        }
                    } else {
                        items(logs, key = { it.id }) { log ->
                            EmpyrSurfaceCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(label = log.action, tone = StatusTone.GOLD)
                                    Text(log.actorName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(log.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }

                "MEMBERS" -> {
                    item { SectionHeader(title = "Registered Accounts (${users.size})") }
                    if (users.isEmpty()) {
                        item { Text("No registered accounts loaded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(users, key = { it.id }) { member ->
                            EmpyrSurfaceCard(featured = member.membershipStatus == "PENDING") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(member.publicScreenName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                        Text(member.email ?: member.memberId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusPill(label = member.membershipStatus, tone = statusToneFor(member.membershipStatus))
                                            StatusPill(label = member.tier, tone = statusToneFor(member.tier))
                                            if (member.role == "ADMIN") {
                                                StatusPill(label = "ADMIN", tone = StatusTone.GOLD)
                                            }
                                        }
                                    }
                                    IconButton(onClick = { editingMember = member }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit member", tint = EmpyrGoldBright)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Starship: ${member.starshipName} • ${member.position}", style = MaterialTheme.typography.bodySmall, color = EmpyrGoldBright)
                            }
                        }
                    }
                }

                "STARSHIPS" -> {
                    item {
                        MetallicGoldButton(
                            text = "Charter New Starship",
                            icon = Icons.Default.Add,
                            onClick = { showCreateStarship = true },
                            modifier = Modifier.fillMaxWidth().testTag("admin_new_starship_btn")
                        )
                    }
                    items(starships, key = { it.id }) { ship ->
                        EmpyrSurfaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(label = ship.code, tone = StatusTone.GOLD)
                                        StatusPill(label = ship.status, tone = statusToneFor(ship.status))
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(ship.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text("Founder: ${ship.commanderName} • ${ship.headquarters}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { editingStarship = ship }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Starship", tint = EmpyrGoldBright)
                                }
                            }
                        }
                    }
                }

                "BROADCASTS" -> {
                    item {
                        MetallicGoldButton(
                            text = "Publish Announcement",
                            icon = Icons.Default.Add,
                            onClick = { showPublishAnnouncement = true },
                            modifier = Modifier.fillMaxWidth().testTag("admin_new_announcement_btn")
                        )
                    }
                    items(announcements, key = { it.id }) { ann ->
                        EmpyrSurfaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(label = ann.priority, tone = statusToneFor(ann.priority))
                                        StatusPill(label = ann.status, tone = statusToneFor(ann.status))
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(ann.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(ann.publishedLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteAnnouncement(ann) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = EmpyrUrgent)
                                }
                            }
                        }
                    }
                }

                "EVENTS" -> {
                    item {
                        MetallicGoldButton(
                            text = "Create New Event",
                            icon = Icons.Default.Add,
                            onClick = { showCreateEvent = true },
                            modifier = Modifier.fillMaxWidth().testTag("admin_new_event_btn")
                        )
                    }
                    items(events, key = { it.id }) { evt ->
                        val evtRegs = registrations.filter { it.eventId == evt.id && it.attendanceStatus != "CANCELLED" }
                        EmpyrSurfaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    StatusPill(label = evt.status, tone = statusToneFor(evt.status))
                                    Spacer(Modifier.height(6.dp))
                                    Text(evt.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${evt.dateLabel} • ${evt.registeredCount}/${evt.capacity} ${if (evt.capacity == 1L) "seat" else "seats"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (evt.status == "UPCOMING") {
                                Spacer(Modifier.height(10.dp))
                                OutlinedGoldButton(
                                    text = "Mark Completed",
                                    onClick = { onUpdateEventStatus(evt, "COMPLETED") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (evtRegs.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                GoldHairlineDivider()
                                Spacer(Modifier.height(8.dp))
                                Text("ATTENDANCE ROSTER (${evtRegs.size})", style = MaterialTheme.typography.labelSmall, color = EmpyrGoldBright)
                                evtRegs.forEach { reg ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${reg.memberName} (${reg.memberId})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                                        if (reg.attendanceStatus == "CHECKED_IN") {
                                            StatusPill(label = "CHECKED IN", tone = StatusTone.SUCCESS)
                                        } else {
                                            IconButton(onClick = { onCheckInRegistration(reg) }) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = "Check in attendee", tint = EmpyrGoldBright)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "PORTAL" -> {
                    item {
                        DownloadPortalAdminSection(
                            config = downloadPortalConfig,
                            isBusy = isBusy,
                            onSave = onSaveDownloadPortal,
                            onMessage = onMessage
                        )
                    }
                }

                "HONORS & DOCS" -> {
                    item {
                        EmpyrSurfaceCard(featured = true) {
                            SectionHeader(title = "Recognition & Governance")
                            Spacer(Modifier.height(12.dp))
                            MetallicGoldButton(
                                text = "Confer Award / Recognition",
                                icon = Icons.Default.Add,
                                onClick = { showCreateRecognition = true },
                                modifier = Modifier.fillMaxWidth().testTag("admin_new_recognition_btn")
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedGoldButton(
                                text = "Publish Official Resource",
                                icon = Icons.Default.Add,
                                onClick = { showCreateResource = true },
                                modifier = Modifier.fillMaxWidth().testTag("admin_new_resource_btn")
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    editingMember?.let { member ->
        ManageMemberDialog(
            member = member,
            starships = starships,
            onDismiss = { editingMember = null },
            onSave = { status, tier, shipId, shipName, pos, role ->
                onUpdateMember(member, status, tier, shipId, shipName, pos, role)
                editingMember = null
            },
            onDeleteMember = onDeleteMember
        )
    }

    if (showCreateStarship || editingStarship != null) {
        EditStarshipDialog(
            existing = editingStarship,
            onDismiss = {
                showCreateStarship = false
                editingStarship = null
            },
            onSave = { id, name, code, region, motto, desc, cmdr, hq, spec, status, count, year ->
                onSaveStarship(id, name, code, region, motto, desc, cmdr, hq, spec, status, count, year)
                showCreateStarship = false
                editingStarship = null
            }
        )
    }

    if (showPublishAnnouncement) {
        PublishAnnouncementDialog(
            onDismiss = { showPublishAnnouncement = false },
            onPublish = { title, body, cat, prio, pinned, status ->
                onPublishAnnouncement(title, body, cat, prio, pinned, status)
                showPublishAnnouncement = false
            }
        )
    }

    if (showCreateEvent) {
        CreateEventDialog(
            starships = starships,
            onDismiss = { showCreateEvent = false },
            onCreate = { title, desc, date, time, loc, cat, shipId, cap, dress ->
                onCreateEvent(title, desc, date, time, loc, cat, shipId, cap, dress)
                showCreateEvent = false
            }
        )
    }

    if (showCreateRecognition) {
        CreateRecognitionDialog(
            starships = starships,
            onDismiss = { showCreateRecognition = false },
            onCreate = { recipient, mId, ship, award, cat, cit, season ->
                onCreateRecognition(recipient, mId, ship, award, cat, cit, season)
                showCreateRecognition = false
            }
        )
    }

    if (showCreateResource) {
        CreateResourceDialog(
            onDismiss = { showCreateResource = false },
            onCreate = { title, desc, cat, type, size, ver, ref, url ->
                onCreateResource(title, desc, cat, type, size, ver, ref, url)
                showCreateResource = false
            }
        )
    }
}

@Composable
private fun AdminStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    EmpyrSurfaceCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(value, style = MaterialTheme.typography.headlineLarge.copy(fontFamily = CinzelFontFamily), color = EmpyrGoldBright)
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
