package com.example.zenith.domain.achievements

/** Six levels earned purely by how many achievements are unlocked (no points, nothing stored). */
data class AchievementLevel(val level: Int, val nextAt: Int?) {

    fun moreToNext(unlocked: Int): Int = if (nextAt == null) 0 else nextAt - unlocked

    companion object {
        const val COUNT = 6
        // Unlocks needed to reach level 1..6.
        private val THRESHOLDS = intArrayOf(0, 2, 5, 8, 11, 15)

        /** How far through the current level the user is, 0..1 (1 at the top level). */
        fun progressToNext(unlocked: Int): Float {
            val level = of(unlocked)
            val next = level.nextAt ?: return 1f
            val start = THRESHOLDS[level.level - 1]
            return ((unlocked - start).toFloat() / (next - start)).coerceIn(0f, 1f)
        }

        fun of(unlocked: Int): AchievementLevel {
            val level = THRESHOLDS.indexOfLast { unlocked >= it } + 1
            return AchievementLevel(level, THRESHOLDS.getOrNull(level))
        }
    }
}
