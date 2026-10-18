package com.example.zenith.domain.leaderboard

import com.example.zenith.domain.model.LeaderboardEntry

/** How far the signed-in user is from passing the person directly above them. */
data class RankGap(val nextRank: Int, val secondsToReach: Int) {
    companion object {
        /** Null when the user is first or is not on [board] (entries sorted best first). */
        fun of(board: List<LeaderboardEntry>): RankGap? {
            val me = board.indexOfFirst { it.isCurrentUser }
            if (me <= 0) return null
            val above = board[me - 1]
            return RankGap(above.rank, above.totalSeconds - board[me].totalSeconds + 1)
        }
    }
}
