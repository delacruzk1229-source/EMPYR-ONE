package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

/** Ensure Firebase ID tokens carry the Supabase-required authenticated role. */
private suspend fun ensureSupabaseAuthenticatedRole() {
    val user = Firebase.auth.currentUser ?: throw IllegalStateException("Sign in first.")
    val currentToken = user.getIdToken(false).await()
    if (currentToken.claims["role"] == "authenticated") return

    val result = FirebaseFunctions.getInstance("us-central1")
        .getHttpsCallable("ensureSupabaseAuthenticatedRole")
        .call()
        .await()
    val resultData = result.data as? Map<*, *>
        ?: throw IllegalStateException("Secure access setup returned an invalid response.")
    val tokenRefreshRequired = resultData["tokenRefreshRequired"] == true
    val refreshedToken = user.getIdToken(tokenRefreshRequired || currentToken.claims["role"] != "authenticated").await()
    if (refreshedToken.claims["role"] != "authenticated") {
        throw IllegalStateException("Secure access setup did not issue the required authenticated role.")
    }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        scope.launch {
            try {
                ensureSupabaseAuthenticatedRole()
                onAuthSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AUTH_TAG, "Supabase access setup failed for the existing Firebase session.", e)
                onUnauthenticated()
            }
        }
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                ensureSupabaseAuthenticatedRole()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                ensureSupabaseAuthenticatedRole()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            val msg = e.message.orEmpty()
            val isShaConfigError = msg.contains("28444") ||
                msg.contains("developer console", ignoreCase = true) ||
                msg.contains("configuration", ignoreCase = true)
            val isReauthError = msg.contains("reauth", ignoreCase = true)
            when {
                isShaConfigError -> {
                    val apkSha1 = getAppSigningSha1(context)
                    Log.e(AUTH_TAG, "Google Sign-In configuration error (SHA-1=$apkSha1): $msg", e)
                    onAuthError(
                        buildString {
                            append("Google Sign-In isn't authorized for this app build. ")
                            if (apkSha1 != null) append("Add this SHA-1 in Firebase Console: $apkSha1. ")
                            else append("Add its SHA-1 fingerprint in Firebase Console. ")
                            if (msg.isNotBlank()) append("(${msg.take(140)})")
                        }
                    )
                }
                isReauthError -> {
                    val apkSha1 = getAppSigningSha1(context)
                    Log.e(AUTH_TAG, "Google Sign-In reauth error (SHA-1=$apkSha1): $msg", e)
                    onAuthError(
                        "Google Sign-In verification failed (${msg.take(140)})." +
                            if (apkSha1 != null) " Build SHA-1: $apkSha1" else ""
                    )
                }
                else -> {
                    Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: $msg", e)
                    onAuthCancelled()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cancellationText = sequenceOf(e.message, e.localizedMessage)
                .filterNotNull()
                .joinToString(" ")
            val isExpectedCancellation =
                e.javaClass.simpleName.contains("Cancel", ignoreCase = true) ||
                    cancellationText.contains("cancel", ignoreCase = true) ||
                    cancellationText.contains("dismiss", ignoreCase = true)

            if (isExpectedCancellation) {
                Log.i(AUTH_TAG, "Google Sign-In was cancelled or dismissed; no user-facing error shown.")
                onAuthCancelled()
            } else {
                Log.e(AUTH_TAG, "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Sign-in failed. Please try again.")
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun getAppSigningSha1(context: Context): String? {
    return try {
        val pm = context.packageManager
        val certBytes = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            val info = pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return null
        val digest = java.security.MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { "%02X".format(it) }
    } catch (_: Exception) {
        null
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
