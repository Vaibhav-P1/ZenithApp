package com.example.zenith.domain.achievements

import com.example.zenith.domain.model.Achievement

object AchievementSummary {

    /** The locked achievement closest to done (the first one on a tie); null when none is locked. */
    fun nextUp(all: List<Achievement>): Achievement? =
        all.filter { !it.isUnlocked }.maxByOrNull { it.progress }

    /** What a freshly opened category shows: its first locked achievement, else its first. */
    fun firstToShow(inCategory: List<Achievement>): Achievement? =
        inCategory.firstOrNull { !it.isUnlocked } ?: inCategory.firstOrNull()
}
