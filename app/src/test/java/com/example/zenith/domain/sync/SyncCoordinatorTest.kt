package com.example.zenith.domain.sync

import com.example.zenith.data.repository.CurrentOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class ScriptedRunner(private val script: MutableList<SyncResult>) : SyncRunner {
    var calls = 0
    var gate: CompletableDeferred<Unit>? = null
    var throwNext = false
    var concurrent = 0
    var maxConcurrent = 0
    override suspend fun syncIfDirty(): SyncResult {
        calls++
        concurrent++; maxConcurrent = maxOf(maxConcurrent, concurrent)
        try {
            gate?.await()
            if (throwNext) { throwNext = false; throw IllegalStateException("boom") }
            return if (script.isEmpty()) SyncResult.Synced else script.removeAt(0)
        } finally { concurrent-- }
    }
}

private class FakeNetwork : NetworkMonitor {
    val state = MutableStateFlow(false)
    override val isOnline: Flow<Boolean> = state
}

private class FakeUid(initial: String?) : CurrentOwner {
    val state = MutableStateFlow(initial)
    override val uid: Flow<String?> = state
    override fun currentUid(): String? = state.value
    override fun currentDisplayName(): String? = "Test"
}

@OptIn(ExperimentalCoroutinesApi::class)
class SyncCoordinatorTest {

    private val minute = 60_000L

    private class Rig(scope: TestScope, script: List<SyncResult> = emptyList(), uid: String? = null) {
        val runner = ScriptedRunner(script.toMutableList())
        val network = FakeNetwork()
        val owner = FakeUid(uid)
        val job: Job = SupervisorJob()
        val coordinator = SyncCoordinator(runner, network, owner, CoroutineScope(UnconfinedTestDispatcher(scope.testScheduler) + job))
    }

    @Test
    fun aRequestRunsOneSync() = runTest {
        val rig = Rig(this)
        rig.coordinator.start()
        rig.coordinator.requestSync()
        runCurrent()
        assertEquals(1, rig.runner.calls)
        rig.job.cancel()
    }

