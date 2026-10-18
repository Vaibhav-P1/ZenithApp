package com.example.zenith.domain.leaderboard

import com.example.zenith.domain.model.LeaderboardEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardWindowTest {

    private fun board(size: Int, me: Int? = null) =
        (1..size).map { LeaderboardEntry(it, "u$it", "User$it", 10_000 - it, isCurrentUser = it == me) }

    @Test fun shortBoardShowsEveryoneAndNoGap() {
        val w = BoardWindow.of(board(6, me = 3), topCount = 10)
        assertEquals(6, w.top.size)
        assertNull(w.gap)
        assertNull(w.me)
    }

    @Test fun userInsideTheTopIsNotRepeated() {
        val w = BoardWindow.of(board(30, me = 10), topCount = 10)
        assertEquals(10, w.top.size)
        assertNull(w.me)
        assertNull(w.gap)
    }

    @Test fun userBelowTheTopGetsAGapAndTheirOwnRow() {
        val w = BoardWindow.of(board(30, me = 14), topCount = 10)
        assertEquals(11..13, w.gap)
        assertEquals(14, w.me?.rank)
    }

    @Test fun userRightAfterTheTopHasNoGap() {
        val w = BoardWindow.of(board(30, me = 11), topCount = 10)
        assertNull(w.gap)
        assertEquals(11, w.me?.rank)
    }

    @Test fun gapListsTheHiddenRanks() {
        val w = BoardWindow.of(board(30, me = 14), topCount = 5)
        assertEquals(6..13, w.gap)
    }

    @Test fun noUserMeansTheTopOnly() {
        val w = BoardWindow.of(board(30), topCount = 10)
        assertEquals(10, w.top.size)
        assertNull(w.me)
    }
}
