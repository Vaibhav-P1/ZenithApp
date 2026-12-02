package com.example.zenith.domain.goals

// The goal ring celebrates (emerald pulse + haptic) only at the moment studying carries today's
// total across the goal: not on first load, not when the goal itself is lowered.
object GoalCrossing {
    fun justMet(previous: GoalProgress?, current: GoalProgress): Boolean =
        previous != null &&
            previous.goalSeconds == current.goalSeconds &&
            !previous.isMet &&
            current.isMet
}
