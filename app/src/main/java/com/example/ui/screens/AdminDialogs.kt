package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.data.EventPhotoUploader

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Announcement
import com.example.data.EmpyrEvent
import com.example.data.Recognition
import com.example.data.ResourceDocument
import com.example.data.Starship
import com.example.data.UserProfile
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrDivider
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrUrgent
import com.example.ui.theme.EmpyrWhite

@Composable
private fun adminFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = MaterialTheme.colorScheme.primary
)

@Composable
fun ManageMemberDialog(
    member: UserProfile,
    starships: List<Starship>,
    onDismiss: () -> Unit,
    onSave: (status: String, tier: String, starshipId: String, starshipName: String, position: String, role: String) -> Unit,
    onDeleteMember: (UserProfile) -> Unit = {},
    onHideMemberFromList: (UserProfile) -> Unit = {}
) {
    val statuses = listOf("PENDING", "ACTIVE", "HONORARY", "SUSPENDED")
    val tiers = listOf("APPLICANT", "MEMBER", "OFFICER", "ADMIN", "COMMANDER", "CO-FOUNDER", "FOUNDER")
    val roles = listOf("MEMBER", "ADMIN")
    val isFounderAdmin = member.email.equals(com.example.data.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

    var status by remember { mutableStateOf(member.membershipStatus) }
    var tier by remember { mutableStateOf(member.tier.takeIf { it != "FELLOW" } ?: "MEMBER") }
    var role by remember { mutableStateOf(if (isFounderAdmin) "ADMIN" else member.role.ifBlank { "MEMBER" }) }
    var selectedShipId by remember { mutableStateOf(member.starshipId.ifBlank { starships.firstOrNull()?.id.orEmpty() }) }
    var position by remember { mutableStateOf(member.position) }
    var showSuspendConfirmation by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showHideConfirmation by remember { mutableStateOf(false) }

    val selectedShipName = starships.firstOrNull { it.id == selectedShipId }?.name ?: member.starshipName

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Manage ${member.publicScreenName}", color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MemberAvatarBadge(
                        initials = member.avatarInitials,
                        photoData = member.photoData,
                        size = 52.dp,
                        highlightGold = member.tier in setOf("FOUNDER", "CO-FOUNDER", "COMMANDER", "ADMIN")
                    )
                    Text(
                        member.publicScreenName,
                        modifier = Modifier.padding(start = 12.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text("STANDING", color = empyrGoldTextColor())
                ChipSelectRow(statuses, status) { status = it }
                Text("TIER", color = empyrGoldTextColor())
                ChipSelectRow(tiers, tier) {
                    tier = it
                    if (it == "ADMIN" && !isFounderAdmin) {
                        role = "ADMIN"
                        if (status == "PENDING") status = "ACTIVE"
                    }
                }
                Text("ADMIN ACCESS", color = empyrGoldTextColor())
                if (isFounderAdmin) {
                    Text(
                        "Primary administrator account (always ADMIN).",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    ChipSelectRow(roles, role) {
                        role = it
                        if (it == "ADMIN" && status == "PENDING") {
                            status = "ACTIVE"
                        }
                    }
                    if (role == "ADMIN") {
                        Text(
                            "Full Admin Console access: approve members, manage posts, broadcasts, events & portal.",
                            color = empyrGoldTextColor()
                        )
                    }
                }
                if (starships.isNotEmpty()) {
                    Text("STARSHIP", color = empyrGoldTextColor())
                    ChipSelectRow(
                        options = starships.map { it.id },
                        selected = selectedShipId,
                        labelOf = { id -> starships.firstOrNull { it.id == id }?.code ?: id }
                    ) { selectedShipId = it }
                }
                OutlinedTextField(
                    value = position,
                    onValueChange = { position = it },
                    label = { Text("Official Position") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = adminFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isFounderAdmin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showHideConfirmation = true }) {
                            Text("DELETE MEMBER", color = MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = { showDeleteConfirmation = true }) {
                            Text("REVOKE MEMBER ACCESS", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (status == "SUSPENDED" && member.membershipStatus != "SUSPENDED") {
                        showSuspendConfirmation = true
                    } else {
                        onSave(status, tier, selectedShipId, selectedShipName, position, role)
                    }
                }
            ) {
                Text(
                    if (status == "SUSPENDED" && member.membershipStatus != "SUSPENDED") "CONTINUE TO SUSPEND" else "SAVE",
                    color = empyrGoldTextColor()
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = EmpyrUrgent) }
        }
    )

    if (showHideConfirmation) {
        AlertDialog(
            onDismissRequest = { showHideConfirmation = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Remove Member from List?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "This only removes ${member.publicScreenName} from the displayed Admin Command member list on this screen. It does not delete or change the account, profile, database records, or login access.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showHideConfirmation = false
                    onHideMemberFromList(member)
                    onDismiss()
                }) { Text("DELETE FROM LIST", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showHideConfirmation = false }) {
                    Text("CANCEL", color = empyrGoldTextColor())
                }
            }
        )
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Revoke Member Access?", color = MaterialTheme.colorScheme.error) },
            text = {
                Text(
                    "This suspends ${member.publicScreenName}'s EMPYR membership and removes their directory, birthday, verification, event registration, notification, birthday-greeting, username, mood, preference, and device-token records. Their profile record and Firebase sign-in identity remain, but they will no longer qualify as an approved EMPYR member. Existing private conversation history is retained for the remaining participants, while the suspended member is removed from conversation participant lists. This action cannot be undone.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDeleteMember(member)
                        onDismiss()
                    }
                ) { Text("REVOKE MEMBER ACCESS", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("CANCEL", color = empyrGoldTextColor())
                }
            }
        )
    }

    if (showSuspendConfirmation) {
        AlertDialog(
            onDismissRequest = { showSuspendConfirmation = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Suspend Member Access?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "This will change ${member.publicScreenName}'s membership standing to SUSPENDED. The app will block approved-member features and protected data access. The Firebase sign-in account and existing records will remain.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSuspendConfirmation = false
                        onSave("SUSPENDED", tier, selectedShipId, selectedShipName, position, role)
                    }
                ) { Text("SUSPEND MEMBER", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showSuspendConfirmation = false }) {
                    Text("KEEP MEMBER ACTIVE", color = empyrGoldTextColor())
                }
            }
        )
    }
}

