package com.example.zenith.domain.model

// ─────────────────────────────────────────────────────────────────────────────
// Achievement — defines every possible achievement in Zenith
//
// What you'll learn:
//   • sealed class hierarchy — grouping related types cleanly
//   • data objects — singleton sealed class members with no fields
//   • Computed properties on data classes
// ─────────────────────────────────────────────────────────────────────────────

// Every achievement has these core properties
data class Achievement(
    val id: String,                     // unique key e.g. "hours_100"
    val title: String,                  // "100 Hours Club"
    val description: String,            // "Study for 100 total hours"
    val category: AchievementCategory,
    val isUnlocked: Boolean = false,
    val progress: Float = 0f            // 0.0 → 1.0
)

enum class AchievementCategory {
    HOURS,
    STREAK,
    SUBJECT,
    GOAL
}

// ── All achievements defined in one place ─────────────────────────────────────

object Achievements {

    // Hours milestones
    val allAchievements = listOf(

        // ── Total hours ───────────────────────────────────────────────────
        Achievement(
            id          = "hours_1",
            title       = "First Hour",
            description = "Complete your first hour of study",
            category    = AchievementCategory.HOURS
        ),
        Achievement(
            id          = "hours_10",
            title       = "10 Hours In",
            description = "Study for 10 total hours",
            category    = AchievementCategory.HOURS
        ),
        Achievement(
            id          = "hours_50",
            title       = "50 Hours Club",
            description = "Study for 50 total hours",
            category    = AchievementCategory.HOURS
        ),
        Achievement(
            id          = "hours_100",
            title       = "100 Hours Club",
            description = "Study for 100 total hours",
            category    = AchievementCategory.HOURS
        ),
        Achievement(
            id          = "hours_500",
            title       = "500 Hours Club",
            description = "Study for 500 total hours",
            category    = AchievementCategory.HOURS
        ),
        Achievement(
            id          = "hours_1000",
            title       = "1000 Hours Legend",
            description = "Study for 1000 total hours",
            category    = AchievementCategory.HOURS
        ),

        // ── Streak ────────────────────────────────────────────────────────
        Achievement(
            id          = "streak_3",
            title       = "3 Day Streak",
            description = "Study 3 days in a row",
            category    = AchievementCategory.STREAK
        ),
        Achievement(
            id          = "streak_7",
            title       = "One Week Streak",
            description = "Study 7 days in a row",
            category    = AchievementCategory.STREAK
        ),
        Achievement(
            id          = "streak_30",
            title       = "30 Day Streak",
            description = "Study 30 days in a row",
            category    = AchievementCategory.STREAK
        ),
        Achievement(
            id          = "streak_100",
            title       = "100 Day Legend",
            description = "Study 100 days in a row",
            category    = AchievementCategory.STREAK
        ),

        // ── Subject mastery ───────────────────────────────────────────────
        Achievement(
            id          = "subject_10h",
            title       = "Subject Starter",
            description = "Study one subject for 10 hours",
            category    = AchievementCategory.SUBJECT
        ),
        Achievement(
            id          = "subject_50h",
            title       = "Subject Expert",
            description = "Study one subject for 50 hours",
            category    = AchievementCategory.SUBJECT
        ),
        Achievement(
            id          = "subject_100h",
            title       = "Subject Master",
            description = "Study one subject for 100 hours",
            category    = AchievementCategory.SUBJECT
        ),

        // ── Daily goal ────────────────────────────────────────────────────
        Achievement(
            id          = "goal_streak_3",
            title       = "On Target",
            description = "Reach your daily goal 3 days in a row",
            category    = AchievementCategory.GOAL
        ),
        Achievement(
            id          = "goal_streak_7",
            title       = "Goal Getter",
            description = "Reach your daily goal 7 days in a row",
            category    = AchievementCategory.GOAL
        ),
    )
}