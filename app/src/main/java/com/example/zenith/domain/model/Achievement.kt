package com.example.zenith.domain.model

import androidx.annotation.StringRes
import com.example.zenith.R

// One achievement: its fixed definition plus the live state the use case fills in.
// Text lives in strings.xml so the screen can be translated.
data class Achievement(
    val id: String,                     // unique key e.g. "hours_100"
    @StringRes val titleRes: Int,       // "100 Hours Club"
    @StringRes val descriptionRes: Int, // "Study for 100 total hours"
    @StringRes val shortRes: Int,       // "100 Hours": the label under its badge
    val category: AchievementCategory,
    val target: Int,                    // hours for HOURS/SUBJECT, days for STREAK/GOAL
    val isUnlocked: Boolean = false,
    val progress: Float = 0f,           // 0.0 to 1.0
    val current: Float = 0f             // the measured value, in the same unit as target
) {
    /** Hours (HOURS/SUBJECT) or days (STREAK/GOAL) still to go; 0 once unlocked. */
    fun remaining(): Int =
        if (isUnlocked) 0 else kotlin.math.ceil(target - current - 0.001f).toInt().coerceAtLeast(1)
}

enum class AchievementCategory {
    HOURS,
    STREAK,
    SUBJECT,
    GOAL;

    val countsHours: Boolean get() = this == HOURS || this == SUBJECT
}

object Achievements {

    private fun achievement(
        id: String, category: AchievementCategory, target: Int,
        @StringRes title: Int, @StringRes desc: Int, @StringRes short: Int
    ) = Achievement(id, title, desc, short, category, target)

    val allAchievements = listOf(

        // -- Total hours --
        achievement("hours_1", AchievementCategory.HOURS, 1, R.string.ach_hours_1_title, R.string.ach_hours_1_desc, R.string.ach_hours_1_short),
        achievement("hours_10", AchievementCategory.HOURS, 10, R.string.ach_hours_10_title, R.string.ach_hours_10_desc, R.string.ach_hours_10_short),
        achievement("hours_50", AchievementCategory.HOURS, 50, R.string.ach_hours_50_title, R.string.ach_hours_50_desc, R.string.ach_hours_50_short),
        achievement("hours_100", AchievementCategory.HOURS, 100, R.string.ach_hours_100_title, R.string.ach_hours_100_desc, R.string.ach_hours_100_short),
        achievement("hours_500", AchievementCategory.HOURS, 500, R.string.ach_hours_500_title, R.string.ach_hours_500_desc, R.string.ach_hours_500_short),
        achievement("hours_1000", AchievementCategory.HOURS, 1000, R.string.ach_hours_1000_title, R.string.ach_hours_1000_desc, R.string.ach_hours_1000_short),

        // -- Streak --
        achievement("streak_3", AchievementCategory.STREAK, 3, R.string.ach_streak_3_title, R.string.ach_streak_3_desc, R.string.ach_streak_3_short),
        achievement("streak_7", AchievementCategory.STREAK, 7, R.string.ach_streak_7_title, R.string.ach_streak_7_desc, R.string.ach_streak_7_short),
        achievement("streak_30", AchievementCategory.STREAK, 30, R.string.ach_streak_30_title, R.string.ach_streak_30_desc, R.string.ach_streak_30_short),
        achievement("streak_100", AchievementCategory.STREAK, 100, R.string.ach_streak_100_title, R.string.ach_streak_100_desc, R.string.ach_streak_100_short),

        // -- Subject mastery --
        achievement("subject_10h", AchievementCategory.SUBJECT, 10, R.string.ach_subject_10h_title, R.string.ach_subject_10h_desc, R.string.ach_subject_10h_short),
        achievement("subject_50h", AchievementCategory.SUBJECT, 50, R.string.ach_subject_50h_title, R.string.ach_subject_50h_desc, R.string.ach_subject_50h_short),
        achievement("subject_100h", AchievementCategory.SUBJECT, 100, R.string.ach_subject_100h_title, R.string.ach_subject_100h_desc, R.string.ach_subject_100h_short),

        // -- Daily goal --
        achievement("goal_streak_3", AchievementCategory.GOAL, 3, R.string.ach_goal_streak_3_title, R.string.ach_goal_streak_3_desc, R.string.ach_goal_streak_3_short),
        achievement("goal_streak_7", AchievementCategory.GOAL, 7, R.string.ach_goal_streak_7_title, R.string.ach_goal_streak_7_desc, R.string.ach_goal_streak_7_short),
    )
}
