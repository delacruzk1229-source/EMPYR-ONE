package com.example

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.ui.components.FlowingGoldLoadingScreen
import com.example.ui.navigation.AppContent
import com.example.ui.theme.EmpyrOneTheme
import com.example.updates.AppUpdateDialog
import com.example.updates.AppUpdateManager
import com.example.updates.AppUpdateStage
import com.example.updates.AppUpdateUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class MainActivity : ComponentActivity() {
    private var deepLinkTokenState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deepLinkTokenState.value = extractVerifyToken(intent)

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialDark = prefs.getString(KEY_THEME_MODE, "DARK") != "LIGHT"
        applySystemBars(initialDark)

        setContent {
            var isDarkTheme by remember { mutableStateOf(initialDark) }
            val verifyToken by deepLinkTokenState
            var updateState by remember { mutableStateOf<AppUpdateUiState?>(null) }
            var lastUpdateCheckAt by remember { mutableLongStateOf(0L) }
            var isCheckingForUpdate by remember { mutableStateOf(false) }
            val updateManager = remember { AppUpdateManager(this@MainActivity) }
            val updateScope = rememberCoroutineScope()

            // Check on launch and when the user returns to the foreground. The cooldown
            // avoids repeated network requests or reopening a prompt after a quick resume.
            DisposableEffect(this@MainActivity) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        val now = SystemClock.elapsedRealtime()
                        val cooldownElapsed = lastUpdateCheckAt == 0L ||
                            now - lastUpdateCheckAt >= UPDATE_CHECK_COOLDOWN_MS
                        if (updateState == null && !isCheckingForUpdate && cooldownElapsed) {
                            isCheckingForUpdate = true
                            lastUpdateCheckAt = now
                            updateScope.launch {
                                try {
                                    // Let the existing startup screen finish before showing a prompt.
                                    delay(5_000L)

                                    // Suspend without polling if the app is backgrounded.
                                    awaitResumed()
                                    // Start the cooldown when the check actually begins in
                                    // the foreground, not while the app is backgrounded.
                                    lastUpdateCheckAt = SystemClock.elapsedRealtime()

                                    if (updateState == null) {
                                        val result = runCatching { updateManager.checkForUpdate() }
                                        result.onSuccess { info ->
                                            if (info != null) {
                                                // The network request may finish after the user
                                                // backgrounds the app. Wait for foreground again
                                                // before displaying the update prompt.
                                                awaitResumed()
                                                if (updateState == null) {
                                                    updateState = AppUpdateUiState(
                                                        info,
                                                        AppUpdateStage.AVAILABLE
                                                    )
                                                }
                                            }
                                        }.onFailure {
                                            // Retry on a later foreground transition after a
                                            // temporary network or manifest error.
                                            lastUpdateCheckAt = 0L
                                        }
                                    }
                                } finally {
                                    isCheckingForUpdate = false
                                }
                            }
                        }
                    }
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }

            androidx.compose.runtime.LaunchedEffect(isDarkTheme) {
                applySystemBars(isDarkTheme)
            }

            EmpyrOneTheme(darkTheme = isDarkTheme) {
                var showStartupLoading by remember { mutableStateOf(true) }
                var loadingCycle by remember { mutableIntStateOf(0) }
                androidx.compose.runtime.LaunchedEffect(loadingCycle) {
                    showStartupLoading = true
                    delay(5_000L)
                    showStartupLoading = false
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    AppContent(
                        isDarkTheme = isDarkTheme,
                        onSignedOut = { loadingCycle++ },
                        onThemeModeChanged = { mode ->
                            val dark = mode != "LIGHT"
                            isDarkTheme = dark
                            prefs.edit().putString(KEY_THEME_MODE, if (dark) "DARK" else "LIGHT").apply()
                        },
                        deepLinkVerifyToken = verifyToken,
                        onConsumeDeepLink = { deepLinkTokenState.value = null }
                    )
                    if (showStartupLoading) {
                        FlowingGoldLoadingScreen()
                    }
                    updateState?.let { state ->
                        AppUpdateDialog(
                            state = state,
                            onDismiss = { updateState = null },
                            onPrimaryAction = {
                                when (state.stage) {
                                    AppUpdateStage.AVAILABLE, AppUpdateStage.FAILED -> {
                                        updateScope.launch {
                                            updateState = state.copy(
                                                stage = AppUpdateStage.DOWNLOADING,
                                                progress = 0,
                                                message = null
                                            )
                                            runCatching {
                                                updateManager.downloadUpdate(state.info) { progress ->
                                                    updateState = state.copy(
                                                        stage = AppUpdateStage.DOWNLOADING,
                                                        progress = progress
                                                    )
                                                }
                                            }.onSuccess {
                                                updateState = state.copy(
                                                    stage = AppUpdateStage.READY_TO_INSTALL,
                                                    progress = 100
                                                )
                                                if (updateManager.canInstallPackages()) {
                                                    runCatching { updateManager.installDownloadedUpdate() }
                                                        .onSuccess { installerOpened ->
                                                            // Opening Android's installer is not proof that
                                                            // the user completed the installation. Keep the
                                                            // dialog available if they cancel the installer.
                                                            updateState = if (installerOpened) {
                                                                state.copy(stage = AppUpdateStage.READY_TO_INSTALL)
                                                            } else {
                                                                state.copy(stage = AppUpdateStage.PERMISSION_REQUIRED)
                                                            }
                                                        }
                                                        .onFailure { error ->
                                                            updateState = state.copy(
                                                                stage = AppUpdateStage.FAILED,
                                                                message = error.message
                                                            )
                                                        }
                                                } else {
                                                    updateState = state.copy(
                                                        stage = AppUpdateStage.PERMISSION_REQUIRED
                                                    )
                                                    runCatching { updateManager.openInstallPermissionSettings() }
                                                        .onFailure { error ->
                                                            updateState = state.copy(
                                                                stage = AppUpdateStage.FAILED,
                                                                message = error.message ?: "Could not open Android install permission settings."
                                                            )
                                                        }
                                                }
                                            }.onFailure { error ->
                                                updateState = state.copy(
                                                    stage = AppUpdateStage.FAILED,
                                                    message = error.message
                                                )
                                            }
                                        }
                                    }
                                    AppUpdateStage.READY_TO_INSTALL,
                                    AppUpdateStage.PERMISSION_REQUIRED -> {
                                        runCatching { updateManager.installDownloadedUpdate() }
                                            .onSuccess { installerOpened ->
                                                // The boolean only confirms that Android's installer
                                                // was opened, not that the user accepted the update.
                                                updateState = if (installerOpened) {
                                                    state.copy(stage = AppUpdateStage.READY_TO_INSTALL)
                                                } else {
                                                    state.copy(stage = AppUpdateStage.PERMISSION_REQUIRED)
                                                }
                                            }
                                            .onFailure { error ->
                                                updateState = state.copy(
                                                    stage = AppUpdateStage.FAILED,
                                                    message = error.message
                                                )
                                            }
                                    }
                                    AppUpdateStage.DOWNLOADING -> Unit
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractVerifyToken(intent)?.let { deepLinkTokenState.value = it }
    }

    private suspend fun awaitResumed() {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return

        suspendCancellableCoroutine<Unit> { continuation ->
            val observer = object : LifecycleEventObserver {
                override fun onStateChanged(source: androidx.lifecycle.LifecycleOwner, event: Lifecycle.Event) {
                    if (event == Lifecycle.Event.ON_RESUME && continuation.isActive) {
                        lifecycle.removeObserver(this)
                        continuation.resume(Unit)
                    }
                }
            }
            lifecycle.addObserver(observer)
            continuation.invokeOnCancellation {
                lifecycle.removeObserver(observer)
            }
        }
    }

    private fun applySystemBars(dark: Boolean) {
        val style = if (dark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    private fun extractVerifyToken(intent: Intent?): String? {
        val data = intent?.data ?: return null
        if (data.scheme.equals("empyrconnect", ignoreCase = true) &&
            data.host.equals("verify", ignoreCase = true)
        ) {
            return data.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }
        }
        return null
    }

    companion object {
        const val PREFS_NAME = "empyr_prefs"
        const val KEY_THEME_MODE = "theme_mode"
        private const val UPDATE_CHECK_COOLDOWN_MS = 15 * 60 * 1_000L
    }
}
