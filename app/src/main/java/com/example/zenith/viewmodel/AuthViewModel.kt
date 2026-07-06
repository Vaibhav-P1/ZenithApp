package com.example.zenith.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.remote.AuthRepository
import com.example.zenith.data.remote.FirestoreRepository
import com.google.firebase.auth.FirebaseUser
import dagger.hilt.android.lifecycle.HiltViewModel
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
    private val firestoreRepository: FirestoreRepository
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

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
        viewModelScope.launch {
            _authState.value = AuthState.Loading

            authRepository.signInWithGoogle(activityContext).fold(
                onSuccess = { user ->
                    // Save profile to Firestore on first login
                    firestoreRepository.saveUserProfile(
                        userId      = user.uid,
                        displayName = user.displayName ?: "Zenith User",
                        email       = user.email ?: "",
                        photoUrl    = user.photoUrl?.toString()
                    )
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

    fun signOut() {
        authRepository.signOut()
        _authState.value = AuthState.LoggedOut
    }
}