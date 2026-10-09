package com.example.zenith.domain.time

import java.time.LocalDate

// Pure streak math. A streak stays alive until the end of today: if the user has
// not studied yet today, the run ending yesterday still counts.
object StreakCalculator {

    fun current(studyDates: Collection<LocalDate>, today: LocalDate): Int {
        val days = studyDates.filter { !it.isAfter(today) }.toSet()
        var cursor = when {
            today in days -> today
            today.minusDays(1) in days -> today.minusDays(1)
            else -> return 0
        }
        var streak = 0
        while (cursor in days) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun longest(studyDates: Collection<LocalDate>): Int {
        val sorted = studyDates.toSortedSet().toList()
        if (sorted.isEmpty()) return 0
        var longest = 1
        var run = 1
        for (i in 1 until sorted.size) {
            run = if (sorted[i] == sorted[i - 1].plusDays(1)) run + 1 else 1
            if (run > longest) longest = run
        }
        return longest
    }
}