@Composable
fun EditStarshipDialog(
    existing: Starship?,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?, name: String, code: String, region: String, motto: String,
        description: String, commanderName: String, hq: String, specialty: String,
        status: String, memberCount: Long, foundedYear: Long
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var code by remember { mutableStateOf(existing?.code ?: "EMP-05") }
    var region by remember { mutableStateOf(existing?.region.orEmpty()) }
    var motto by remember { mutableStateOf(existing?.motto.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var commander by remember { mutableStateOf(existing?.commanderName.orEmpty()) }
    var hq by remember { mutableStateOf(existing?.headquarters.orEmpty()) }
    var specialty by remember { mutableStateOf(existing?.specialty.orEmpty()) }
    var memberCount by remember { mutableStateOf((existing?.memberCount ?: 12L).toString()) }
    var foundedYear by remember { mutableStateOf((existing?.foundedYear ?: 2026L).toString()) }
    var status by remember { mutableStateOf(existing?.status ?: "ACTIVE") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (existing == null) "Charter Starship" else "Edit Starship", color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Starship Name") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(code, { code = it }, label = { Text("Code") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(foundedYear, { foundedYear = it.filter(Char::isDigit) }, label = { Text("Year") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(region, { region = it }, label = { Text("Region") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(commander, { commander = it }, label = { Text("Founder") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(hq, { hq = it }, label = { Text("Headquarters") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(specialty, { specialty = it }, label = { Text("Specialty") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(motto, { motto = it }, label = { Text("Motto") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(memberCount, { memberCount = it.filter(Char::isDigit) }, label = { Text("Member Strength") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it }, label = { Text("Description") }, maxLines = 3, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                Text("STATUS", color = empyrGoldTextColor())
                ChipSelectRow(listOf("ACTIVE", "CHARTERING", "ARCHIVED"), status) { status = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().length >= 2 && code.trim().length >= 2 && region.trim().length >= 2 && commander.isNotBlank(),
                onClick = {
                    onSave(
                        existing?.id, name, code, region, motto, description,
                        commander, hq, specialty, status,
                        memberCount.toLongOrNull() ?: 1L,
                        foundedYear.toLongOrNull() ?: 2026L
                    )
                }
            ) { Text("SAVE", color = empyrGoldTextColor()) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = EmpyrUrgent) } }
    )
}

