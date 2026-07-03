package com.example.zenith.domain.model

// ─────────────────────────────────────────────────────────────────────────────
// LeaderboardEntry — one row in the leaderboard
//
// userId will be the Firebase UID in the real implementation.
// For now it's just a string identifier.
// ─────────────────────────────────────────────────────────────────────────────

data class LeaderboardEntry(
    val rank: Int,
    val userId: String,
    val displayName: String,
    val totalSeconds: Int,
    val isCurrentUser: Boolean = false  // highlights your own row
)

enum class LeaderboardPeriod {
    DAILY, WEEKLY, MONTHLY, ALL_TIME
}