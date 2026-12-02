package com.example.zenith.data.remote.backup

import com.example.zenith.data.remote.GatewayWrite

/** What a read of one account's whole backup returned. */
sealed class BackupRead {
    data class Ok(val sessions: List<SessionDoc>, val settings: BackupSettings?) : BackupRead()
    data object Offline : BackupRead()
    data object Denied : BackupRead()
    data class Failed(val code: String) : BackupRead()
}

// The only thing the backup logic knows about the cloud. An interface so the logic is tested
// without Firebase. Implementations must never put names, notes or UIDs in error codes.
interface SessionBackupGateway {
    /** Every session document and the settings document of [uid], read from the server. */
    suspend fun fetchAll(uid: String): BackupRead

    /** Writes whole session documents in one atomic batch (at most 400). */
    suspend fun writeSessions(uid: String, docs: List<SessionDoc>): GatewayWrite

    suspend fun writeSettings(uid: String, settings: BackupSettings, updatedAt: Long): GatewayWrite
}
