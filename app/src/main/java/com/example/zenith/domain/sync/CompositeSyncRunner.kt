package com.example.zenith.domain.sync

import kotlinx.coroutines.CancellationException

// Runs several syncers in order (the private cloud backup first, then the leaderboard) as one, so
// the coordinator keeps a single trigger and a single retry schedule. Every runner always gets its
// turn: a failure in one never skips the next. The combined result is the first one worth
// retrying; otherwise Synced if anything synced, then a deferral, then "nothing to do".
class CompositeSyncRunner(private val runners: List<SyncRunner>) : SyncRunner {

    override suspend fun syncIfDirty(): SyncResult {
        val results = runners.map { runner ->
            try {
                runner.syncIfDirty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SyncResult.Failed("EXCEPTION")
            }
        }
        return results.firstOrNull { it.isRetryable }
            ?: results.firstOrNull { it is SyncResult.Synced }
            ?: results.firstOrNull { it is SyncResult.Deferred }
            ?: results.firstOrNull { it is SyncResult.NothingToSync }
            ?: SyncResult.NotSignedIn
    }
}
