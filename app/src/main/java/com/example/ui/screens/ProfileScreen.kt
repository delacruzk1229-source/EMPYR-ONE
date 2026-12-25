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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.EventRegistration
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.signOutUser
import com.example.ui.components.DigitalMembershipCard
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrLoadingBox
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.OutlinedGoldButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.statusToneFor
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrDivider
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrUrgent
import com.example.ui.theme.EmpyrWhite

@Composable
fun ProfileScreen(
    profileState: UiState<UserProfile?>,
    isAdmin: Boolean,
    registrationsState: UiState<List<EventRegistration>>,
    onUpdateProfile: (String, String, String, String) -> Unit,
    onOpenAdmin: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var cardFlipped by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val activeRegs = (registrationsState as? UiState.Success)?.data.orEmpty()
        .filter { it.attendanceStatus != "CANCELLED" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian)
    ) {
        EmpyrTopBar(
            title = "Member Profile",
            subtitle = "Digital credential & standing"
        )

        when (profileState) {
            is UiState.Loading -> EmpyrLoadingBox("Loading digital credential...")
            is UiState.Error -> EmpyrErrorBanner(profileState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                if (profile == null) {
                    EmpyrLoadingBox("Initializing membership credential...")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            DigitalMembershipCard(
                                profile = profile,
                                flipped = cardFlipped,
                                onFlip = { cardFlipped = !cardFlipped },
                                modifier = Modifier.testTag("digital_membership_card")
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Flip, contentDescription = null, tint = EmpyrGold, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Tap card to ${if (cardFlipped) "view front" else "reveal verification seal"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmpyrGraySecondary
                                )
                            }
                        }

                        if (isAdmin) {
                            item {
                                MetallicGoldButton(
                                    text = "Open Administrator Console",
                                    onClick = onOpenAdmin,
                                    icon = Icons.Default.AdminPanelSettings,
                                    modifier = Modifier.fillMaxWidth().testTag("profile_open_admin_btn")
                                )
                            }
                        }

                        item {
                            EmpyrSurfaceCard(featured = true) {
                                SectionHeader(
                                    title = "Personal Dossier",
                                    actionLabel = "Edit",
                                    onAction = { showEditDialog = true }
                                )
                                Spacer(Modifier.height(6.dp))
                                DetailInfoRow("Full Name", profile.displayName)
                                DetailInfoRow("Member ID", profile.memberId)
                                DetailInfoRow("Designation", profile.position)
                                DetailInfoRow("Starship", profile.starshipName)
                                DetailInfoRow("Membership Tier", profile.tier)
                                DetailInfoRow("Standing", profile.membershipStatus)
                                DetailInfoRow("Email", profile.email ?: "Not provided")
                                DetailInfoRow("Phone", profile.phone?.takeIf { it.isNotBlank() } ?: "Not provided")
                                Spacer(Modifier.height(10.dp))
                                GoldHairlineDivider()
                                Spacer(Modifier.height(10.dp))
                                Text("BIOGRAPHY", style = MaterialTheme.typography.labelMedium, color = EmpyrGold)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    profile.bio.ifBlank { "Add an executive biography to complete your dossier." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = EmpyrGraySecondary
                                )
                            }
                        }

                        item {
                            SectionHeader(title = "Event Passes (${activeRegs.size})")
                        }

                        if (activeRegs.isEmpty()) {
                            item {
                                EmpyrSurfaceCard {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Event, contentDescription = null, tint = EmpyrGold, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text("No active event passes yet.", style = MaterialTheme.typography.bodyMedium, color = EmpyrGraySecondary)
                                    }
                                }
                            }
                        } else {
                            items(activeRegs, key = { it.id }) { reg ->
                                EmpyrSurfaceCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(reg.eventTitle, style = MaterialTheme.typography.titleMedium, color = EmpyrWhite)
                                            Text("Pass ID: ${reg.eventId.take(12).uppercase()}", style = MaterialTheme.typography.bodySmall, color = EmpyrGraySecondary)
                                        }
                                        StatusPill(label = reg.attendanceStatus, tone = statusToneFor(reg.attendanceStatus))
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(Modifier.height(6.dp))
                            OutlinedGoldButton(
                                text = "Edit Profile",
                                onClick = { showEditDialog = true },
                                icon = Icons.Default.Edit,
                                modifier = Modifier.fillMaxWidth().testTag("profile_edit_btn")
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedGoldButton(
                                text = "Sign Out",
                                onClick = {
                                    signOutUser(credentialManager, scope, onSignedOut)
                                },
                                icon = Icons.AutoMirrored.Filled.Logout,
                                modifier = Modifier.fillMaxWidth().testTag("profile_sign_out_btn")
                            )
                            Spacer(Modifier.height(18.dp))
                        }
                    }

                    if (showEditDialog) {
                        EditProfileDialog(
                            profile = profile,
                            onDismiss = { showEditDialog = false },
                            onSave = { name, bio, phone, pos ->
                                onUpdateProfile(name, bio, phone, pos)
                                showEditDialog = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var displayName by remember { mutableStateOf(profile.displayName) }
    var position by remember { mutableStateOf(profile.position) }
    var phone by remember { mutableStateOf(profile.phone.orEmpty()) }
    var bio by remember { mutableStateOf(profile.bio) }

    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = EmpyrGold,
        unfocusedBorderColor = EmpyrDivider,
        focusedTextColor = EmpyrWhite,
        unfocusedTextColor = EmpyrWhite,
        focusedLabelColor = EmpyrGoldBright,
        unfocusedLabelColor = EmpyrGraySecondary,
        cursorColor = EmpyrGoldBright
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmpyrCard,
        title = { Text("Update Member Dossier", color = EmpyrWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    colors = colors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = position,
                    onValueChange = { position = it },
                    label = { Text("Position / Title") },
                    singleLine = true,
                    colors = colors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Private Phone") },
                    singleLine = true,
                    colors = colors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Biography") },
                    maxLines = 4,
                    colors = colors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(displayName, bio, phone, position) },
                enabled = displayName.isNotBlank()
            ) { Text("SAVE", color = EmpyrGoldBright) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = EmpyrUrgent) }
        }
    )
}
