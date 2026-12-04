package com.example.zenith.data.remote

import android.content.Context
import com.example.zenith.data.remote.account.AccountAuth
import com.example.zenith.data.remote.account.AuthStep
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.map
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
) : AccountAuth, AuthGateway {

    // Current user as StateFlow — UI observes this to react to auth changes
    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    override val currentUser: Flow<AppUser?> = _currentUser.asStateFlow().map { it?.toAppUser() }

    val isLoggedIn: Boolean get() = auth.currentUser != null

    init {
        // Listen to auth state changes — updates _currentUser automatically
        auth.addAuthStateListener { firebaseAuth ->
            _currentUser.value = firebaseAuth.currentUser
        }
    }

    // ── Google Sign-In ────────────────────────────────────────────────────
    // Shows the Google account picker and returns a Firebase credential for the chosen account.
    // Used by sign-in and by the re-authentication that account deletion requires.
    private suspend fun googleFirebaseCredential(activityContext: Context): AuthCredential {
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
        val result = credentialManager.getCredential(request = request, context = activityContext)

        // Extract the Google ID token from the result
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
            return GoogleAuthProvider.getCredential(googleCredential.idToken, null)
        }
        throw IllegalStateException("Unexpected credential type")
    }

    // Returns Result<AppUser> — caller handles success/failure
    override suspend fun signInWithGoogle(activityContext: Context): Result<AppUser> {
        return try {
            val firebaseCredential = googleFirebaseCredential(activityContext)
            // Sign in to Firebase with the Google credential
            val authResult = auth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user ?: throw Exception("Sign in failed")
            Result.success(user.toAppUser())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ── Account deletion (AccountAuth) ────────────────────────────────────

    override suspend fun reauthenticate(activityContext: Context): AuthStep = try {
        val user = auth.currentUser ?: return AuthStep.Failed("NOT_SIGNED_IN")
        user.reauthenticate(googleFirebaseCredential(activityContext)).await()
        AuthStep.Ok
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        AuthStep.Cancelled
    } catch (e: Exception) {
        authFailure(e)
    }

    override suspend fun deleteUser(): AuthStep = try {
        val user = auth.currentUser
        if (user == null) AuthStep.Ok else { user.delete().await(); AuthStep.Ok }
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseAuthInvalidUserException) {
        AuthStep.Ok   // the account is already gone
    } catch (e: Exception) {
        authFailure(e)
    }

    private fun authFailure(e: Exception): AuthStep = when (e) {
        is FirebaseNetworkException -> AuthStep.Offline
        is FirebaseAuthInvalidUserException -> AuthStep.Failed("ACCOUNT_GONE")
        // Another Google account was chosen: Firebase reports it as an invalid credential with this code.
        is FirebaseAuthInvalidCredentialsException ->
            AuthStep.Failed(if (e.errorCode == "ERROR_USER_MISMATCH") "ACCOUNT_MISMATCH" else "INVALID_CREDENTIAL")
        is FirebaseAuthRecentLoginRequiredException -> AuthStep.Failed("RECENT_LOGIN_REQUIRED")
        else -> AuthStep.Failed(e.javaClass.simpleName)
    }

    override fun signOut() {
        auth.signOut()
    }

    override fun signedInUser(): AppUser? = auth.currentUser?.toAppUser()

    private fun FirebaseUser.toAppUser() = AppUser(uid = uid, displayName = displayName)
}