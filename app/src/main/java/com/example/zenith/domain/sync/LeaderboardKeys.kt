package com.example.zenith.domain.sync

import com.example.zenith.domain.model.LeaderboardPeriod
import com.example.zenith.domain.time.PeriodKeys
import java.time.LocalDate

// Every leaderboard document a person could have an entry in. Entries live in one document per
// day, week, month and all-time (leaderboard/{key}/entries/{uid}) and the cloud cannot be searched
// by user, so deleting an account lists the possible keys instead. Deleting a key that holds no
// entry is harmless.
object LeaderboardKeys {
    fun forDeletion(from: LocalDate, to: LocalDate): List<String> {
        val keys = linkedSetOf<String>()
        var day = from
        while (!day.isAfter(to)) {
            keys += PeriodKeys.leaderboardKey(LeaderboardPeriod.DAILY, day)
            keys += PeriodKeys.leaderboardKey(LeaderboardPeriod.WEEKLY, day)
            keys += PeriodKeys.leaderboardKey(LeaderboardPeriod.MONTHLY, day)
            day = day.plusDays(1)
        }
        keys += PeriodKeys.leaderboardKey(LeaderboardPeriod.ALL_TIME, to)
        return keys.toList()
    }
}
