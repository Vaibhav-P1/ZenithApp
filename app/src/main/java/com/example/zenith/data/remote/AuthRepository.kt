package com.example.zenith.data.remote

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

// ─────────────────────────────────────────────────────────────────────────────
// AuthRepository — handles all Firebase Auth operations
//
// What you'll learn:
//   • CredentialManager — modern Google Sign-In API (replaces old GoogleSignIn)
//   • FirebaseAuth — authentication state management
//   • StateFlow for auth state — UI reacts to login/logout automatically
//   • await() — converts Firebase Task<T> to a suspending call
// ─────────────────────────────────────────────────────────────────────────────

const val WEB_CLIENT_ID = "600663115387-ttkr6fe5380stv2ft7gktv51grmp3at2.apps.googleusercontent.com"

@Singleton
class AuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: FirebaseAuth
) {

    // Current user as StateFlow — UI observes this to react to auth changes
    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val currentUser: Flow<FirebaseUser?> = _currentUser.asStateFlow()

    val isLoggedIn: Boolean get() = auth.currentUser != null

    init {
        // Listen to auth state changes — updates _currentUser automatically
        auth.addAuthStateListener { firebaseAuth ->
            _currentUser.value = firebaseAuth.currentUser
        }
    }

    // ── Google Sign-In ────────────────────────────────────────────────────
    // Returns Result<FirebaseUser> — caller handles success/failure
    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        return try {
            val credentialManager = CredentialManager.create(activityContext)

            // Configure what we want from Google
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)   // show all accounts
                .setServerClientId(WEB_CLIENT_ID)
                .setAutoSelectEnabled(false)             // always show picker
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            // Launch the Google account picker
            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )

            // Extract the Google ID token from the result
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider
                    .getCredential(googleCredential.idToken, null)

                // Sign in to Firebase with the Google credential
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user ?: throw Exception("Sign in failed")
                Result.success(user)
            } else {
                Result.failure(Exception("Unexpected credential type"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        auth.signOut()
    }

    fun getCurrentUser(): FirebaseUser? = auth.currentUser
}