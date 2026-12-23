package com.example.zenith.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.local.entity.ActiveSession
import com.example.zenith.data.local.prefs.OnboardingStore
import com.example.zenith.data.local.prefs.AchievementSeenStore
import com.example.zenith.data.repository.AchievementsProvider
import com.example.zenith.data.remote.backup.BackupGate
import com.example.zenith.domain.achievements.NewUnlocks
import com.example.zenith.domain.achievements.UnlockGate
import com.example.zenith.domain.achievements.UnlockWatcher
import com.example.zenith.domain.model.Achievement
import com.example.zenith.data.local.entity.Category
import com.example.zenith.data.repository.ActiveSessionRepository
import com.example.zenith.data.repository.AddCategoryResult
import com.example.zenith.data.repository.CurrentOwner
import com.example.zenith.data.repository.GoalRepository
import com.example.zenith.data.repository.LegacyData
import com.example.zenith.data.repository.SessionCompleter
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.goals.DailyGoalLimits
import com.example.zenith.domain.goals.GoalProgress
import com.example.zenith.domain.sync.SyncScheduler
import com.example.zenith.domain.time.TimeSource
import com.example.zenith.domain.timer.Clocks
import com.example.zenith.domain.timer.InterruptReason
import com.example.zenith.domain.timer.RecoveryDecision
import com.example.zenith.domain.timer.SessionEvent
import com.example.zenith.domain.timer.SessionEvents
import com.example.zenith.domain.timer.TimerRecovery
import com.example.zenith.domain.timer.Trigger
import com.example.zenith.service.StudyTimerService
import com.example.zenith.ui.components.TimerState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

// What the Home screen should tell the user once.
sealed class SessionNotice {
    data class TooShort(val seconds: Int) : SessionNotice()
    data class Interrupted(val seconds: Int, val reason: InterruptReason) : SessionNotice()
}

// A session that was just saved and may get an optional note (skippable, never blocks Stop).
data class PendingNote(val clientSessionId: String, val seconds: Int)

