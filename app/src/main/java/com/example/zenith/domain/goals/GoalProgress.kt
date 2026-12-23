package com.example.zenith.domain.goals

import java.time.LocalDate

object DailyGoalLimits {
    const val DEFAULT_MINUTES = 60
    const val MIN_MINUTES = 5
    const val MAX_MINUTES = 720   // 12 h, the same cap as one running session
    const val STEP_MINUTES = 5

    fun clamp(minutes: Int): Int = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)
}

// Today's progress toward the daily goal. Pure, so the ring and the achievements agree.
data class GoalProgress(val goalSeconds: Int, val studiedSeconds: Int) {
    val isMet: Boolean get() = goalSeconds > 0 && studiedSeconds >= goalSeconds
    val fraction: Float
        get() = if (goalSeconds <= 0) 0f else (studiedSeconds.toFloat() / goalSeconds).coerceIn(0f, 1f)
    val remainingSeconds: Int get() = (goalSeconds - studiedSeconds).coerceAtLeast(0)

    /** Adds the running session's part of today (not saved yet), so a live bar can move. */
    fun plusStudied(seconds: Int): GoalProgress =
        if (seconds <= 0) this else copy(studiedSeconds = studiedSeconds + seconds)

    companion object {
        /** The days whose total reached the goal; feed them to StreakCalculator for a goal streak. */
        fun daysMet(dailyTotals: Map<LocalDate, Int>, goalSeconds: Int): Set<LocalDate> =
            if (goalSeconds <= 0) emptySet()
            else dailyTotals.filterValues { it >= goalSeconds }.keys
    }
}
