package com.example.zenith.data.remote

import android.content.Context
import kotlinx.coroutines.flow.Flow

/** The signed-in account as the app sees it: an id for scoping data and a name to show. */
data class AppUser(val uid: String, val displayName: String?)

/**
 * Sign-in as the app needs it. The real implementation is Firebase + Google ([AuthRepository]);
 * the demo build (screenshots only, never shipped) uses a fixed offline account.
 */
interface AuthGateway {
    val currentUser: Flow<AppUser?>
    fun signedInUser(): AppUser?
    suspend fun signInWithGoogle(activityContext: Context): Result<AppUser>
    fun signOut()
}
