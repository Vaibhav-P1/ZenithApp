package com.example.zenith.domain.achievements

import com.example.zenith.domain.model.Achievements

// What to celebrate: achievements unlocked since the account was last seen on this phone.
data class UnlockCheck(val toShow: List<String>, val seenAfter: Set<String>)

object NewUnlocks {
    /**
     * @param seen ids already celebrated for this account, or null when nothing is stored yet
     * (first run after this update, or a new account): then everything unlocked so far is recorded
     * silently. Otherwise new ids are returned in catalogue order; [UnlockCheck.seenAfter] stays as
     * it was until each one is acknowledged.
     */
    fun check(unlockedIds: Set<String>, seen: Set<String>?): UnlockCheck {
        if (seen == null) return UnlockCheck(emptyList(), unlockedIds)
        val order = Achievements.allAchievements.map { it.id }
        val fresh = (unlockedIds - seen).sortedBy { id -> order.indexOf(id).let { if (it < 0) Int.MAX_VALUE else it } }
        return UnlockCheck(fresh, seen)
    }

    /** The stored key for one account's celebrated ids. */
    fun seenKey(uid: String): String = "seen_ach_$uid"
}
