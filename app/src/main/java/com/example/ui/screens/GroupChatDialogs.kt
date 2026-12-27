package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Conversation
import com.example.data.DirectoryMember
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.compressImageUriToBase64
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrUrgent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CreateGroupChatDialog(
    currentUserId: String,
    directoryMembers: List<DirectoryMember>,
    onDismiss: () -> Unit,
    onCreate: (groupName: String, groupPhotoBase64: String?, selectedMembers: List<DirectoryMember>) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var groupName by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var photoBase64 by remember { mutableStateOf<String?>(null) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var processingPhoto by remember { mutableStateOf(false) }
    val selectedUids = remember { mutableStateListOf<String>() }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processingPhoto = true
            photoError = null
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    compressImageUriToBase64(context, uri, maxDim = 360, maxBytes = 200_000)
                }
                processingPhoto = false
                res.fold(
                    onSuccess = { (b64, _) -> photoBase64 = b64 },
                    onFailure = { photoError = it.message ?: "Unable to load selected photo." }
                )
            }
        }
    }

    val eligibleMembers = remember(directoryMembers, currentUserId, search) {
        directoryMembers.filter {
            it.ownerUid.isNotBlank() &&
                it.ownerUid != currentUserId &&
                (it.status == "ACTIVE" || it.status == "HONORARY") &&
                (search.isBlank() || it.publicScreenName.contains(search, ignoreCase = true))
        }
    }

    val groupInitials = remember(groupName) {
        groupName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "GC" }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = { Text("Create Group Chat", color = cs.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // GC Display Picture selector
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MemberAvatarBadge(
                        initials = groupInitials,
                        size = 56.dp,
                        highlightGold = true,
                        photoData = photoBase64
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = !processingPhoto,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("gc_pick_photo_btn")
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.width(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    processingPhoto -> "Loading..."
                                    photoBase64 != null -> "Change GC Photo"
                                    else -> "Add GC Photo"
                                }
                            )
                        }
                        if (photoBase64 != null) {
                            TextButton(onClick = { photoBase64 = null }) {
                                Text("Remove photo", color = EmpyrUrgent)
                            }
                        }
                    }
                }
                photoError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = EmpyrUrgent)
                }

                OutlinedTextField(
                    value = groupName,
                    onValueChange = { if (it.length <= 60) groupName = it },
                    label = { Text("Group Chat Name") },
                    placeholder = { Text("e.g. Command Briefing") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("gc_name_input")
                )

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search approved members...") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Live Preview",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = empyrGoldTextColor()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MemberAvatarBadge(
                        initials = groupInitials,
                        size = 48.dp,
                        highlightGold = true,
                        photoData = photoBase64
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            groupName.ifBlank { "Your Group Name" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = cs.onSurface
                        )
                        Text(
                            "${selectedUids.size + 1} members including you",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                if (selectedUids.isNotEmpty()) {
                    Text(
                        "Selected members: " + directoryMembers.filter { it.ownerUid in selectedUids }
                            .joinToString(", ") { it.publicScreenName },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }

                Text(
                    text = "Members (${selectedUids.size} selected)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = empyrGoldTextColor()
                )

                if (eligibleMembers.isEmpty()) {
                    Text(
                        "No matching approved members found.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(eligibleMembers, key = { it.ownerUid }) { member ->
                            val checked = member.ownerUid in selectedUids
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        if (checked) selectedUids.remove(member.ownerUid)
                                        else selectedUids.add(member.ownerUid)
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        if (isChecked) {
                                            if (!checked) selectedUids.add(member.ownerUid)
                                        } else {
                                            selectedUids.remove(member.ownerUid)
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = EmpyrGoldBright)
                                )
                                MemberAvatarBadge(
                                    initials = member.avatarInitials,
                                    size = 34.dp,
                                    photoData = member.photoData
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    member.publicScreenName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = groupName.isNotBlank() && selectedUids.isNotEmpty() && !processingPhoto,
                onClick = {
                    val chosen = directoryMembers.filter { it.ownerUid in selectedUids }
                    onCreate(groupName.trim(), photoBase64, chosen)
                },
                modifier = Modifier.testTag("gc_create_confirm_btn")
            ) {
                Text("CREATE", color = if (groupName.isNotBlank() && selectedUids.isNotEmpty()) EmpyrGoldBright else cs.onSurfaceVariant)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = cs.onSurfaceVariant) }
        }
    )
}

@Composable
fun EditGroupChatDialog(
    conversation: Conversation,
    onDismiss: () -> Unit,
    onSave: (groupName: String, groupPhotoBase64: String?) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var groupName by remember { mutableStateOf(conversation.groupName.orEmpty()) }
    var photoBase64 by remember { mutableStateOf(conversation.groupPhotoData?.takeIf { it.isNotBlank() }) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var processingPhoto by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processingPhoto = true
            photoError = null
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    compressImageUriToBase64(context, uri, maxDim = 360, maxBytes = 200_000)
                }
                processingPhoto = false
                res.fold(
                    onSuccess = { (b64, _) -> photoBase64 = b64 },
                    onFailure = { photoError = it.message ?: "Unable to load selected photo." }
                )
            }
        }
    }

    val groupInitials = remember(groupName) {
        groupName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "GC" }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = { Text("Group Settings", color = cs.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MemberAvatarBadge(
                        initials = groupInitials,
                        size = 56.dp,
                        highlightGold = true,
                        photoData = photoBase64
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = !processingPhoto,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.width(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (processingPhoto) "Loading..." else "Change Photo")
                        }
                        if (photoBase64 != null) {
                            TextButton(onClick = { photoBase64 = null }) {
                                Text("Remove photo", color = EmpyrUrgent)
                            }
                        }
                    }
                }
                photoError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = EmpyrUrgent)
                }
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { if (it.length <= 60) groupName = it },
                    label = { Text("Group Chat Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Participants (${conversation.participantUids.size})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = empyrGoldTextColor()
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    conversation.participantUids.forEach { uid ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MemberAvatarBadge(
                                initials = conversation.participantInitials[uid] ?: "EM",
                                size = 28.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = conversation.participantNames[uid] ?: "Member",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = groupName.isNotBlank() && !processingPhoto,
                onClick = { onSave(groupName.trim(), photoBase64) }
            ) {
                Text("SAVE", color = if (groupName.isNotBlank()) EmpyrGoldBright else cs.onSurfaceVariant)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = cs.onSurfaceVariant) }
        }
    )
}
