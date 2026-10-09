package com.example.zenith.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.remote.AuthRepository
import com.example.zenith.data.repository.ActiveSessionRepository
import com.example.zenith.service.StudyTimerService
import com.google.firebase.auth.FirebaseUser
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// AuthViewModel — drives login/logout state for the whole app
//
// Lives at app level — created in MainActivity so it survives
// navigation between screens.
// ─────────────────────────────────────────────────────────────────────────────

sealed class AuthState {
    data object Loading  : AuthState()
    data object LoggedOut : AuthState()
    data class  LoggedIn(val user: FirebaseUser) : AuthState()
    data class  Error(val message: String) : AuthState()
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessions: ActiveSessionRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    // Loading only means "we do not know yet whether someone is signed in" (app start).
    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    // True while the Google sign-in is in progress; the login screen stays visible with a spinner.
    private val _isSigningIn = MutableStateFlow(false)
    val isSigningIn: StateFlow<Boolean> = _isSigningIn.asStateFlow()

    init {
        // Check existing login on app start
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                _authState.value = if (user != null) {
                    AuthState.LoggedIn(user)
                } else {
                    AuthState.LoggedOut
                }
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        if (_isSigningIn.value) return          // a second tap must not start a second sign-in
        viewModelScope.launch {
            _isSigningIn.value = true
            if (_authState.value is AuthState.Error) _authState.value = AuthState.LoggedOut   // clear the old error

            val result = authRepository.signInWithGoogle(activityContext)
            _isSigningIn.value = false
            result.fold(
                onSuccess = { user ->
                    // Save profile to Firestore on first login
                    _authState.value = AuthState.LoggedIn(user)
                },
                onFailure = { error ->
                    _authState.value = AuthState.Error(
                        error.message ?: "Sign in failed"
                    )
                }
            )
        }
    }

    // ── Sign-out ──────────────────────────────────────────────────────────
    // Signing out never deletes study data, and a running session is never carried over to
    // the next account: it is stopped and saved for its owner first.

    private val _signOutPrompt = MutableStateFlow(false)
    /** True while the "stop your session to sign out" confirmation should be shown. */
    val signOutPrompt: StateFlow<Boolean> = _signOutPrompt.asStateFlow()

    private val _signOutFailed = MutableStateFlow(false)
    /** True when the running session could not be stopped, so the user stays signed in. */
    val signOutFailed: StateFlow<Boolean> = _signOutFailed.asStateFlow()

    fun onSignOutClicked() {
        viewModelScope.launch {
            if (sessions.current() != null) _signOutPrompt.value = true else completeSignOut()
        }
    }

    fun confirmStopAndSignOut() {
        _signOutPrompt.value = false
        viewModelScope.launch {
            // The service owns the running session: ask it to stop, then wait until it is saved.
            context.startService(StudyTimerService.stopIntent(context))
            if (sessions.awaitNoActiveSession(timeoutMs = 10_000)) {
                completeSignOut()
            } else {
                _signOutFailed.value = true
            }
        }
    }

    fun dismissSignOutPrompt() {
        _signOutPrompt.value = false
    }

    fun dismissSignOutFailed() {
        _signOutFailed.value = false
    }

    private fun completeSignOut() {
        authRepository.signOut()
        _authState.value = AuthState.LoggedOut
    }
}