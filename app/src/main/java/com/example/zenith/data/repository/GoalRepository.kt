package com.example.zenith.data.repository

import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.DailyGoal
import com.example.zenith.domain.goals.DailyGoalLimits
import com.example.zenith.domain.goals.GoalProgress
import com.example.zenith.domain.time.CurrentDate
import com.example.zenith.domain.time.StreakCalculator
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

// The daily study goal: one value per account, kept on this device. Signed out (or never set)
// means the default. Progress and the goal streak are derived from live sessions only.
@Singleton
class GoalRepository @Inject constructor(
    private val db: AppDatabase,
    private val owner: CurrentOwner,
    private val study: StudyRepository,
    private val currentDate: CurrentDate
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun goalMinutes(): Flow<Int> =
        owner.uid.distinctUntilChanged().flatMapLatest { uid ->
            if (uid == null) flowOf(DailyGoalLimits.DEFAULT_MINUTES)
            else db.dailyGoalDao.observeMinutes(uid).map { it ?: DailyGoalLimits.DEFAULT_MINUTES }
        }.distinctUntilChanged()

    /** Whether this account ever chose a goal (drives the first-sign-in goal sheet); null when signed out. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun hasChosenGoal(): Flow<Boolean?> =
        owner.uid.distinctUntilChanged().flatMapLatest { uid ->
            if (uid == null) flowOf(null)
            else db.dailyGoalDao.observeMinutes(uid).map { it != null }
        }.distinctUntilChanged()

    /** Saves the goal (clamped to the allowed range). False when nobody is signed in. */
    suspend fun setGoalMinutes(minutes: Int): Boolean {
        val uid = owner.currentUid() ?: return false
        db.dailyGoalDao.upsert(DailyGoal(uid, DailyGoalLimits.clamp(minutes)))
        return true
    }

    fun todayProgress(): Flow<GoalProgress> =
        combine(goalMinutes(), study.getTodaySeconds()) { minutes, studied ->
            GoalProgress(goalSeconds = minutes * 60, studiedSeconds = studied)
        }.distinctUntilChanged()

    /** Consecutive days (ending today, or yesterday if today is still open) that reached the goal. */
    fun goalStreak(): Flow<Int> =
        combine(study.getDailyTotals(), goalMinutes(), currentDate.today) { totals, minutes, today ->
            StreakCalculator.current(GoalProgress.daysMet(totals, minutes * 60), today)
        }.distinctUntilChanged()
}
