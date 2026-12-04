package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.local.prefs.OnboardingStore
import com.example.zenith.data.remote.backup.BackupGate
import com.example.zenith.data.repository.CurrentOwner
import com.example.zenith.data.repository.GoalRepository
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.achievements.UnlockGate
import com.example.zenith.domain.onboarding.TourFlow
import com.example.zenith.domain.onboarding.TourStep
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the app shell needs to decide whether the tour may start by itself. */
data class TourReadiness(
    val pending: Boolean?,
    val signedIn: Boolean,
    val goalChosen: Boolean?,
    val restoreSettled: Boolean
)

// The guided tour's state for the signed-in shell (activity-scoped, like HomeViewModel).
@HiltViewModel
class TourViewModel @Inject constructor(
    private val store: OnboardingStore,
    goalRepository: GoalRepository,
    repository: StudyRepository,
    backupGate: BackupGate,
    currentOwner: CurrentOwner
) : ViewModel() {

    private val stepIndex = MutableStateFlow<Int?>(null)

    /** The index of the step on screen, or null when the tour is not running. */
    val step: StateFlow<Int?> = stepIndex.asStateFlow()

    val readiness: StateFlow<TourReadiness> = combine(
        store.tourPending, currentOwner.uid, goalRepository.hasChosenGoal(),
        repository.backupRestored(), backupGate.blocked
    ) { pending, uid, chosen, restored, blocked ->
        TourReadiness(
            pending = pending,
            signedIn = uid != null,
            goalChosen = chosen,
            restoreSettled = UnlockGate.goalSheetMayShow(restored, uid != null && uid in blocked)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TourReadiness(null, false, null, false))

    fun stepAt(index: Int): TourStep = TourFlow.steps[index]

    private var autoStarted = false

    /** Starts the owed tour once per app session; the stored flag is cleared when it ends. */
    fun autoStart() {
        if (autoStarted || stepIndex.value != null) return
        autoStarted = true
        start()
    }

    /** Starts (or replays) the tour from the first step. */
    fun start() {
        stepIndex.value = 0
    }

    fun next() {
        val current = stepIndex.value ?: return
        val following = TourFlow.next(current)
        if (following == null) finish() else stepIndex.value = following
    }

    /** Done or skipped: the tour is no longer owed on this install. */
    fun finish() {
        stepIndex.value = null
        viewModelScope.launch { store.markTourDone() }
    }
}
