package com.example.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AppUpdateDialog(
    state: AppUpdateUiState,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit
) {
    val downloading = state.stage == AppUpdateStage.DOWNLOADING
    val mandatory = state.info.mandatory

    AlertDialog(
        onDismissRequest = { if (!mandatory && !downloading) onDismiss() },
        title = {
            Text(
                when (state.stage) {
                    AppUpdateStage.DOWNLOADING -> "Downloading update"
                    AppUpdateStage.READY_TO_INSTALL -> "Update ready"
                    AppUpdateStage.PERMISSION_REQUIRED -> "Allow app updates"
                    AppUpdateStage.FAILED -> "Update could not be completed"
                    else -> "Latest version is now available!"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Version ${state.info.versionName}")
                when (state.stage) {
                    AppUpdateStage.DOWNLOADING -> {
                        CircularProgressIndicator(progress = { state.progress / 100f })
                        Text("Downloading… ${state.progress}%")
                    }
                    AppUpdateStage.READY_TO_INSTALL ->
                        Text("The update has been downloaded and verified. Continue to Android's installation screen to apply it.")
                    AppUpdateStage.PERMISSION_REQUIRED ->
                        Text("Allow EMPYR CONNECT to install updates in Android settings. Return here and tap Install update again.")
                    AppUpdateStage.FAILED ->
                        Text(state.message ?: "Please try again.")
                    else -> Text("Update EMPYR CONNECT to enjoy a smoother and more seamless experience. Get the latest version to benefit from the newest enhancements and improvements.")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onPrimaryAction,
                enabled = !downloading
            ) {
                Text(
                    when (state.stage) {
                        AppUpdateStage.DOWNLOADING -> "Downloading"
                        AppUpdateStage.READY_TO_INSTALL,
                        AppUpdateStage.PERMISSION_REQUIRED -> "Install update"
                        AppUpdateStage.FAILED -> "Try again"
                        else -> "Update Now"
                    }
                )
            }
        },
        dismissButton = {
            if (!mandatory && !downloading) {
                OutlinedButton(onClick = onDismiss) {
                    Text("Later")
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
