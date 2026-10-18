package com.example.zenith.domain.achievements

import org.junit.Assert.assertEquals
import org.junit.Test

class AchievementLevelProgressTest {

    // Levels start at 0, 2, 5, 8, 11 and 15 unlocks.

    @Test fun progressStartsAtZeroOnReachingALevel() {
        assertEquals(0f, AchievementLevel.progressToNext(0), 0.0001f)
        assertEquals(0f, AchievementLevel.progressToNext(5), 0.0001f)
    }

    @Test fun progressIsTheShareOfTheWayToTheNextLevel() {
        assertEquals(0.5f, AchievementLevel.progressToNext(1), 0.0001f)       // level 1: 1 of 2
        assertEquals(1f / 3f, AchievementLevel.progressToNext(6), 0.0001f)    // level 3: 1 of 3
        assertEquals(2f / 3f, AchievementLevel.progressToNext(7), 0.0001f)
    }

    @Test fun theTopLevelIsFull() {
        assertEquals(1f, AchievementLevel.progressToNext(15), 0.0001f)
    }

    @Test fun progressNeverLeavesZeroToOne() {
        (0..20).forEach { n ->
            val p = AchievementLevel.progressToNext(n)
            assert(p in 0f..1f) { "progress $p for $n" }
        }
    }
}
