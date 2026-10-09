package com.example.zenith.data.remote

import com.example.zenith.domain.model.LeaderboardPeriod
import java.time.Instant

// The only thing the sync logic knows about the cloud. An interface so the logic can be tested
// without Firebase. Implementations must never put names, UIDs or e-mail addresses in error codes.

/** One leaderboard entry to store for [userId] in the document of [periodKey]. */
data class EntryWrite(
    val period: LeaderboardPeriod,
    val periodKey: String,
    val userId: String,
    val displayName: String,
    val totalSeconds: Long,
    val allowDecrease: Boolean,
    /** Metadata only; null = never. The app does not depend on anything acting on it. */
    val expireAt: Instant?
)

sealed class GatewayRead {
    /** [totals] maps periodKey to the stored total; a key with no document is absent. */
    data class Ok(val totals: Map<String, Long>) : GatewayRead()
    data object Offline : GatewayRead()
    data object Denied : GatewayRead()
    data class Failed(val code: String) : GatewayRead()
}

sealed class GatewayWrite {
    data object Ok : GatewayWrite()
    data object Offline : GatewayWrite()
    data object Denied : GatewayWrite()
    data class Failed(val code: String) : GatewayWrite()
}

interface LeaderboardGateway {
    /** Reads this user's current entry in each of [periodKeys] from the server. */
    suspend fun read(userId: String, periodKeys: List<String>): GatewayRead

    /** Writes all [entries] atomically in one batch. */
    suspend fun write(entries: List<EntryWrite>): GatewayWrite
}
