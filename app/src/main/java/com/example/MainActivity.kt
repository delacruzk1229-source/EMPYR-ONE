package com.example

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ui.components.FlowingGoldLoadingScreen
import com.example.ui.navigation.AppContent
import kotlinx.coroutines.delay
import com.example.ui.theme.EmpyrOneTheme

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

            LaunchedEffect(isDarkTheme) {
                applySystemBars(isDarkTheme)
            }

            EmpyrOneTheme(darkTheme = isDarkTheme) {
                var showStartupLoading by remember { mutableStateOf(true) }
                var loadingCycle by remember { mutableIntStateOf(0) }
                LaunchedEffect(loadingCycle) {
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
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractVerifyToken(intent)?.let { deepLinkTokenState.value = it }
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
    }
}
