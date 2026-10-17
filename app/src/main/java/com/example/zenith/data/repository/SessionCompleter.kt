package com.example.zenith.data.repository

import android.util.Log
import com.example.zenith.domain.sync.SyncScheduler
import com.example.zenith.domain.timer.RecoveryDecision
import com.example.zenith.domain.timer.SessionEvent
import com.example.zenith.domain.timer.SessionEvents
import javax.inject.Inject
import javax.inject.Singleton

// The one place that ends a session: finalize in Room, tell the user, and ask for a sync. The
// sync is only REQUESTED (it runs later on its own scope), so Stop never waits for the network;
// the owner stays marked dirty until a sync succeeds.
@Singleton
class SessionCompleter @Inject constructor(
    private val sessions: ActiveSessionRepository,
    private val scheduler: SyncScheduler,
    private val events: SessionEvents
) {

    /** User pressed Stop. Safe to call repeatedly. */
    suspend fun stop(): FinalizeResult {
        val result = sessions.finalize()
        when (result) {
            is FinalizeResult.Saved -> {
                events.emit(SessionEvent.Saved(result.totalSeconds, result.segments.first().clientSessionId!!))
                requestSync()
            }
            is FinalizeResult.TooShort -> events.emit(SessionEvent.TooShort(result.totalSeconds))
            FinalizeResult.NothingActive -> Unit
        }
        return result
    }

    /** Recovery decided the session ended earlier (reboot, process death, cap). */
    suspend fun finalizeAt(decision: RecoveryDecision.FinalizeAt): FinalizeResult {
        val result = sessions.finalizeInterruptedAt(decision.endWallMs)
        if (result is FinalizeResult.Saved) {
            events.emit(SessionEvent.Interrupted(result.totalSeconds, decision.reason))
            requestSync()
        }
        return result
    }

    private fun requestSync() {
        try {
            scheduler.requestSync()
        } catch (e: Exception) {
            Log.w("Zenith", "Could not request a leaderboard sync: ${e.javaClass.simpleName}")
        }
    }
}
