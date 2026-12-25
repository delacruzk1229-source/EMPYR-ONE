package com.empyr.connect.shared.auth

sealed interface AuthState {
    data object SignedOut : AuthState
    data object Loading : AuthState
    data class SignedIn(
        val accountId: String,
        val displayName: String? = null,
        val email: String? = null,
        val photoUrl: String? = null,
    ) : AuthState
    data class Failed(val message: String) : AuthState
}

/**
 * Each OS provides its own native Google/Firebase sign-in adapter while
 * preserving the existing EMPYR identity configuration.
 */
interface EmpyrAuthContract {
    val state: kotlinx.coroutines.flow.StateFlow<AuthState>
    suspend fun signIn()
    suspend fun signOut()
    suspend fun switchAccount()
}