    @Test
    fun manyRequestsWhileASyncIsRunningRunOnlyOneAtATimeAndOneFollowUp() = runTest {
        val rig = Rig(this)
        rig.runner.gate = CompletableDeferred()
        rig.coordinator.start()
        repeat(5) { rig.coordinator.requestSync() }
        runCurrent()
        assertEquals(1, rig.runner.calls)
        rig.runner.gate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, rig.runner.maxConcurrent)
        assertEquals(2, rig.runner.calls)          // the requests that arrived meanwhile collapse into one follow-up
        rig.job.cancel()
    }

    @Test
    fun failuresRetryWithBackoffAndThenStop() = runTest {
        val failures = List(20) { SyncResult.Failed("UNAVAILABLE") }
        val rig = Rig(this, failures)
        rig.coordinator.start()
        rig.coordinator.requestSync()
        runCurrent()
        assertEquals(1, rig.runner.calls)

        advanceTimeBy(30_000 - 1); runCurrent(); assertEquals(1, rig.runner.calls)
        advanceTimeBy(2); runCurrent();           assertEquals(2, rig.runner.calls)       // after 30 s
        advanceTimeBy(2 * minute); runCurrent();  assertEquals(3, rig.runner.calls)       // then 2 min
        advanceTimeBy(10 * minute); runCurrent(); assertEquals(4, rig.runner.calls)       // then 10 min
        advanceTimeBy(15 * minute); runCurrent(); assertEquals(5, rig.runner.calls)       // then 15 min
        advanceTimeBy(15 * minute); runCurrent(); assertEquals(6, rig.runner.calls)

        advanceTimeBy(24 * 60 * minute); runCurrent()
        assertEquals(SyncBackoff.MAX_ATTEMPTS, rig.runner.calls)                          // bounded: gives up until a new trigger
        rig.job.cancel()
    }

    @Test
    fun offlineIsRetriedTheSameWayAsFailure() = runTest {
        val rig = Rig(this, listOf(SyncResult.Offline, SyncResult.Synced))
        rig.coordinator.start()
        rig.coordinator.requestSync()
        runCurrent()
        advanceTimeBy(31_000); runCurrent()
        assertEquals(2, rig.runner.calls)
        advanceTimeBy(24 * 60 * minute); runCurrent()
        assertEquals(2, rig.runner.calls)          // success ends the burst
        rig.job.cancel()
    }

    @Test
    fun resultsThatRetryingCannotFixAreNotRetried() = runTest {
        listOf(SyncResult.Synced, SyncResult.NothingToSync, SyncResult.NotSignedIn, SyncResult.Deferred("LEGACY_PENDING")).forEach { result ->
            val rig = Rig(this, listOf(result))
            rig.coordinator.start()
            rig.coordinator.requestSync()
            runCurrent()
            advanceTimeBy(60 * minute); runCurrent()
            assertEquals("$result", 1, rig.runner.calls)
            rig.job.cancel()
        }
    }

    @Test
    fun connectivityRestoredTriggersAnImmediateRetryAndResetsTheBackoff() = runTest {
        val rig = Rig(this, listOf(SyncResult.Offline, SyncResult.Offline, SyncResult.Synced))
        rig.coordinator.start()
        rig.coordinator.requestSync()
        runCurrent()
        assertEquals(1, rig.runner.calls)

        rig.network.state.value = true             // back online while waiting out the backoff
        runCurrent()
        assertEquals(2, rig.runner.calls)
        advanceTimeBy(31_000); runCurrent()
        assertEquals(3, rig.runner.calls)
        rig.job.cancel()
    }

    @Test
    fun goingOfflineDoesNotTriggerASync() = runTest {
        val rig = Rig(this)
        rig.network.state.value = true
        rig.coordinator.start(); runCurrent()
        val before = rig.runner.calls
        rig.network.state.value = false; runCurrent()
        assertEquals(before, rig.runner.calls)
        rig.job.cancel()
    }

    @Test
    fun appStartForegroundAndSignInEachTriggerASync() = runTest {
        val rig = Rig(this)
        rig.coordinator.start()
        rig.coordinator.onAppStart(); runCurrent();     assertEquals(1, rig.runner.calls)
        rig.coordinator.onForeground(); runCurrent();   assertEquals(2, rig.runner.calls)
        rig.owner.state.value = "alice"; runCurrent();  assertEquals(3, rig.runner.calls)
        rig.owner.state.value = null; runCurrent();     assertEquals(3, rig.runner.calls)   // sign-out is not a trigger
        rig.owner.state.value = "bob"; runCurrent();    assertEquals(4, rig.runner.calls)
        rig.job.cancel()
    }

    @Test
    fun aNewTriggerAfterGivingUpStartsAFreshBurst() = runTest {
        val rig = Rig(this, List(SyncBackoff.MAX_ATTEMPTS + 1) { SyncResult.Failed("X") } + SyncResult.Synced)
        rig.coordinator.start()
        rig.coordinator.requestSync(); runCurrent()
        advanceTimeBy(24 * 60 * minute); runCurrent()
        assertEquals(SyncBackoff.MAX_ATTEMPTS, rig.runner.calls)

        rig.coordinator.onForeground(); runCurrent()
        assertEquals(SyncBackoff.MAX_ATTEMPTS + 1, rig.runner.calls)
        rig.job.cancel()
    }

    @Test
    fun aCrashingSyncIsTreatedAsAFailureAndDoesNotKillTheCoordinator() = runTest {
        val rig = Rig(this)
        rig.runner.throwNext = true
        rig.coordinator.start()
        rig.coordinator.requestSync(); runCurrent()
        assertEquals(1, rig.runner.calls)
        advanceTimeBy(31_000); runCurrent()
        assertEquals(2, rig.runner.calls)           // retried, coordinator still alive
        rig.job.cancel()
    }

    @Test
    fun backoffScheduleIsBounded() {
        assertEquals(30_000L, SyncBackoff.delayMs(1))
        assertEquals(2 * minute, SyncBackoff.delayMs(2))
        assertEquals(10 * minute, SyncBackoff.delayMs(3))
        assertEquals(15 * minute, SyncBackoff.delayMs(4))
        assertEquals(15 * minute, SyncBackoff.delayMs(50))
        assertTrue(SyncBackoff.shouldRetry(SyncBackoff.MAX_ATTEMPTS - 1))
        assertTrue(!SyncBackoff.shouldRetry(SyncBackoff.MAX_ATTEMPTS))
    }
}
