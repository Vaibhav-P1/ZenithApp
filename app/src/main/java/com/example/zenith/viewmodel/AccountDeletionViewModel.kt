package com.example.zenith.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.remote.account.AccountDeleter
import com.example.zenith.data.remote.account.DeletionResult
import com.example.zenith.data.repository.ActiveSessionRepository
import com.example.zenith.service.StudyTimerService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// What the person is told after a deletion attempt.
enum class DeletionOutcome {
    /** Deleted, or the person backed out: no message. */
    Done,
    Offline,
    /** They picked another Google account when asked to sign in again. */
    WrongAccount,
    /** The saved data is gone but the Firebase account itself could not be removed yet. */
    DataRemovedAccountRemains,
    Other;

    companion object {
        fun of(result: DeletionResult): DeletionOutcome = when (result) {
            DeletionResult.Success, DeletionResult.Cancelled -> Done
            DeletionResult.Offline -> Offline
            DeletionResult.NotSignedIn -> Other
            is DeletionResult.Failed -> when {
                result.step == "SIGN_IN" && result.code == "ACCOUNT_MISMATCH" -> WrongAccount
                result.step == "ACCOUNT" -> DataRemovedAccountRemains
                else -> Other
            }
        }
    }
}

sealed class DeletionUi {
    data object Idle : DeletionUi()
    data object Confirming : DeletionUi()
    data object Working : DeletionUi()
    data class Failed(val outcome: DeletionOutcome) : DeletionUi()
}

// Drives "Delete account and data" on the Profile screen.
@HiltViewModel
class AccountDeletionViewModel @Inject constructor(
    private val deleter: AccountDeleter,
    private val sessions: ActiveSessionRepository,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _state = MutableStateFlow<DeletionUi>(DeletionUi.Idle)
    val state: StateFlow<DeletionUi> = _state.asStateFlow()

    fun ask() { _state.value = DeletionUi.Confirming }

    fun dismiss() {
        if (_state.value !is DeletionUi.Working) _state.value = DeletionUi.Idle
    }

    /** [activityContext] is needed to show the Google account picker for the sign-in check. */
    fun confirm(activityContext: Context) {
        if (_state.value is DeletionUi.Working) return
        _state.value = DeletionUi.Working
        viewModelScope.launch {
            // A running session is stopped and saved first, exactly as signing out does.
            if (sessions.current() != null) {
                appContext.startService(StudyTimerService.stopIntent(appContext))
                if (!sessions.awaitNoActiveSession(timeoutMs = 10_000)) {
                    _state.value = DeletionUi.Failed(DeletionOutcome.Other)
                    return@launch
                }
            }
            val outcome = DeletionOutcome.of(deleter.delete(activityContext))
            // On success the account is gone and the app returns to the sign-in screen by itself.
            _state.value = if (outcome == DeletionOutcome.Done) DeletionUi.Idle else DeletionUi.Failed(outcome)
        }
    }
}
