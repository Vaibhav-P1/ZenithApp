package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.local.prefs.OnboardingStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

// Remembers that this phone has been through onboarding and that the notification
// permission has been asked once (so Home does not ask again).
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val store: OnboardingStore
) : ViewModel() {

    // Finishing onboarding here (a new install) also owes the guided tour on Home; people who
    // upgrade skip this screen, so they are never shown the tour unless they ask for it.
    fun finish() {
        viewModelScope.launch {
            store.markTourPending()
            store.markOnboardingSeen()
        }
    }

    fun onNotificationResult() {
        viewModelScope.launch { store.markNotificationAsked() }
    }
}
