package com.example.zenith.domain.sync

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

// The backup runs first, then the leaderboard; the coordinator sees one combined result.
class CompositeSyncRunnerTest {

    private class Recording(private val name: String, private val log: MutableList<String>, private val result: () -> SyncResult) : SyncRunner {
        override suspend fun syncIfDirty(): SyncResult { log += name; return result() }
    }

    private fun run(vararg runners: SyncRunner): SyncResult = runBlocking { CompositeSyncRunner(runners.toList()).syncIfDirty() }

    @Test
    fun runsEveryRunnerInOrder() {
        val log = mutableListOf<String>()
        run(Recording("backup", log) { SyncResult.Synced }, Recording("board", log) { SyncResult.Synced })
        assertEquals(listOf("backup", "board"), log)
    }

    @Test
    fun aRetryableResultWinsOverSynced() {
        val log = mutableListOf<String>()
        val result = run(Recording("backup", log) { SyncResult.Offline }, Recording("board", log) { SyncResult.Synced })
        assertEquals(SyncResult.Offline, result)
        assertEquals("the second runner still ran", listOf("backup", "board"), log)
    }

    @Test
    fun theFirstRetryableResultIsReturned() {
        val log = mutableListOf<String>()
        val result = run(Recording("a", log) { SyncResult.Failed("PERMISSION_DENIED") }, Recording("b", log) { SyncResult.Offline })
        assertEquals(SyncResult.Failed("PERMISSION_DENIED"), result)
    }

    @Test
    fun oneThrowingRunnerDoesNotSkipTheOthersAndCountsAsAFailure() {
        val log = mutableListOf<String>()
        val result = run(Recording("backup", log) { throw IllegalStateException("boom") }, Recording("board", log) { SyncResult.Synced })
        assertEquals(SyncResult.Failed("EXCEPTION"), result)
        assertEquals(listOf("backup", "board"), log)
    }

    @Test
    fun syncedWinsOverNothingToSync() {
        val log = mutableListOf<String>()
        assertEquals(SyncResult.Synced, run(Recording("a", log) { SyncResult.NothingToSync }, Recording("b", log) { SyncResult.Synced }))
    }

    @Test
    fun allNothingToSyncIsNothingToSync() {
        val log = mutableListOf<String>()
        assertEquals(SyncResult.NothingToSync, run(Recording("a", log) { SyncResult.NothingToSync }, Recording("b", log) { SyncResult.NothingToSync }))
    }

    @Test
    fun deferredBeatsNothingToSyncSoAWaitingRunnerIsNotHidden() {
        val log = mutableListOf<String>()
        assertEquals(
            SyncResult.Deferred("RESTORE_PENDING"),
            run(Recording("a", log) { SyncResult.NothingToSync }, Recording("b", log) { SyncResult.Deferred("RESTORE_PENDING") })
        )
    }

    @Test
    fun notSignedInWhenNobodyIsSignedIn() {
        val log = mutableListOf<String>()
        assertEquals(SyncResult.NotSignedIn, run(Recording("a", log) { SyncResult.NotSignedIn }, Recording("b", log) { SyncResult.NotSignedIn }))
    }
}
