package com.example.ui.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DownloadPortalConfig
import com.example.data.OFFICIAL_DOWNLOAD_URL
import com.example.data.DEFAULT_ANDROID_APK_URL
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.OutlinedGoldButton
import com.example.ui.components.RealQrCodeImage
import com.example.ui.components.SectionHeader
import com.example.ui.components.generateQrBitmap
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.LocalEmpyrDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DownloadPortalAdminSection(
    config: DownloadPortalConfig,
    isBusy: Boolean,
    onSave: (DownloadPortalConfig) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val dark = LocalEmpyrDarkTheme.current
    var showResetConfirm by remember { mutableStateOf(false) }

    var latestVersion by remember(config.latestVersion) { mutableStateOf(config.latestVersion) }
    var releaseDate by remember(config.releaseDate) { mutableStateOf(config.releaseDate) }
    var minRequirements by remember(config.minRequirements) { mutableStateOf(config.minRequirements) }
    var releaseNotes by remember(config.releaseNotes) { mutableStateOf(config.releaseNotes) }
    var androidStatus by remember(config.androidStatus) { mutableStateOf(config.androidStatus) }
    var androidUrl by remember(config.androidUrl) {
        mutableStateOf(
            if (config.androidUrl.isBlank() || config.androidUrl.contains("download.empyrinternational.com", ignoreCase = true)) {
                DEFAULT_ANDROID_APK_URL
            } else config.androidUrl
        )
    }
    var iosStatus by remember(config.iosStatus) { mutableStateOf(config.iosStatus) }
    var iosUrl by remember(config.iosUrl) { mutableStateOf(config.iosUrl) }
    var webStatus by remember(config.webStatus) { mutableStateOf(config.webStatus) }
    var webUrl by remember(config.webUrl) { mutableStateOf(config.webUrl) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Official QR Code Card (always points to https://download.empyrinternational.com)
        EmpyrSurfaceCard(featured = true) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SectionHeader(title = "Official Download QR Code")
                Spacer(Modifier.height(6.dp))
                Text(
                    OFFICIAL_DOWNLOAD_URL,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (dark) EmpyrGoldBright else cs.primary
                )
                Spacer(Modifier.height(10.dp))
                RealQrCodeImage(
                    content = OFFICIAL_DOWNLOAD_URL,
                    contentDescription = "Official QR code for $OFFICIAL_DOWNLOAD_URL",
                    modifier = Modifier
                        .size(164.dp)
                        .border(2.dp, EmpyrGold, RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.height(12.dp))
                OutlinedGoldButton(
                    text = "Save Portal QR (PNG)",
                    icon = Icons.Default.Download,
                    onClick = {
                        scope.launch {
                            val res = withContext(Dispatchers.IO) { savePortalQrPng(context) }
                            res.fold(
                                onSuccess = { name -> onMessage("Saved QR code to Pictures/EMPYR CONNECT/$name") },
                                onFailure = { err -> onMessage(err.message ?: "Failed to save QR code.") }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("admin_save_portal_qr_btn")
                )
            }
        }

        // Download Portal Configuration Form
        EmpyrSurfaceCard(featured = true) {
            SectionHeader(title = "Portal Settings")
            Spacer(Modifier.height(4.dp))
            Text(
                "Changes sync live to $OFFICIAL_DOWNLOAD_URL. All URLs must start with https://.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = latestVersion,
                onValueChange = { latestVersion = it },
                label = { Text("Latest Version") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = releaseDate,
                onValueChange = { releaseDate = it },
                label = { Text("Release Date") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = minRequirements,
                onValueChange = { minRequirements = it },
                label = { Text("Minimum Requirements") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = releaseNotes,
                onValueChange = { releaseNotes = it },
                label = { Text("What's New (Release Notes)") },
                minLines = 3,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))
            GoldHairlineDivider()
            Spacer(Modifier.height(10.dp))

            Text("Android Status", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("APK", "PLAY_STORE", "COMING_SOON").forEach { st ->
                    FilterChip(
                        selected = androidStatus == st,
                        onClick = { androidStatus = st },
                        label = { Text(st.replace("_", " ")) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = androidUrl,
                onValueChange = { androidUrl = it },
                label = { Text("Android URL (HTTPS)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            Text("iOS Status", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("COMING_SOON", "PUBLISHED").forEach { st ->
                    FilterChip(
                        selected = iosStatus == st,
                        onClick = { iosStatus = st },
                        label = { Text(st.replace("_", " ")) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = iosUrl,
                onValueChange = { iosUrl = it },
                label = { Text("iOS App Store URL (HTTPS)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            Text("Web Status", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("COMING_SOON", "PUBLISHED").forEach { st ->
                    FilterChip(
                        selected = webStatus == st,
                        onClick = { webStatus = st },
                        label = { Text(st.replace("_", " ")) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = webUrl,
                onValueChange = { webUrl = it },
                label = { Text("Web App URL (HTTPS)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))
            MetallicGoldButton(
                text = "Save Portal Settings",
                icon = Icons.Default.Save,
                loading = isBusy,
                onClick = {
                    onSave(
                        DownloadPortalConfig(
                            latestVersion = latestVersion,
                            releaseDate = releaseDate,
                            releaseNotes = releaseNotes,
                            minRequirements = minRequirements,
                            androidStatus = androidStatus,
                            androidUrl = androidUrl,
                            iosStatus = iosStatus,
                            iosUrl = iosUrl,
                            webStatus = webStatus,
                            webUrl = webUrl
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("admin_save_portal_btn")
            )
            Spacer(Modifier.height(8.dp))
            OutlinedGoldButton(
                text = "Reset Portal to Official Defaults",
                onClick = { showResetConfirm = true },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Portal Settings?") },
            text = { Text("This restores the official EMPYR CONNECT portal defaults. It does not delete or disable the portal.") },
            confirmButton = {
                TextButton(onClick = {
                    val defaults = DownloadPortalConfig()
                    latestVersion = defaults.latestVersion
                    releaseDate = defaults.releaseDate
                    releaseNotes = defaults.releaseNotes
                    minRequirements = defaults.minRequirements
                    androidStatus = defaults.androidStatus
                    androidUrl = defaults.androidUrl
                    iosStatus = defaults.iosStatus
                    iosUrl = defaults.iosUrl
                    webStatus = defaults.webStatus
                    webUrl = defaults.webUrl
                    onSave(defaults)
                    onMessage("Portal settings reset to official defaults.")
                    showResetConfirm = false
                }) { Text("RESET", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("CANCEL") }
            }
        )
    }
}

private fun savePortalQrPng(context: Context): Result<String> {
    return try {
        val bmp = generateQrBitmap(OFFICIAL_DOWNLOAD_URL, 1024)
            ?: return Result.failure(IllegalStateException("Could not generate QR image."))
        val filename = "EMPYR_CONNECT_Download_QR.png"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/EMPYR CONNECT")
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return Result.failure(IllegalStateException("Unable to save QR image."))
        resolver.openOutputStream(uri)?.use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        Result.success(filename)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
