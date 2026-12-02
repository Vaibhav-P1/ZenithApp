package com.example.zenith.domain.achievements

import com.example.zenith.domain.model.Achievement
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

// Decides which achievement (if any) to celebrate for the signed-in account. Plain Kotlin with its
// inputs passed in, so the ordering problems around a restore are unit-tested.
class UnlockWatcher(
    private val achievements: Flow<List<Achievement>>,
    private val seenIds: (uid: String) -> Flow<Set<String>?>,
    private val saveSeen: suspend (uid: String, ids: Set<String>) -> Unit,
    private val backupRestored: (uid: String) -> Flow<Boolean?>,
    private val blocked: Flow<Set<String>>
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun watch(uids: Flow<String?>): Flow<Achievement?> =
        uids.distinctUntilChanged().flatMapLatest { uid ->
            if (uid == null) flowOf(null)
            else combine(achievements, seenIds(uid), backupRestored(uid), blocked) { list, seen, restored, blockedUids ->
                if (!UnlockGate.isOpen(restored, uid in blockedUids, hasSeenSet = seen != null)) {
                    return@combine null
                }
                if (seen == null) {
                    // First sight of this account on this phone: record what is unlocked, silently.
                    // Read the list FRESH: after a restore the flags re-emit before the achievement
                    // query does, so `list` can still be the pre-restore (empty) history.
                    val unlockedNow = achievements.first().filter { it.isUnlocked }.map { it.id }.toSet()
                    saveSeen(uid, unlockedNow)
                    return@combine null
                }
                val unlocked = list.filter { it.isUnlocked }.map { it.id }.toSet()
                NewUnlocks.check(unlocked, seen).toShow.firstOrNull()?.let { id -> list.firstOrNull { it.id == id } }
            }
        }
}
