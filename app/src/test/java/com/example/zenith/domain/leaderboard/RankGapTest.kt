package com.example.zenith.domain.leaderboard

import com.example.zenith.domain.model.LeaderboardEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RankGapTest {

    private fun e(rank: Int, seconds: Int, me: Boolean = false) =
        LeaderboardEntry(rank, "u$rank", "User$rank", seconds, me)

    @Test fun gapIsTheSecondsNeededToPassTheNextRank() {
        val board = listOf(e(1, 3000), e(2, 2000), e(3, 1000, me = true))
        assertEquals(RankGap(nextRank = 2, secondsToReach = 1001), RankGap.of(board))
    }

    @Test fun leaderHasNoGap() {
        assertNull(RankGap.of(listOf(e(1, 3000, me = true), e(2, 2000))))
    }

    @Test fun notOnTheBoardHasNoGap() {
        assertNull(RankGap.of(listOf(e(1, 3000), e(2, 2000))))
    }

    @Test fun tiedWithTheRankAboveNeedsOneSecondToPass() {
        val board = listOf(e(1, 1000), e(2, 1000, me = true))
        assertEquals(1, RankGap.of(board)?.secondsToReach)
    }

    @Test fun usesTheRowDirectlyAboveEvenWhenRanksSkip() {
        val board = listOf(e(1, 900), e(5, 800), e(14, 500, me = true))
        assertEquals(RankGap(nextRank = 5, secondsToReach = 301), RankGap.of(board))
    }
}
