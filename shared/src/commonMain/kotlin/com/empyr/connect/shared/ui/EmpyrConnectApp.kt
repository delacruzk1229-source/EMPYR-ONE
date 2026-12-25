package com.empyr.connect.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import kotlinx.coroutines.launch

/**
 * Shared native application entry point.
 *
 * This intentionally uses the same Firebase Auth session and Firestore data
 * as the existing EMPYR project. Platform-specific sign-in UI is not faked:
 * until a platform host supplies its native Google sign-in adapter, signed-out
 * users are shown an explicit setup state rather than demo content.
 */
@Composable
fun EmpyrConnectApp() {
    val auth = Firebase.auth
    val user by auth.authStateChanged.collectAsState(initial = auth.currentUser)
    val scope = rememberCoroutineScope()

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val signedInUser = user
            if (signedInUser == null) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("EMPYR CONNECT", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Your account is not signed in on this device.",
                        modifier = Modifier.padding(top = 16.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "Native Google Sign-In must be connected for this platform before your existing EMPYR account can be opened. No demo account or sample data is used.",
                        modifier = Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("EMPYR CONNECT", style = MaterialTheme.typography.titleLarge)
                        Text(
                            signedInUser.displayName ?: signedInUser.email ?: signedInUser.uid,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = { scope.launch { auth.signOut() } }) { Text("Sign out") }
                    }
                    EmpyrMessagingScreen(
                        currentUserUid = signedInUser.uid,
                        currentUserScreenName = signedInUser.displayName ?: signedInUser.email.orEmpty(),
                    )
                }
            }
        }
    }
}
