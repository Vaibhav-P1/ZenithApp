package com.example.zenith.domain.achievements

import com.example.zenith.domain.model.Achievement
import com.example.zenith.domain.model.AchievementCategory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// The "achievement unlocked" decision with its inputs faked: the achievement list (a cold query like
// Room's), the per-account "seen" record, the restore flag and the blocked set.
@OptIn(ExperimentalCoroutinesApi::class)
class UnlockWatcherTest {

    private fun ach(id: String, unlocked: Boolean) = Achievement(id, 1, 1, 1, AchievementCategory.HOURS, 1, isUnlocked = unlocked)

    private class Rig(initial: List<Achievement>) {
        // what the database holds right now; every collection of `achievements` re-reads it, like a Room query
        var committed: List<Achievement> = initial
        val achievements: Flow<List<Achievement>> = flow { emit(committed) }
        val seen = MutableStateFlow<Set<String>?>(null)
        val restored = MutableStateFlow<Boolean?>(null)
        val blocked = MutableStateFlow<Set<String>>(emptySet())
        val saved = mutableListOf<Set<String>>()
    }

    private fun watcher(rig: Rig) = UnlockWatcher(
        achievements = rig.achievements,
        seenIds = { rig.seen },
        saveSeen = { _, ids -> rig.saved += ids; rig.seen.value = ids },
        backupRestored = { rig.restored },
        blocked = rig.blocked
    )

    private fun TestScope.collect(rig: Rig, out: MutableList<Achievement?>) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { watcher(rig).watch(flowOf("alice")).collect { out += it } }
    }

    // Review finding C1: the restore commits the sessions and the flag together, but Room re-runs the
    // flags' queries before the achievement query. The decision then saw an OLD (empty) list with the
    // gate already open, seeded "seen" with nothing, and every restored achievement fired afterwards.
    @Test
    fun restoredHistoryIsRecordedSilentlyEvenWhenTheListIsStale() = runTest(UnconfinedTestDispatcher()) {
        val rig = Rig(initial = listOf(ach("hours_1", false), ach("hours_10", false)))
        val shown = mutableListOf<Achievement?>()
        collect(rig, shown)
        advanceUntilIdle()

        // the restore commits: history is back in the database, and the flag flips first
        rig.committed = listOf(ach("hours_1", true), ach("hours_10", true))
        rig.restored.value = true
        advanceUntilIdle()

        assertEquals("everything that came back is recorded as already seen", setOf("hours_1", "hours_10"), rig.seen.value)
        assertTrue("nothing is celebrated", shown.all { it == null })
    }

    @Test
    fun anAccountWithASeenSetCelebratesWhatIsNew() = runTest(UnconfinedTestDispatcher()) {
        val rig = Rig(initial = listOf(ach("hours_1", true), ach("hours_10", true)))
        rig.restored.value = true
        rig.seen.value = setOf("hours_1")
        val shown = mutableListOf<Achievement?>()
        collect(rig, shown)
        advanceUntilIdle()

        assertEquals("hours_10", shown.filterNotNull().single().id)
        assertTrue(rig.saved.isEmpty())
    }

    @Test
    fun waitsWhileTheRestoreIsPending() = runTest(UnconfinedTestDispatcher()) {
        val rig = Rig(initial = listOf(ach("hours_1", true)))
        rig.seen.value = emptySet()
        rig.restored.value = false
        val shown = mutableListOf<Achievement?>()
        collect(rig, shown)
        advanceUntilIdle()

        assertTrue(shown.all { it == null })
        assertTrue(rig.saved.isEmpty())
    }

    // Review finding M1: a refused restore on a wiped phone must not seed "seen" from empty history.
    @Test
    fun aBlockedWipedPhoneDoesNotSeedAndDoesNotCelebrate() = runTest(UnconfinedTestDispatcher()) {
        val rig = Rig(initial = emptyList())
        rig.blocked.value = setOf("alice")
        rig.restored.value = false
        val shown = mutableListOf<Achievement?>()
        collect(rig, shown)
        advanceUntilIdle()

        assertNull(rig.seen.value)
        assertTrue(rig.saved.isEmpty())
        assertTrue(shown.all { it == null })
    }

    @Test
    fun aBlockedAccountWithASeenSetStillCelebrates() = runTest(UnconfinedTestDispatcher()) {
        val rig = Rig(initial = listOf(ach("hours_1", true)))
        rig.blocked.value = setOf("alice")
        rig.restored.value = false
        rig.seen.value = emptySet()
        val shown = mutableListOf<Achievement?>()
        collect(rig, shown)
        advanceUntilIdle()

        assertEquals("hours_1", shown.filterNotNull().single().id)
    }

    @Test
    fun signedOutShowsNothing() = runTest(UnconfinedTestDispatcher()) {
        val rig = Rig(initial = listOf(ach("hours_1", true)))
        val shown = mutableListOf<Achievement?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { watcher(rig).watch(flowOf(null)).collect { shown += it } }
        advanceUntilIdle()
        assertTrue(shown.all { it == null })
    }
}