// ─────────────────────────────────────────────────────────────────────────────
// HomeViewModel — owns UI state for the Home screen
// The running session is persisted in Room (ActiveSessionRepository); the service only
// drives it. Timer state here is derived from that row, so it is correct after process death.
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: StudyRepository,
    private val syncScheduler: SyncScheduler,
    private val sessions: ActiveSessionRepository,
    private val completer: SessionCompleter,
    private val goalRepository: GoalRepository,
    private val currentOwner: CurrentOwner,
    private val time: TimeSource,
    sessionEvents: SessionEvents,
    private val onboardingStore: OnboardingStore,
    achievementsProvider: AchievementsProvider,
    private val seenStore: AchievementSeenStore,
    private val backupGate: BackupGate,
    @ApplicationContext private val context: Context
) : ViewModel() {

    // ── Achievement unlocked moment (per account) ───────────────────────────
    // The first time an account is seen, everything already unlocked is recorded silently, and
    // only after its cloud backup has been merged (see UnlockWatcher).
    val unlockToShow: StateFlow<Achievement?> = UnlockWatcher(
        achievements = achievementsProvider.achievements,
        seenIds = seenStore::seen,
        saveSeen = seenStore::save,
        backupRestored = { repository.backupRestored() },
        blocked = backupGate.blocked
    ).watch(currentOwner.uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Marks [id] as celebrated for the signed-in account, so it is never shown again. */
    fun acknowledgeUnlock(id: String) {
        viewModelScope.launch {
            val uid = currentOwner.currentUid() ?: return@launch
            val current = seenStore.seen(uid).first() ?: emptySet()
            seenStore.save(uid, current + id)
        }
    }

    // ── Notification permission: asked once (onboarding page 4 or the first Start) ──
    // Starts as "asked" so nothing prompts before the stored value has loaded.
    val notificationAsked: StateFlow<Boolean> = onboardingStore.notificationAsked
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun markNotificationAsked() {
        viewModelScope.launch { onboardingStore.markNotificationAsked() }
    }

    private val activeSession: Flow<ActiveSession?> = sessions.observe()

    // ── Timer state — derived from the persisted active session ─────────────
    val timerState: StateFlow<TimerState> = activeSession
        .map { s ->
            when (s?.state) {
                ActiveSession.STATE_RUNNING -> TimerState.RUNNING
                ActiveSession.STATE_PAUSED  -> TimerState.PAUSED
                else                        -> TimerState.IDLE
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TimerState.IDLE)

    @OptIn(ExperimentalCoroutinesApi::class)
    val totalSeconds: StateFlow<Int> = activeSession
        .flatMapLatest { s ->
            when {
                s == null -> flowOf(0)
                s.state == ActiveSession.STATE_RUNNING -> flow {
                    while (true) {
                        emit((sessions.elapsedMs(s) / 1000).toInt())
                        delay(1000)
                    }
                }
                else -> flowOf((sessions.elapsedMs(s) / 1000).toInt())
            }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val selectedCategory: StateFlow<String> =
        combine(activeSession, StudyTimerService.selectedCategory) { active, chosen ->
            active?.category ?: chosen
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyTimerService.selectedCategory.value)

    // ── Legacy sessions from before accounts existed (explicit one-time claim) ──
    val legacyData: StateFlow<LegacyData> = repository.legacyData()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LegacyData(0, 0, 0))

    // "Not now" hides the prompt until the app process restarts; the data stays untouched.
    private val promptDismissed = MutableStateFlow(false)
    val showLegacyPrompt: StateFlow<Boolean> =
        combine(legacyData, promptDismissed, currentOwner.uid) { legacy, dismissed, uid ->
            uid != null && !legacy.isEmpty && !dismissed
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun dismissLegacyPrompt() { promptDismissed.value = true }

    fun claimLegacyData() {
        viewModelScope.launch {
            repository.claimLegacyData()
            syncScheduler.requestSync()
        }
    }

    fun discardLegacyData() {
        viewModelScope.launch { repository.discardLegacyData() }
    }

    // ── One-time notices (too-short session, recovered session) ─────────────
    private val _notice = MutableStateFlow<SessionNotice?>(null)
    val notice: StateFlow<SessionNotice?> = _notice.asStateFlow()

    fun dismissNotice() {
        _notice.value = null
    }

    // ── Optional note for the session that was just saved ───────────────────
    private val _pendingNote = MutableStateFlow<PendingNote?>(null)
    val pendingNote: StateFlow<PendingNote?> = _pendingNote.asStateFlow()

    /** Attaches [text] to the just-saved session (blank is skipped) and closes the prompt. */
    fun saveNote(text: String) {
        val pending = _pendingNote.value ?: return
        _pendingNote.value = null
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.updateNote(pending.clientSessionId, text)
            syncScheduler.requestSync()   // the note is part of the private cloud backup
        }
    }

    fun skipNote() {
        _pendingNote.value = null
    }

    init {
        viewModelScope.launch {
            sessionEvents.events.collect { event ->
                when (event) {
                    is SessionEvent.TooShort    -> _notice.value = SessionNotice.TooShort(event.seconds)
                    is SessionEvent.Interrupted -> _notice.value = SessionNotice.Interrupted(event.seconds, event.reason)
                    is SessionEvent.Saved       -> _pendingNote.value = PendingNote(event.clientSessionId, event.seconds)
                }
            }
        }
        // Runs for every account that signs in while this ViewModel lives (it is activity-scoped,
        // so it survives sign-out / sign-in): seed that account's categories and recover its timer.
        viewModelScope.launch {
            currentOwner.uid.filterNotNull().distinctUntilChanged().collect { uid ->
                _pendingNote.value = null   // a note prompt belongs to the account that saved it
                repository.seedDefaultCategories()
                keepSelectedCategoryValid()
                recoverOnAppOpen(uid)
            }
        }
    }

    // A session may have been left behind by a killed process or a reboot. Follow the same
    // policy as the service (TimerRecovery); reopening the app never silently discards time.
    private suspend fun recoverOnAppOpen(uid: String) {
        // A session left by another account is saved for that account and never shown to this one.
        sessions.finalizeIfOwnedByOther(uid)
        val session = sessions.current()
        val clocks = Clocks(time.wallMs(), time.elapsedRealtimeMs(), time.bootCount())
        when (val decision = TimerRecovery.decide(session, clocks, Trigger.APP_OPEN, StudyTimerService.isAlive)) {
            RecoveryDecision.Resume -> if (session != null && !StudyTimerService.isAlive) {
                context.startForegroundService(
                    StudyTimerService.startIntent(context, session.category, session.ownerUid)
                )
            }
            is RecoveryDecision.FinalizeAt -> completer.finalizeAt(decision)
            RecoveryDecision.LeaveForUser, RecoveryDecision.NoActiveSession -> Unit
        }
    }

    // ── Stats from database ───────────────────────────────────────────────
    val todaySeconds: StateFlow<Int> = repository.getTodaySeconds()
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val weekSeconds: StateFlow<Int> = repository.getWeekSeconds()
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    // Progress toward the account daily goal
    // ── First sign-in goal sheet: shown once per account, until a goal is saved ──
    // It waits for the cloud backup to be merged, so a wiped phone cannot overwrite the backed-up goal.
    val showGoalSetup: StateFlow<Boolean> = combine(
        goalRepository.hasChosenGoal(), repository.backupRestored(), backupGate.blocked, currentOwner.uid
    ) { chosen, restored, blocked, uid ->
        chosen == false && UnlockGate.goalSheetMayShow(restored, uid != null && uid in blocked)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** Saves the chosen goal; that writes the account's goal row, which hides the sheet for good. */
    fun chooseGoal(minutes: Int) {
        viewModelScope.launch {
            goalRepository.setGoalMinutes(minutes)
            syncScheduler.requestSync()
        }
    }

    val goalProgress: StateFlow<GoalProgress> = goalRepository.todayProgress()
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = GoalProgress(DailyGoalLimits.DEFAULT_MINUTES * 60, 0)
        )

    // Focus mode's goal bar: today's saved total plus the running session's part of today, so the
    // bar moves while you study (goalProgress above only changes when a session is saved).
    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeSecondsToday: Flow<Int> = activeSession
        .flatMapLatest { s ->
            when {
                s == null -> flowOf(0)
                s.state == ActiveSession.STATE_RUNNING -> flow {
                    while (true) {
                        emit(sessions.activeSecondsOn(today()))
                        delay(1000)
                    }
                }
                else -> flow { emit(sessions.activeSecondsOn(today())) }
            }
        }
        .distinctUntilChanged()

    val liveGoalProgress: StateFlow<GoalProgress> =
        combine(goalRepository.todayProgress(), activeSecondsToday) { saved, live -> saved.plusStudied(live) }
            .distinctUntilChanged()
            .stateIn(
                scope        = viewModelScope,
                started      = SharingStarted.WhileSubscribed(5000),
                initialValue = GoalProgress(DailyGoalLimits.DEFAULT_MINUTES * 60, 0)
            )

    private fun today(): LocalDate =
        Instant.ofEpochMilli(time.wallMs()).atZone(time.zoneId()).toLocalDate()

    // Streak — derived from all study dates
    val currentStreak: StateFlow<Int> = repository.currentStreak()
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    // ── Timer controls — send Intents to StudyTimerService ─────────────────

    fun onStart() {
        val uid = currentOwner.currentUid() ?: return
        context.startForegroundService(
            StudyTimerService.startIntent(context, selectedCategory.value, uid)
        )
    }

    fun onPause() {
        context.startService(StudyTimerService.pauseIntent(context))
    }

    fun onResume() {
        context.startService(StudyTimerService.resumeIntent(context))
    }

    fun onStop() {
        context.startService(StudyTimerService.stopIntent(context))
    }

    fun onCategorySelect(category: String) {
        // The category of a running or paused session cannot be changed.
        if (timerState.value == TimerState.IDLE) StudyTimerService.setCategory(category)
    }

    // ── Categories ────────────────────────────────────────────────────────
    val categories: StateFlow<List<Category>> = repository.getAllCategories()
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // The idle selection is shared state; make sure it names one of THIS account's categories.
    private suspend fun keepSelectedCategoryValid() {
        if (timerState.value != TimerState.IDLE) return
        val names = repository.getAllCategories().first().map { it.name }
        if (StudyTimerService.selectedCategory.value !in names) {
            StudyTimerService.setCategory(names.firstOrNull() ?: "")
        }
    }

    suspend fun addCategory(name: String): AddCategoryResult =
        repository.addCategory(name).also { if (it is AddCategoryResult.Success) syncScheduler.requestSync() }

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            repository.deleteCategory(category)
            syncScheduler.requestSync()

            if (selectedCategory.value == category.name) {
                val remaining = categories.value.filter { it.name != category.name }
                StudyTimerService.setCategory(remaining.firstOrNull()?.name ?: "")
            }
        }
    }
}