@Composable
fun PublishAnnouncementDialog(
    initial: Announcement? = null,
    onDismiss: () -> Unit,
    onPublish: (title: String, body: String, category: String, priority: String, pinned: Boolean, status: String) -> Unit
) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var body by remember(initial?.id) { mutableStateOf(initial?.body.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "EXECUTIVE") }
    var priority by remember(initial?.id) { mutableStateOf(initial?.priority ?: "IMPORTANT") }
    var pinned by remember(initial?.id) { mutableStateOf(initial?.pinned ?: false) }
    var status by remember(initial?.id) { mutableStateOf(initial?.status ?: "PUBLISHED") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "Publish Directive" else "Edit Broadcast", color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(body, { body = it }, label = { Text("Message Body") }, maxLines = 4, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                Text("CATEGORY", color = empyrGoldTextColor())
                ChipSelectRow(listOf("EXECUTIVE", "STARSHIP", "EVENT", "POLICY", "RECOGNITION"), category) { category = it }
                Text("PRIORITY", color = empyrGoldTextColor())
                ChipSelectRow(listOf("STANDARD", "IMPORTANT", "URGENT"), priority) { priority = it }
                Text("VISIBILITY", color = empyrGoldTextColor())
                ChipSelectRow(listOf("PUBLISHED", "DRAFT"), status) { status = it }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pin to Dashboard", color = MaterialTheme.colorScheme.onSurface)
                    Switch(
                        checked = pinned,
                        onCheckedChange = { pinned = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = EmpyrObsidian, checkedTrackColor = EmpyrGold)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().length >= 2 && body.trim().length >= 5,
                onClick = { onPublish(title, body, category, priority, pinned, status) }
            ) { Text(if (initial == null) "PUBLISH" else "SAVE CHANGES", color = empyrGoldTextColor()) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = EmpyrUrgent) } }
    )
}

