package com.example.zenith.data.repository

import com.example.zenith.domain.model.LeaderboardEntry
import com.example.zenith.domain.model.LeaderboardPeriod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

// ─────────────────────────────────────────────────────────────────────────────
// LeaderboardRepository — data source for leaderboard entries
//
// Currently returns mock data.
// When Firebase is added, only this file changes — ViewModel and UI
// stay completely untouched. This is why the repository pattern exists.
//
// The mock data simulates realistic study hours so the UI looks real.
// Your own entry (isCurrentUser = true) is seeded with your actual
// local study data passed in from the ViewModel.
// ─────────────────────────────────────────────────────────────────────────────

@Singleton
class LeaderboardRepository @Inject constructor() {

    fun getLeaderboard(
        period: LeaderboardPeriod,
        mySeconds: Int          // your real local study time for this period
    ): Flow<List<LeaderboardEntry>> = flow {

        // Mock competitors — realistic study hours
        val mockEntries = when (period) {
            LeaderboardPeriod.DAILY -> listOf(
                MockUser("Aryan Singh",   hours = 12, minutes = 45),
                MockUser("Priya Sharma",  hours = 10, minutes = 12),
                MockUser("Rahul Verma",   hours = 8,  minutes = 31),
                MockUser("Ananya Gupta",  hours = 7,  minutes = 55),
                MockUser("Rohan Mehta",   hours = 6,  minutes = 20),
                MockUser("Neha Joshi",    hours = 5,  minutes = 44),
                MockUser("Vikram Das",    hours = 4,  minutes = 30),
                MockUser("Pooja Nair",    hours = 3,  minutes = 15),
                MockUser("Akash Patel",   hours = 2,  minutes = 50),
                MockUser("Shreya Roy",    hours = 1,  minutes = 30),
            )
            LeaderboardPeriod.WEEKLY -> listOf(
                MockUser("Aryan Singh",   hours = 63, minutes = 0),
                MockUser("Priya Sharma",  hours = 55, minutes = 30),
                MockUser("Rahul Verma",   hours = 49, minutes = 0),
                MockUser("Ananya Gupta",  hours = 42, minutes = 15),
                MockUser("Rohan Mehta",   hours = 38, minutes = 0),
                MockUser("Neha Joshi",    hours = 32, minutes = 45),
                MockUser("Vikram Das",    hours = 28, minutes = 0),
                MockUser("Pooja Nair",    hours = 21, minutes = 30),
                MockUser("Akash Patel",   hours = 15, minutes = 0),
                MockUser("Shreya Roy",    hours = 9,  minutes = 45),
            )
            LeaderboardPeriod.MONTHLY -> listOf(
                MockUser("Aryan Singh",   hours = 244, minutes = 0),
                MockUser("Priya Sharma",  hours = 221, minutes = 30),
                MockUser("Rahul Verma",   hours = 198, minutes = 0),
                MockUser("Ananya Gupta",  hours = 175, minutes = 0),
                MockUser("Rohan Mehta",   hours = 156, minutes = 30),
                MockUser("Neha Joshi",    hours = 132, minutes = 0),
                MockUser("Vikram Das",    hours = 108, minutes = 45),
                MockUser("Pooja Nair",    hours = 89,  minutes = 0),
                MockUser("Akash Patel",   hours = 64,  minutes = 30),
                MockUser("Shreya Roy",    hours = 41,  minutes = 0),
            )
            LeaderboardPeriod.ALL_TIME -> listOf(
                MockUser("Aryan Singh",   hours = 1832, minutes = 0),
                MockUser("Priya Sharma",  hours = 1494, minutes = 30),
                MockUser("Rahul Verma",   hours = 1280, minutes = 0),
                MockUser("Ananya Gupta",  hours = 1102, minutes = 0),
                MockUser("Rohan Mehta",   hours = 967,  minutes = 30),
                MockUser("Neha Joshi",    hours = 834,  minutes = 0),
                MockUser("Vikram Das",    hours = 712,  minutes = 45),
                MockUser("Pooja Nair",    hours = 589,  minutes = 0),
                MockUser("Akash Patel",   hours = 445,  minutes = 30),
                MockUser("Shreya Roy",    hours = 312,  minutes = 0),
            )
        }

        // Convert mock users to seconds
        val competitorSeconds = mockEntries.map { it.toSeconds() }

        // Insert your real seconds and sort everyone together
        val allSeconds = (competitorSeconds + mySeconds).sortedDescending()

        // Find your rank
        val myRank = allSeconds.indexOf(mySeconds) + 1

        // Build final list — inject your entry at correct position
        val competitors = mockEntries.toMutableList()
        val myEntry = MockUser("You", seconds = mySeconds)

        val combined = (competitors.map { it.toSeconds() } + mySeconds)
            .sortedDescending()

        val result = combined.mapIndexed { index, seconds ->
            val isMine = seconds == mySeconds
            val name   = if (isMine) "You" else {
                mockEntries.getOrNull(
                    mockEntries.indexOfFirst { it.toSeconds() == seconds }
                )?.name ?: "Unknown"
            }
            LeaderboardEntry(
                rank          = index + 1,
                userId        = if (isMine) "me" else "user_$index",
                displayName   = name,
                totalSeconds  = seconds,
                isCurrentUser = isMine
            )
        }

        emit(result)
    }
}

// ── Private mock data helper ──────────────────────────────────────────────────

private data class MockUser(
    val name: String,
    val hours: Int = 0,
    val minutes: Int = 0,
    val seconds: Int = 0        // direct seconds override
) {
    fun toSeconds(): Int =
        if (seconds > 0) seconds
        else (hours * 3600) + (minutes * 60)
}