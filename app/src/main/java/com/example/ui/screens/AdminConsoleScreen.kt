package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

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
import com.example.data.DownloadPortalConfig
import com.example.data.EmpyrEvent
import com.example.data.EventRegistration
import com.example.data.Recognition
import com.example.data.ResourceDocument
import com.example.data.Starship
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EventPhoto
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MemberAvatarBadge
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
    recognitionsState: UiState<List<Recognition>> = UiState.Success(emptyList()),
    resourcesState: UiState<List<ResourceDocument>> = UiState.Success(emptyList()),
    initialTab: String = "MEMBERS",
    onUpdateMember: (UserProfile, String, String, String, String, String, String) -> Unit,
    onDeleteMember: (UserProfile) -> Unit = {},
    onSaveStarship: (String?, String, String, String, String, String, String, String, String, String, Long, Long) -> Unit,
    onPublishAnnouncement: (String, String, String, String, Boolean, String) -> Unit,
    onDeleteAnnouncement: (Announcement) -> Unit,
    onUpdateAnnouncement: (Announcement, String, String, String, String, Boolean, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onCreateEvent: (String, String, String, String, String, String, String, Long, String, String) -> Unit,
    onUpdateEventStatus: (EmpyrEvent, String) -> Unit,
    onUpdateEvent: (EmpyrEvent, String, String, String, String, String, String, Long, String, String) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteEvent: (EmpyrEvent) -> Unit = {},
    onCheckInRegistration: (EventRegistration) -> Unit,
    onCreateRecognition: (List<UserProfile>, String, String, String, String, String) -> Unit,
    onUpdateRecognition: (Recognition, String, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteRecognition: (Recognition) -> Unit = {},
    onCreateResource: (String, String, String, String, String, String, String, String) -> Unit,
    onUpdateResource: (ResourceDocument, String, String, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onDeleteResource: (ResourceDocument) -> Unit = {},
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

    val tabs = listOf("MEMBERS", "STARSHIPS", "BROADCASTS", "EVENTS", "PORTAL", "HONORARY")
    var selectedTab by remember(initialTab) {
        mutableStateOf(when (initialTab) {
            "HONORS", "HONORS & DOCS" -> "HONORARY"
            else -> initialTab.takeIf { it in tabs } ?: "MEMBERS"
        })
    }

    var editingMember by remember { mutableStateOf<UserProfile?>(null) }
    var editingAnnouncement by remember { mutableStateOf<Announcement?>(null) }
    var editingEvent by remember { mutableStateOf<EmpyrEvent?>(null) }
    var editingRecognition by remember { mutableStateOf<Recognition?>(null) }
    var editingResource by remember { mutableStateOf<ResourceDocument?>(null) }
    var editingStarship by remember { mutableStateOf<Starship?>(null) }
    var showCreateStarship by remember { mutableStateOf(false) }
    var showPublishAnnouncement by remember { mutableStateOf(false) }
    var showCreateEvent by remember { mutableStateOf(false) }
    var showCreateRecognition by remember { mutableStateOf(false) }
    var showCreateResource by remember { mutableStateOf(false) }
    var hiddenMemberIds by remember { mutableStateOf(emptySet<String>()) }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val visibleUsers = users.filter { it.userId !in hiddenMemberIds && it.id !in hiddenMemberIds }
    val starships = (starshipsState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val registrations = (registrationsState as? UiState.Success)?.data.orEmpty()
    val recognitions = (recognitionsState as? UiState.Success)?.data.orEmpty()
    val resources = (resourcesState as? UiState.Success)?.data.orEmpty()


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

        EmpyrSurfaceCard(featured = false) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Quick Actions")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedGoldButton(text = "Broadcast", icon = Icons.Default.Add, onClick = { showPublishAnnouncement = true }, modifier = Modifier.weight(1f).height(56.dp))
                    OutlinedGoldButton(text = "New Event", icon = Icons.Default.Add, onClick = { showCreateEvent = true }, modifier = Modifier.weight(1f).height(56.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedGoldButton(text = "Recognition", icon = Icons.Default.Add, onClick = { showCreateRecognition = true }, modifier = Modifier.weight(1f).height(56.dp))
                    OutlinedGoldButton(text = "Publish Resource", icon = Icons.Default.Add, onClick = { showCreateResource = true }, modifier = Modifier.weight(1f).height(56.dp))
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.chunked(3).forEach { tabRow ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabRow.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab, maxLines = 1) },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("admin_tab_${tab.lowercase().replace(" ", "_")}"),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = empyrSecondaryTextColor(),
                                selectedContainerColor = EmpyrGoldContainer,
                                selectedLabelColor = empyrGoldTextColor()
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedTab == tab,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = EmpyrGold
                            )
                        )
                    }
                    if (tabRow.size < 3) repeat(3 - tabRow.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                "MEMBERS" -> {
                    item { SectionHeader(title = "Registered Accounts (${visibleUsers.size})") }
                    if (visibleUsers.isEmpty()) {
                        item { Text("No registered accounts loaded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(visibleUsers, key = { it.id }) { member ->
                            EmpyrSurfaceCard(featured = member.membershipStatus == "PENDING") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatarBadge(
                                        initials = member.avatarInitials,
                                        photoData = member.photoData,
                                        size = 48.dp,
                                        highlightGold = member.tier in setOf("FOUNDER", "CO-FOUNDER", "COMMANDER", "ADMIN")
                                    )
                                    Spacer(Modifier.width(10.dp))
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
                                        Icon(Icons.Default.Edit, contentDescription = "Edit member", tint = empyrGoldTextColor())
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Starship: ${member.starshipName} • ${member.position}", style = MaterialTheme.typography.bodySmall, color = empyrGoldTextColor())
                            }
                        }
                    }
                }

                "STARSHIPS" -> {
                    item {
                        MetallicGoldButton(
                            text = "Create New Starship",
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
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Starship", tint = empyrGoldTextColor())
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
                                IconButton(onClick = { editingAnnouncement = ann; showPublishAnnouncement = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit broadcast", tint = empyrGoldTextColor())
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
                            if (evt.photoUrl.isNotBlank()) {
                                EventPhoto(
                                    photoUrl = evt.photoUrl,
                                    contentDescription = "${evt.title} event photo",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                            }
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
                                IconButton(onClick = { editingEvent = evt; showCreateEvent = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit event", tint = empyrGoldTextColor())
                                }
                                IconButton(onClick = { onDeleteEvent(evt) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete event", tint = EmpyrUrgent)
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
                                Text("ATTENDANCE ROSTER (${evtRegs.size})", style = MaterialTheme.typography.labelSmall, color = empyrGoldTextColor())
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
                                                Icon(Icons.Default.CheckCircle, contentDescription = "Check in attendee", tint = empyrGoldTextColor())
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

                "HONORARY" -> {
                    item {
                        EmpyrSurfaceCard(featured = false) {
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
                    items(recognitions, key = { it.id }) { record ->
                        EmpyrSurfaceCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(record.awardTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${record.recipientName} • ${record.seasonLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { editingRecognition = record; showCreateRecognition = true }) { Icon(Icons.Default.Edit, contentDescription = "Edit recognition", tint = empyrGoldTextColor()) }
                                IconButton(onClick = { onDeleteRecognition(record) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete recognition", tint = EmpyrUrgent) }
                            }
                        }
                    }
                    items(resources, key = { it.id }) { record ->
                        EmpyrSurfaceCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(record.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${record.referenceCode} • ${record.version}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { editingResource = record; showCreateResource = true }) { Icon(Icons.Default.Edit, contentDescription = "Edit resource", tint = empyrGoldTextColor()) }
                                IconButton(onClick = { onDeleteResource(record) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete resource", tint = EmpyrUrgent) }
                            }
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
            onDeleteMember = onDeleteMember,
            onHideMemberFromList = { member -> hiddenMemberIds = hiddenMemberIds + member.userId.ifBlank { member.id } }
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
            initial = editingAnnouncement,
            onDismiss = { showPublishAnnouncement = false; editingAnnouncement = null },
            onPublish = { title, body, cat, prio, pinned, status ->
                val existing = editingAnnouncement
                if (existing == null) onPublishAnnouncement(title, body, cat, prio, pinned, status)
                else onUpdateAnnouncement(existing, title, body, cat, prio, pinned, status)
                showPublishAnnouncement = false
                editingAnnouncement = null
            }
        )
    }

    if (showCreateEvent) {
        CreateEventDialog(
            starships = starships,
            initial = editingEvent,
            onDismiss = { showCreateEvent = false; editingEvent = null },
            onCreate = { title, desc, date, time, loc, cat, shipId, cap, dress, photoUrl ->
                val existing = editingEvent
                if (existing == null) onCreateEvent(title, desc, date, time, loc, cat, shipId, cap, dress, photoUrl)
                else onUpdateEvent(existing, title, desc, date, time, loc, cat, cap, dress, photoUrl)
                showCreateEvent = false
                editingEvent = null
            }
        )
    }

    if (showCreateRecognition) {
        CreateRecognitionDialog(
            members = visibleUsers,
            starships = starships,
            initial = editingRecognition,
            onDismiss = { showCreateRecognition = false; editingRecognition = null },
            onCreate = { recipients, ship, award, cat, cit, season ->
                val existing = editingRecognition
                if (existing == null) {
                    onCreateRecognition(recipients, ship, award, cat, cit, season)
                } else {
                    val firstRecipient = recipients.firstOrNull()
                    if (firstRecipient != null) {
                        onUpdateRecognition(existing, firstRecipient.publicScreenName, firstRecipient.memberId, ship, award, cat, cit, season)
                        val additionalRecipients = recipients.drop(1)
                        if (additionalRecipients.isNotEmpty()) onCreateRecognition(additionalRecipients, ship, award, cat, cit, season)
                    }
                }
                showCreateRecognition = false
                editingRecognition = null
            }
        )
    }

    if (showCreateResource) {
        CreateResourceDialog(
            initial = editingResource,
            onDismiss = { showCreateResource = false; editingResource = null },
            onCreate = { title, desc, cat, type, size, ver, ref, url ->
                val existing = editingResource
                if (existing == null) onCreateResource(title, desc, cat, type, size, ver, ref, url)
                else onUpdateResource(existing, title, desc, cat, type, size, ver, ref, url)
                showCreateResource = false
                editingResource = null
            }
        )
    }
}

@Composable
private fun AdminStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    EmpyrSurfaceCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(value, style = MaterialTheme.typography.headlineLarge.copy(fontFamily = CinzelFontFamily), color = empyrGoldTextColor())
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
