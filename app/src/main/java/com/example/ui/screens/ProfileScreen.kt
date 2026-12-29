package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.EventRegistration
import com.example.data.NameChangeRequest
import com.example.data.OFFICIAL_STARSHIP_NAME
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.signOutUser
import com.example.ui.components.DigitalMembershipCard
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrLoadingBox
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.OutlinedGoldButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.compressImageUriToBase64
import com.example.ui.components.saveTwoSidedMembershipCardPng
import com.example.ui.components.statusToneFor
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrUrgent
import com.example.ui.theme.LocalEmpyrDarkTheme
import java.text.DateFormatSymbols
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    profileState: UiState<UserProfile?>,
    isAdmin: Boolean,
    canApproveNameChanges: Boolean,
    canEditFullNameWithoutLimit: Boolean = false,
    nameChangeRequestsState: UiState<List<NameChangeRequest>>,
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    registrationsState: UiState<List<EventRegistration>>,
    onUpdateProfile: (String, String, String, String, String) -> Unit,
    onSubmitNameChange: (String, String) -> Unit,
    onReviewNameChangeRequest: (NameChangeRequest, Boolean) -> Unit,
    onUpdatePhoto: (String?, (Int) -> Unit, (Boolean) -> Unit) -> Unit = { _, progress, complete -> progress(100); complete(true) },
    onUpdateBirthday: (Long, Long, Boolean) -> Unit,
    onOpenVerifyQr: (String) -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenSelfConversation: () -> Unit = {},
    onMessage: (String) -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current

    var cardFlipped by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showBirthdayDialog by remember { mutableStateOf(false) }
    var showNameRequestsDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var savingCard by remember { mutableStateOf(false) }
    var uploadingPhoto by remember { mutableStateOf(false) }
    var deletingPhoto by remember { mutableStateOf(false) }
    var photoUploadProgress by remember { mutableStateOf(0) }
    var hasPhotoOverride by remember { mutableStateOf(false) }
    var displayedPhotoData by remember { mutableStateOf<String?>(null) }
    var photoDataBeforeOverride by remember { mutableStateOf<String?>(null) }
    var showFullNameWarning by remember { mutableStateOf(false) }
    var cropPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var cropZoom by remember { mutableStateOf(1f) }
    var cropOffsetX by remember { mutableStateOf(0f) }
    var cropOffsetY by remember { mutableStateOf(0f) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            cropPhotoUri = uri
            cropZoom = 1f
            cropOffsetX = 0f
            cropOffsetY = 0f
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    // Keep the optimistic photo state until a server snapshot reflects this
    // specific update. An older snapshot may already contain null (for deletion)
    // or the previous URL, so matching the displayed value alone is not enough.
    if (profile != null && hasPhotoOverride &&
        profile.photoData == displayedPhotoData &&
        profile.photoData != photoDataBeforeOverride
    ) {
        hasPhotoOverride = false
        photoDataBeforeOverride = null
    }
    val currentPhotoData = if (hasPhotoOverride) displayedPhotoData else profile?.photoData
    val activeRegs = (registrationsState as? UiState.Success)?.data.orEmpty()
        .filter { it.attendanceStatus != "CANCELLED" }
    val openEditProfile = {
        if (!canEditFullNameWithoutLimit && profile?.fullNameEditUsed != true) showFullNameWarning = true
        else showEditDialog = true
    }
    val cropPreviewSizePx = with(LocalDensity.current) { 250.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        EmpyrTopBar(
            title = "Profile",
            subtitle = "Profile photo, membership card & settings"
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
        when (profileState) {
            is UiState.Loading -> EmpyrLoadingBox("Loading membership card...")
            is UiState.Error -> EmpyrErrorBanner(profileState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                if (profile == null) {
                    EmpyrLoadingBox("Setting up your membership card...")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Profile Photo Upload / Change Card
                        item {
                            EmpyrSurfaceCard(
                                featured = false,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatarBadge(
                                        initials = profile.avatarInitials,
                                        size = 68.dp,
                                        highlightGold = true,
                                        photoData = currentPhotoData
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profile.publicScreenName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = cs.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "Profile Photo",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OutlinedGoldButton(
                                                text = when {
                                                    uploadingPhoto -> if (deletingPhoto) "Deleting..." else "Uploading..."
                                                    !currentPhotoData.isNullOrBlank() -> "Change photo"
                                                    else -> "Upload photo"
                                                },
                                                icon = Icons.Default.AddAPhoto,
                                                onClick = {
                                                    if (!uploadingPhoto) {
                                                        photoPicker.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("profile_upload_photo_btn")
                                            )
                                            if (!currentPhotoData.isNullOrBlank()) {
                                                IconButton(
                                                    onClick = {
                                                        if (!uploadingPhoto) {
                                                            uploadingPhoto = true
                                                            deletingPhoto = true
                                                            photoUploadProgress = 1
                                                            onUpdatePhoto(
                                                                null,
                                                                { percent -> scope.launch { photoUploadProgress = percent.coerceIn(1, 100) } },
                                                                { success ->
                                                                    uploadingPhoto = false
                                                                    deletingPhoto = false
                                                                    if (success) {
                                                                        photoDataBeforeOverride = profile?.photoData
                                                                        displayedPhotoData = null
                                                                        hasPhotoOverride = true
                                                                        photoUploadProgress = 100
                                                                        onRefresh()
                                                                    } else photoUploadProgress = 0
                                                                }
                                                            )
                                                        }
                                                    },
                                                    enabled = !uploadingPhoto,
                                                    modifier = Modifier.size(44.dp).testTag("profile_remove_photo_btn")
                                                ) {
                                                    Icon(
                                                        Icons.Default.DeleteOutline,
                                                        contentDescription = "Remove profile photo",
                                                        tint = if (uploadingPhoto) cs.onSurfaceVariant else EmpyrUrgent,
                                                        modifier = Modifier.size(21.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (uploadingPhoto) {
                                            Spacer(Modifier.height(7.dp))
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(if (deletingPhoto) "Deleting photo" else "Uploading photo", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                                Text("$photoUploadProgress%", style = MaterialTheme.typography.labelSmall, color = EmpyrGoldBright)
                                            }
                                            Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(99.dp)).background(cs.surfaceVariant)) {
                                                Box(modifier = Modifier.fillMaxWidth(photoUploadProgress.coerceIn(0, 100) / 100f).height(4.dp).background(EmpyrGold))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Flippable Digital Membership Card
                        item {
                            DigitalMembershipCard(
                                profile = profile,
                                flipped = cardFlipped,
                                onFlip = { cardFlipped = !cardFlipped },
                                modifier = Modifier.testTag("digital_membership_card")
                            )
                            Spacer(Modifier.height(8.dp))
                        }

                        // Card Actions: Save Both Sides PNG + Verify QR
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedGoldButton(
                                    text = if (savingCard) "Saving..." else "Save Card",
                                    onClick = {
                                        if (!savingCard) {
                                            savingCard = true
                                            scope.launch {
                                                try {
                                                    val result = withContext(Dispatchers.IO) {
                                                        saveTwoSidedMembershipCardPng(context, profile, isDarkTheme)
                                                    }
                                                    result.fold(
                                                        onSuccess = { name -> onMessage("Saved front & back card to Pictures/EMPYR CONNECT/$name") },
                                                        onFailure = { err -> onMessage(err.message ?: "Could not save card image.") }
                                                    )
                                                } catch (error: Exception) {
                                                    onMessage(error.message ?: "Could not save card image. Please try again.")
                                                } finally {
                                                    savingCard = false
                                                }
                                            }
                                        }
                                    },
                                    icon = Icons.Default.Download,
                                    modifier = Modifier.weight(1f).testTag("save_card_png_btn")
                                )
                                OutlinedGoldButton(
                                    text = "Verify QR",
                                    onClick = { onOpenVerifyQr(profile.verificationToken.orEmpty()) },
                                    icon = Icons.Default.QrCodeScanner,
                                    modifier = Modifier.weight(1f).testTag("verify_qr_btn")
                                )
                            }
                        }

                        // Appearance: Dark Mode / Light Mode toggle
                        item {
                            EmpyrSurfaceCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(
                                            imageVector = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                                            contentDescription = "Theme mode",
                                            tint = if (dark) EmpyrGoldBright else cs.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text("Appearance", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                            Text(
                                                text = if (isDarkTheme) "Dark Mode" else "Light Mode",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = isDarkTheme,
                                        onCheckedChange = onToggleTheme,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = cs.onPrimary,
                                            checkedTrackColor = EmpyrGold
                                        ),
                                        modifier = Modifier.testTag("theme_mode_switch")
                                    )
                                }
                            }
                        }

                        if (isAdmin) {
                            item {
                                MetallicGoldButton(
                                    text = "Open Admin Console",
                                    onClick = onOpenAdmin,
                                    icon = Icons.Default.AdminPanelSettings,
                                    modifier = Modifier.fillMaxWidth().testTag("profile_open_admin_btn")
                                )
                            }
                        }

                        if (canApproveNameChanges) {
                            item {
                                OutlinedGoldButton(
                                    text = "Name Change Requests (${(nameChangeRequestsState as? UiState.Success)?.data.orEmpty().size})",
                                    onClick = { showNameRequestsDialog = true },
                                    icon = Icons.Default.Edit,
                                    modifier = Modifier.fillMaxWidth().testTag("profile_name_change_requests_btn")
                                )
                            }
                        }

                        item {
                            EmpyrSurfaceCard(featured = false) {
                                SectionHeader(
                                    title = "Account Details",
                                    actionLabel = "Edit",
                                    onAction = { openEditProfile() }
                                )
                                Spacer(Modifier.height(6.dp))
                                DetailInfoRow("Full Name", (profile.fullName?.takeIf { it.isNotBlank() } ?: profile.displayName).formalDisplayText())
                                DetailInfoRow("EMPYR Screen Name", profile.publicScreenName.formalDisplayText())
                                DetailInfoRow("Username", profile.username?.takeIf { it.isNotBlank() }?.lowercase()?.let { "@$it" } ?: "Not set")
                                DetailInfoRow("Member ID", profile.memberId)
                                DetailInfoRow("Position", profile.position.formalDisplayText())
                                DetailInfoRow("Starship", OFFICIAL_STARSHIP_NAME)
                                DetailInfoRow("Tier", profile.tier.formalDisplayText())
                                DetailInfoRow("Status", profile.membershipStatus.formalDisplayText())
                                DetailInfoRow("Email", profile.email?.lowercase() ?: "Not provided")
                                DetailInfoRow("Phone", profile.phone?.takeIf { it.isNotBlank() } ?: "Not provided")
                                val bdayText = if (profile.birthdayMonth != null && profile.birthdayDay != null) {
                                    val monthName = DateFormatSymbols.getInstance(Locale.getDefault())
                                        .months.getOrNull(profile.birthdayMonth!!.toInt() - 1).orEmpty()
                                    "$monthName ${profile.birthdayDay}${if (profile.hideBirthday == true) " (Hidden)" else ""}"
                                } else "Not set"
                                DetailInfoRow("Birthday", bdayText)
                                Spacer(Modifier.height(10.dp))
                                GoldHairlineDivider()
                                Spacer(Modifier.height(10.dp))
                                Text("Bio", style = MaterialTheme.typography.labelMedium, color = if (dark) EmpyrGold else cs.primary)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    profile.bio.ifBlank { "Add a short bio to personalize your profile." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                TextButton(onClick = { showBirthdayDialog = true }) {
                                    Icon(Icons.Default.Cake, contentDescription = null, tint = if (dark) EmpyrGoldBright else cs.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Update Birthday & Privacy", color = if (dark) EmpyrGoldBright else cs.primary)
                                }
                            }
                        }

                        item {
                            SectionHeader(title = "Event Registrations (${activeRegs.size})")
                        }

                        if (activeRegs.isEmpty()) {
                            item {
                                EmpyrSurfaceCard {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Event, contentDescription = null, tint = EmpyrGold, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text("No active event registrations yet.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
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
                                            Text(reg.eventTitle, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                            Text("Pass ID: ${reg.eventId.take(12).uppercase()}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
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
                                onClick = { openEditProfile() },
                                icon = Icons.Default.Edit,
                                modifier = Modifier.fillMaxWidth().testTag("profile_edit_btn")
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedGoldButton(
                                text = "Sign Out",
                                onClick = { showSignOutDialog = true },
                                icon = Icons.AutoMirrored.Filled.Logout,
                                modifier = Modifier.fillMaxWidth().testTag("profile_sign_out_btn")
                            )
                            Spacer(Modifier.height(18.dp))
                        }
                    }

                    if (showSignOutDialog) {
                        AlertDialog(
                            onDismissRequest = { showSignOutDialog = false },
                            containerColor = cs.surface,
                            title = { Text("Sign Out?", color = cs.onSurface) },
                            text = {
                                Text(
                                    "Are you sure you want to sign out of EMPYR CONNECT?",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurfaceVariant
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        showSignOutDialog = false
                                        signOutUser(credentialManager, scope, onSignedOut)
                                    },
                                    modifier = Modifier.testTag("confirm_sign_out_btn")
                                ) {
                                    Text("SIGN OUT", color = EmpyrUrgent)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showSignOutDialog = false }) {
                                    Text("CANCEL", color = if (dark) EmpyrGoldBright else cs.primary)
                                }
                            }
                        )
                    }

                    if (showFullNameWarning) {
                        AlertDialog(
                            onDismissRequest = { showFullNameWarning = false },
                            containerColor = cs.surface,
                            title = { Text("One-Time Full Name Change", color = cs.onSurface) },
                            text = {
                                Text(
                                    "Please check your Full Name carefully before saving. Standard Members can change their Full Name only once. After a successful change, it cannot be changed again. Your EMPYR Screen Name and Username are separate.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurfaceVariant
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = { showFullNameWarning = false; showEditDialog = true }) {
                                    Text("CONTINUE", color = if (dark) EmpyrGoldBright else cs.primary)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showFullNameWarning = false }) { Text("CANCEL", color = EmpyrUrgent) }
                            }
                        )
                    }

                    if (showEditDialog) {
                        EditProfileDialog(
                            profile = profile,
                            canEditFullNameWithoutLimit = canEditFullNameWithoutLimit,
                            onDismiss = { showEditDialog = false },
                            onSave = { fullName, screenName, username, bio, phone ->
                                if (fullName.trim() != (profile.fullName?.takeIf { it.isNotBlank() } ?: profile.displayName).trim()) {
                                    onSubmitNameChange("FULL_NAME", fullName)
                                }
                                if (screenName.trim() != profile.publicScreenName.trim()) {
                                    onSubmitNameChange("EMPYR_SCREEN_NAME", screenName)
                                }
                                onUpdateProfile(profile.publicScreenName, bio, phone, profile.position, username)
                                showEditDialog = false
                            }
                        )
                    }

                    if (showBirthdayDialog) {
                        EditBirthdayDialog(
                            profile = profile,
                            onDismiss = { showBirthdayDialog = false },
                            onSave = { month, day, hidden ->
                                onUpdateBirthday(month, day, hidden)
                                showBirthdayDialog = false
                            }
                        )
                    }

                    if (showNameRequestsDialog && canApproveNameChanges) {
                        NameChangeRequestsDialog(
                            requestsState = nameChangeRequestsState,
                            onDismiss = { showNameRequestsDialog = false },
                            onReview = onReviewNameChangeRequest
                        )
                    }
                }
            }
        }
        }
    }

    cropPhotoUri?.let { uri ->
        val previewBitmap = remember(uri, cropZoom, cropOffsetX, cropOffsetY) {
            runCatching { cropSquarePhoto(context, uri, cropZoom, cropOffsetX, cropOffsetY) }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { cropPhotoUri = null },
            containerColor = cs.surface,
            title = { Text("Crop Profile Photo", color = cs.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (previewBitmap != null) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(14.dp))
                                .pointerInput(uri) {
                                    detectTransformGestures { _, pan, zoomChange, _ ->
                                        cropZoom = (cropZoom * zoomChange).coerceIn(1f, 3f)
                                        cropOffsetX = (cropOffsetX - pan.x / cropPreviewSizePx * 2f).coerceIn(-1f, 1f)
                                        cropOffsetY = (cropOffsetY - pan.y / cropPreviewSizePx * 2f).coerceIn(-1f, 1f)
                                    }
                                }
                        ) {
                            Image(bitmap = previewBitmap.asImageBitmap(), contentDescription = "Move and zoom profile photo crop preview", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        }
                    } else {
                        Text("Could not preview this image. Please choose another photo.", color = cs.error)
                    }
                    Text("Pinch to zoom in or out. Drag the photo left, right, up, or down to position it.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(enabled = previewBitmap != null && !uploadingPhoto, onClick = {
                    val finalBitmap = previewBitmap ?: return@TextButton
                    uploadingPhoto = true
                    deletingPhoto = false
                    photoUploadProgress = 1
                    scope.launch {
                        val encoded = withContext(Dispatchers.IO) {
                            ByteArrayOutputStream().use { output ->
                                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)
                                Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                            }
                        }
                        cropPhotoUri = null
                        onUpdatePhoto(
                            encoded,
                            { percent -> scope.launch { photoUploadProgress = percent.coerceIn(1, 100) } },
                            { success ->
                                uploadingPhoto = false
                                deletingPhoto = false
                                if (success) {
                                    photoDataBeforeOverride = profile?.photoData
                                    displayedPhotoData = encoded
                                    hasPhotoOverride = true
                                    photoUploadProgress = 100
                                    onRefresh()
                                } else photoUploadProgress = 0
                            }
                        )
                    }
                }) { Text(if (uploadingPhoto) "Saving..." else "Save Photo") }
            },
            dismissButton = { TextButton(onClick = { cropPhotoUri = null }) { Text("Cancel") } }
        )
    }
}

private fun cropSquarePhoto(context: android.content.Context, uri: Uri, zoom: Float, offsetX: Float, offsetY: Float): Bitmap {
    val source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        ?: error("Could not open selected image.")
    val side = (minOf(source.width, source.height) / zoom.coerceIn(1f, 3f)).toInt().coerceAtLeast(1)
    val maxX = (source.width - side).coerceAtLeast(0)
    val maxY = (source.height - side).coerceAtLeast(0)
    val left = ((maxX / 2f) + (offsetX.coerceIn(-1f, 1f) * maxX / 2f)).toInt().coerceIn(0, maxX)
    val top = ((maxY / 2f) + (offsetY.coerceIn(-1f, 1f) * maxY / 2f)).toInt().coerceIn(0, maxY)
    val cropped = Bitmap.createBitmap(source, left, top, side, side)
    val output = Bitmap.createScaledBitmap(cropped, 512, 512, true)
    if (output !== cropped && cropped !== source) cropped.recycle()
    if (output !== source) source.recycle()
    return output
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    canEditFullNameWithoutLimit: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    var fullName by remember { mutableStateOf(profile.fullName?.takeIf { it.isNotBlank() } ?: profile.displayName) }
    var screenName by remember { mutableStateOf(profile.publicScreenName) }
    var username by remember { mutableStateOf(profile.username.orEmpty()) }
    var phone by remember { mutableStateOf(profile.phone.orEmpty()) }
    var bio by remember { mutableStateOf(profile.bio) }
    val fullNameLocked = profile.fullNameEditUsed == true && !canEditFullNameWithoutLimit

    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = EmpyrGold,
        unfocusedBorderColor = cs.outlineVariant,
        focusedTextColor = cs.onSurface,
        unfocusedTextColor = cs.onSurface,
        focusedLabelColor = if (dark) EmpyrGoldBright else cs.primary,
        unfocusedLabelColor = cs.onSurfaceVariant,
        cursorColor = EmpyrGoldBright
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = { Text("Edit Profile", color = cs.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it.take(100) },
                    label = { Text("Full Name") },
                    supportingText = {
                        Text(if (canEditFullNameWithoutLimit) "Your position allows unlimited Full Name updates."
                            else if (fullNameLocked) "Your one-time Full Name edit has already been used."
                            else "One-time change for standard Members. Check carefully before saving.")
                    },
                    enabled = !fullNameLocked,
                    singleLine = true,
                    colors = colors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = screenName,
                    onValueChange = { screenName = it.take(100) },
                    label = { Text("EMPYR Screen Name") },
                    supportingText = { Text("Changes require leadership approval unless you hold an authorized leadership role.") },
                    singleLine = true,
                    colors = colors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { value -> username = value.lowercase().filter { it.isLetterOrDigit() || it in "._-" }.take(40) },
                    label = { Text("Username") },
                    supportingText = { Text("3–40 characters. Letters, numbers, dots, underscores, and hyphens.") },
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
                    label = { Text("Bio") },
                    maxLines = 4,
                    colors = colors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(fullName, screenName, username, bio, phone) },
                enabled = screenName.isNotBlank() && username.length >= 3 && (fullNameLocked || fullName.isNotBlank())
            ) { Text("SAVE", color = if (dark) EmpyrGoldBright else cs.primary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = EmpyrUrgent) }
        }
    )
}

@Composable
private fun NameChangeRequestsDialog(
    requestsState: UiState<List<NameChangeRequest>>,
    onDismiss: () -> Unit,
    onReview: (NameChangeRequest, Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val requests = (requestsState as? UiState.Success)?.data.orEmpty()
        .filter { it.status == "PENDING" }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = { Text("Name Change Requests", color = cs.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (requestsState) {
                    is UiState.Loading -> Text("Loading requests...", color = cs.onSurfaceVariant)
                    is UiState.Error -> Text(requestsState.message, color = cs.error)
                    is UiState.Success -> {
                        if (requests.isEmpty()) {
                            Text("There are no pending name change requests.", color = cs.onSurfaceVariant)
                        } else {
                            LazyColumn(
                                modifier = Modifier.height(360.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(requests, key = { it.id }) { request ->
                                    EmpyrSurfaceCard {
                                        Text(request.requesterName, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                                        Text(
                                            request.field.replace('_', ' '),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = empyrGoldTextColor()
                                        )
                                        Text("Current: ${request.currentValue}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                        Text("Requested: ${request.requestedValue}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(onClick = { onReview(request, false) }) {
                                                Text("REJECT", color = EmpyrUrgent)
                                            }
                                            TextButton(onClick = { onReview(request, true) }) {
                                                Text("APPROVE", color = empyrGoldTextColor())
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("CLOSE", color = empyrGoldTextColor()) }
        }
    )
}

@Composable
private fun EditBirthdayDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (Long, Long, Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    var selectedBirthdayMillis by remember {
        mutableStateOf(
            if (profile.birthdayMonth != null && profile.birthdayDay != null) {
                empyrDateMillis(2000, profile.birthdayMonth!!.toInt(), profile.birthdayDay!!.toInt())
            } else null
        )
    }
    var hidden by remember { mutableStateOf(profile.hideBirthday ?: false) }

    val birthdayParts = selectedBirthdayMillis?.let(::empyrDateParts)
    val valid = birthdayParts != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = { Text("Birthday & Privacy", color = cs.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Birth year is never shown to other members.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                EmpyrCalendarDateField(
                    value = selectedBirthdayMillis?.let(::empyrFormatDate).orEmpty(),
                    initialDateMillis = selectedBirthdayMillis,
                    label = "Birthday",
                    onDateSelected = { selectedBirthdayMillis = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = hidden,
                        onCheckedChange = { hidden = it },
                        colors = CheckboxDefaults.colors(checkedColor = EmpyrGold)
                    )
                    Text("Hide my birthday from other members", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { birthdayParts?.let { onSave(it.first, it.second, hidden) } },
                enabled = valid
            ) { Text("SAVE", color = if (dark) EmpyrGoldBright else cs.primary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = EmpyrUrgent) }
        }
    )
}


private fun String.formalDisplayText(): String = trim().split(Regex("\\s+")).joinToString(" ") { word ->
    word.lowercase().replaceFirstChar { it.uppercase() }
}