@Composable
fun CreateEventDialog(
    starships: List<Starship>,
    initial: EmpyrEvent? = null,
    onDismiss: () -> Unit,
    onCreate: (title: String, desc: String, date: String, time: String, location: String, category: String, starshipId: String, capacity: Long, dressCode: String, photoUrl: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoUrl by remember(initial?.id) { mutableStateOf(initial?.photoUrl.orEmpty()) }
    var uploadingPhoto by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            uploadingPhoto = true
            photoError = null
            runCatching { EventPhotoUploader.upload(context, uri) }
                .onSuccess { photoUrl = it }
                .onFailure { photoError = it.message ?: "Photo upload failed." }
            uploadingPhoto = false
        }
    }
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var selectedDateMillis by remember(initial?.id) { mutableStateOf(initial?.dateLabel?.let { runCatching { java.text.SimpleDateFormat("MMMM d, yyyy", java.util.Locale.US).parse(it)?.time }.getOrNull() } ?: empyrDateMillis(2027, 6, 12)) }
    val dateLabel = selectedDateMillis?.let(::empyrFormatDate).orEmpty()
    var timeLabel by remember(initial?.id) { mutableStateOf(initial?.timeLabel ?: "18:30 CET") }
    var location by remember(initial?.id) { mutableStateOf(initial?.location.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "SUMMIT") }
    var dressCode by remember(initial?.id) { mutableStateOf(initial?.dressCode ?: "Black Tie & Gold") }
    var capacity by remember(initial?.id) { mutableStateOf((initial?.capacity ?: 120L).toString()) }
    var starshipId by remember(initial?.id) { mutableStateOf(initial?.starshipId ?: starships.firstOrNull()?.id.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "Schedule Event" else "Edit Event", color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(title, { title = it }, label = { Text("Event Title") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(location, { location = it }, label = { Text("Venue / Location") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EmpyrCalendarDateField(
                        value = dateLabel,
                        initialDateMillis = selectedDateMillis,
                        label = "Date",
                        onDateSelected = { selectedDateMillis = it },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(timeLabel, { timeLabel = it }, label = { Text("Time") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(capacity, { capacity = it.filter(Char::isDigit) }, label = { Text("Capacity") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(dressCode, { dressCode = it }, label = { Text("Dress Code") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(description, { description = it }, label = { Text("Description") }, maxLines = 3, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                Text("EVENT PHOTO", color = empyrGoldTextColor())
                TextButton(onClick = { photoPicker.launch("image/*") }, enabled = !uploadingPhoto) {
                    Text(if (uploadingPhoto) "UPLOADING PHOTO..." else if (photoUrl.isBlank()) "ADD EVENT PHOTO" else "CHANGE EVENT PHOTO", color = empyrGoldTextColor())
                }
                if (photoUrl.isNotBlank()) Text("Photo uploaded and attached.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                photoError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Text("JPG, PNG, or WEBP • Max 5 MB", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Text("CATEGORY", color = empyrGoldTextColor())
                ChipSelectRow(listOf("SUMMIT", "GALA", "BRIEFING", "WORKSHOP", "FELLOWSHIP"), category) { category = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().length >= 2 && location.isNotBlank() && selectedDateMillis != null && !uploadingPhoto,
                onClick = { onCreate(title, description, dateLabel, timeLabel, location, category, starshipId, capacity.toLongOrNull() ?: 100L, dressCode, photoUrl) }
            ) { Text(if (initial == null) "CREATE" else "SAVE CHANGES", color = empyrGoldTextColor()) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = EmpyrUrgent) } }
    )
}

@Composable
fun CreateRecognitionDialog(
    members: List<UserProfile>,
    starships: List<Starship>,
    initial: Recognition? = null,
    onDismiss: () -> Unit,
    onCreate: (recipients: List<UserProfile>, shipName: String, awardTitle: String, category: String, citation: String, season: String) -> Unit
) {
    var selectedMemberIds by remember(initial?.id, members) {
        mutableStateOf(
            initial?.let { record ->
                members.filter { it.memberId == record.recipientMemberId || it.publicScreenName.equals(record.recipientName, ignoreCase = true) }
                    .map { it.userId.ifBlank { it.id } }.toSet()
            }.orEmpty()
        )
    }
    var shipName by remember(initial?.id) { mutableStateOf(initial?.starshipName ?: starships.firstOrNull()?.name ?: "Aurelia Vanguard") }
    var awardTitle by remember(initial?.id) { mutableStateOf(initial?.awardTitle.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "EXCELLENCE") }
    var citation by remember(initial?.id) { mutableStateOf(initial?.citation.orEmpty()) }
    var season by remember(initial?.id) { mutableStateOf(initial?.seasonLabel ?: "2027 Honors") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "Confer Recognition" else "Edit Recognition", color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(awardTitle, { awardTitle = it }, label = { Text("Award Title") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                Text("MEMBERS — SELECT ONE OR MORE", color = empyrGoldTextColor())
                Text("Choose registered members as recipients. Tap again to unselect.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                if (members.isEmpty()) {
                    Text("No registered members are currently available.", color = MaterialTheme.colorScheme.error)
                } else {
                    members.forEach { member ->
                        val memberKey = member.userId.ifBlank { member.id }
                        FilterChip(
                            selected = memberKey in selectedMemberIds,
                            onClick = {
                                selectedMemberIds = if (memberKey in selectedMemberIds) selectedMemberIds - memberKey else selectedMemberIds + memberKey
                            },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    MemberAvatarBadge(
                                        initials = member.avatarInitials,
                                        photoData = member.photoData,
                                        size = 28.dp
                                    )
                                    Text(
                                        "${member.publicScreenName} • ${member.memberId}",
                                        maxLines = 1,
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Text("${selectedMemberIds.size} selected", color = empyrGoldTextColor(), style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(shipName, { shipName = it }, label = { Text("Starship") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(season, { season = it }, label = { Text("Season") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(citation, { citation = it }, label = { Text("Citation") }, maxLines = 3, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                Text("CATEGORY", color = empyrGoldTextColor())
                ChipSelectRow(listOf("LEADERSHIP", "EXCELLENCE", "INNOVATION", "SERVICE", "LEGACY"), category) { category = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = awardTitle.trim().length >= 2 && members.any { (it.userId.ifBlank { it.id }) in selectedMemberIds },
                onClick = {
                    val recipients = members.filter { (it.userId.ifBlank { it.id }) in selectedMemberIds }
                    onCreate(recipients, shipName, awardTitle, category, citation, season)
                }
            ) { Text(if (initial == null) "CONFER" else "SAVE CHANGES", color = empyrGoldTextColor()) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = EmpyrUrgent) } }
    )
}

@Composable
fun CreateResourceDialog(
    initial: ResourceDocument? = null,
    onDismiss: () -> Unit,
    onCreate: (title: String, desc: String, category: String, fileType: String, size: String, version: String, refCode: String, url: String) -> Unit
) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "GUIDELINES") }
    var fileType by remember(initial?.id) { mutableStateOf(initial?.fileType ?: "PDF") }
    var size by remember(initial?.id) { mutableStateOf(initial?.fileSizeLabel ?: "1.8 MB") }
    var version by remember(initial?.id) { mutableStateOf(initial?.version ?: "v1.0") }
    var refCode by remember(initial?.id) { mutableStateOf(initial?.referenceCode ?: "EMP-DOC-099") }
    var url by remember(initial?.id) { mutableStateOf(initial?.downloadUrl ?: "https://") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "Publish Resource" else "Edit Resource", color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(title, { title = it }, label = { Text("Document Title") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(refCode, { refCode = it }, label = { Text("Reference Code") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(version, { version = it }, label = { Text("Version") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(size, { size = it }, label = { Text("File Size") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(url, { url = it }, label = { Text("Download URL") }, singleLine = true, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it }, label = { Text("Summary") }, maxLines = 3, colors = adminFieldColors(), modifier = Modifier.fillMaxWidth())
                Text("CATEGORY", color = empyrGoldTextColor())
                ChipSelectRow(listOf("CHARTER", "GUIDELINES", "FORMS", "REPORTS", "BRANDING"), category) { category = it }
                Text("TYPE", color = empyrGoldTextColor())
                ChipSelectRow(listOf("PDF", "DOCX", "XLSX", "KIT"), fileType) { fileType = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().length >= 2,
                onClick = { onCreate(title, description, category, fileType, size, version, refCode, url) }
            ) { Text(if (initial == null) "PUBLISH" else "SAVE CHANGES", color = empyrGoldTextColor()) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = EmpyrUrgent) } }
    )
}

@Composable
private fun ChipSelectRow(
    options: List<String>,
    selected: String,
    labelOf: (String) -> String = { it },
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.chunked(3).forEach { chunk ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                chunk.forEach { option ->
                    FilterChip(
                        selected = selected == option,
                        onClick = { onSelect(option) },
                        modifier = Modifier.weight(1f).padding(horizontal = 1.dp),
                        label = {
                            Text(
                                text = labelOf(option),
                                maxLines = 2,
                                softWrap = true,
                                textAlign = TextAlign.Center,
                                fontSize = 9.sp,
                                lineHeight = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = EmpyrObsidian,
                            labelColor = empyrSecondaryTextColor(),
                            selectedContainerColor = EmpyrGoldContainer,
                            selectedLabelColor = empyrGoldTextColor()
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected == option,
                            borderColor = EmpyrDivider,
                            selectedBorderColor = EmpyrGold
                        )
                    )
                }
            }
        }
    }
}
