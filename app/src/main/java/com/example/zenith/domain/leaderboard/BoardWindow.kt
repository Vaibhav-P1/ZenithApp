package com.example.zenith.domain.leaderboard

import com.example.zenith.domain.model.LeaderboardEntry

/**
 * What the leaderboard list shows: the first [top] rows, then (only when the signed-in user is
 * further down) a marker for the hidden ranks and the user's own row.
 */
data class BoardWindow(
    val top: List<LeaderboardEntry>,
    val gap: IntRange?,
    val me: LeaderboardEntry?
) {
    companion object {
        fun of(entries: List<LeaderboardEntry>, topCount: Int = 10): BoardWindow {
            val top = entries.take(topCount)
            val me = entries.drop(topCount).firstOrNull { it.isCurrentUser }
                ?: return BoardWindow(top, null, null)
            val hidden = (top.last().rank + 1) until me.rank
            return BoardWindow(top, hidden.takeIf { !it.isEmpty() }, me)
        }
    }
}
