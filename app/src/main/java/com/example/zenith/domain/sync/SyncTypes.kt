package com.example.zenith.domain.sync

import kotlinx.coroutines.flow.Flow

// Outcome of one attempt to push an account's leaderboard totals.
sealed class SyncResult {
    /** Everything that needed pushing is now in the cloud. */
    data object Synced : SyncResult()

    /** The account has nothing pending. */
    data object NothingToSync : SyncResult()

    data object NotSignedIn : SyncResult()

    /** Not safe to push yet (e.g. legacy sessions still waiting to be claimed). Retried on the next trigger. */
    data class Deferred(val reason: String) : SyncResult()

    /** No network or the service did not answer in time. */
    data object Offline : SyncResult()

    /** The cloud refused or failed; [code] is a short non-personal code. */
    data class Failed(val code: String) : SyncResult()

    /** Worth retrying after a delay. */
    val isRetryable: Boolean get() = this is Offline || this is Failed
}

/** Does the actual work of a sync attempt. */
fun interface SyncRunner {
    suspend fun syncIfDirty(): SyncResult
}

/** Asks for a sync without waiting for it. Never blocks and never throws. */
fun interface SyncScheduler {
    fun requestSync()
}

/** Tells when the device has a usable network. */
interface NetworkMonitor {
    val isOnline: Flow<Boolean>
}

// Bounded retry schedule for failed syncs while the process is alive: 30 s, 2 min, 10 min, then
// every 15 min, at most MAX_ATTEMPTS attempts in a row. A new trigger (app start, foreground,
// connectivity, sign-in, a new session) starts a fresh burst. The dirty flag is persisted, so
// giving up here never loses anything.
object SyncBackoff {
    const val MAX_ATTEMPTS = 6

    fun delayMs(failures: Int): Long = when {
        failures <= 1 -> 30_000L
        failures == 2 -> 2 * 60_000L
        failures == 3 -> 10 * 60_000L
        else -> 15 * 60_000L
    }

    fun shouldRetry(failures: Int): Boolean = failures < MAX_ATTEMPTS
}
