package com.example.zenith.domain.sync

import com.example.zenith.data.repository.CurrentOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// Decides WHEN to sync (the syncer decides WHAT). One sync runs at a time; any number of requests
// that arrive meanwhile collapse into one follow-up. Failures retry with SyncBackoff while the
// process is alive; a trigger arriving during a wait cuts the wait short and resets the backoff.
// Stop and the UI never wait for this: it runs on its own scope.
class SyncCoordinator(
    private val runner: SyncRunner,
    private val network: NetworkMonitor,
    private val owner: CurrentOwner,
    private val scope: CoroutineScope
) : SyncScheduler {

    private val triggers = Channel<Unit>(Channel.CONFLATED)
    private var started = false

    fun start() {
        if (started) return
        started = true
        scope.launch { loop() }
        // connectivity restored
        scope.launch { network.isOnline.distinctUntilChanged().filter { it }.collect { requestSync() } }
        // an account signed in
        scope.launch { owner.uid.filterNotNull().distinctUntilChanged().collect { requestSync() } }
    }

    override fun requestSync() {
        triggers.trySend(Unit)
    }

    fun onAppStart() = requestSync()

    fun onForeground() = requestSync()

    private suspend fun loop() {
        while (true) {
            triggers.receive()
            burst()
        }
    }

    private suspend fun burst() {
        var failures = 0
        while (true) {
            val result = try {
                runner.syncIfDirty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SyncResult.Failed("EXCEPTION")
            }
            if (!result.isRetryable) return
            failures++
            if (!SyncBackoff.shouldRetry(failures)) return
            val woken = withTimeoutOrNull(SyncBackoff.delayMs(failures)) { triggers.receive() }
            if (woken != null) failures = 0
        }
    }
}
