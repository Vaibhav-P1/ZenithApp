package com.example.zenith.data.remote

import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.remote.backup.BackupGate
import com.example.zenith.data.repository.CurrentOwner
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.model.LeaderboardPeriod
import com.example.zenith.domain.sync.LeaderboardExpiry
import com.example.zenith.domain.sync.SyncResult
import com.example.zenith.domain.sync.SyncRunner
import com.example.zenith.domain.time.CurrentDate
import com.example.zenith.domain.time.PeriodKeys
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// Pushes the signed-in account's period totals to the leaderboard.
//
// Room is the source of truth; cloud values are recomputed from it. Client-side protections
// (never lowering a cloud value by accident, keeping a reinstalled account's cloud score) are
// accident guards, NOT tamper-proofing: the totals are written by the app, so a modified client
// can claim anything the security rules allow. See documents/02b-firestore-layer-design.md.
@Singleton
class LeaderboardSyncer(
    private val db: AppDatabase,
    private val owner: CurrentOwner,
    private val repository: StudyRepository,
    private val currentDate: CurrentDate,
    private val gateway: LeaderboardGateway,
    private val timeoutMs: Long,
    private val nowMs: () -> Long,
    private val backupGate: BackupGate = BackupGate()
) : SyncRunner {

    @Inject
    constructor(
        db: AppDatabase,
        owner: CurrentOwner,
        repository: StudyRepository,
        currentDate: CurrentDate,
        gateway: LeaderboardGateway,
        backupGate: BackupGate
    ) : this(db, owner, repository, currentDate, gateway, DEFAULT_TIMEOUT_MS, { System.currentTimeMillis() }, backupGate)

    private val syncState get() = db.syncStateDao

    override suspend fun syncIfDirty(): SyncResult {
        val uid = owner.currentUid() ?: return SyncResult.NotSignedIn
        val state = syncState.get(uid)?.takeIf { it.dirty } ?: return SyncResult.NothingToSync

        // The account's cloud backup must be merged first: the all-time baseline below is measured
        // against the local history, which a restore can still enlarge. A REFUSED restore (for example
        // rules not deployed yet) does not hold the leaderboard back; the restore later corrects the offset.
        if (!state.backupRestored && !backupGate.isBlocked(uid)) return SyncResult.Deferred("RESTORE_PENDING")

        // Legacy sessions are still unassigned: a later claim would add them to the totals again.
        if (!repository.legacyData().first().isEmpty) return SyncResult.Deferred("LEGACY_PENDING")

        val date = currentDate.now()
        val keys = LeaderboardPeriod.values().associateWith { PeriodKeys.leaderboardKey(it, date) }
        val local = mapOf(
            LeaderboardPeriod.DAILY to repository.getTodaySeconds().first().toLong(),
            LeaderboardPeriod.WEEKLY to repository.getWeekSeconds().first().toLong(),
            LeaderboardPeriod.MONTHLY to repository.getMonthSeconds().first().toLong(),
            LeaderboardPeriod.ALL_TIME to repository.getTotalSecondsAllTime().first().toLong()
        )
        // The account may have been switched while the totals were being read.
        if (owner.currentUid() != uid) return SyncResult.Deferred("ACCOUNT_CHANGED")

        val read = withTimeoutOrNull(timeoutMs) { gateway.read(uid, keys.values.toList()) } ?: GatewayRead.Offline
        val cloud = when (read) {
            is GatewayRead.Ok -> read.totals
            GatewayRead.Offline -> return fail(uid, "OFFLINE", SyncResult.Offline)
            GatewayRead.Denied -> return fail(uid, "PERMISSION_DENIED", SyncResult.Failed("PERMISSION_DENIED"))
            is GatewayRead.Failed -> return fail(uid, read.code, SyncResult.Failed(read.code))
        }

        // First sync of this account on this install: keep the cloud all-time score.
        var offset = state.cloudOffsetSeconds
        if (!state.baselineKnown) {
            val cloudAllTime = cloud[keys.getValue(LeaderboardPeriod.ALL_TIME)] ?: 0L
            offset = maxOf(0L, cloudAllTime - local.getValue(LeaderboardPeriod.ALL_TIME))
            syncState.setBaseline(uid, offset)
        }

        val displayName = (owner.currentDisplayName() ?: "Anonymous").take(MAX_NAME_LENGTH)
        val writes = LeaderboardPeriod.values().mapNotNull { period ->
            val key = keys.getValue(period)
            val total = local.getValue(period) + if (period == LeaderboardPeriod.ALL_TIME) offset else 0L
            val stored = cloud[key]
            when {
                stored != null && total == stored -> null                       // nothing changed
                stored != null && total < stored && !state.allowDecrease -> null // never lower by accident
                else -> EntryWrite(
                    period = period,
                    periodKey = key,
                    userId = uid,
                    displayName = displayName,
                    totalSeconds = total,
                    allowDecrease = state.allowDecrease && stored != null && total < stored,
                    expireAt = LeaderboardExpiry.expireAt(period, date)
                )
            }
        }

        if (writes.isNotEmpty()) {
            when (val result = withTimeoutOrNull(timeoutMs) { gateway.write(writes) } ?: GatewayWrite.Offline) {
                GatewayWrite.Ok -> Unit
                GatewayWrite.Offline -> return fail(uid, "OFFLINE", SyncResult.Offline)
                GatewayWrite.Denied -> return fail(uid, "PERMISSION_DENIED", SyncResult.Failed("PERMISSION_DENIED"))
                is GatewayWrite.Failed -> return fail(uid, result.code, SyncResult.Failed(result.code))
            }
        }
        syncState.markSynced(uid, nowMs())
        return SyncResult.Synced
    }

    private suspend fun fail(uid: String, code: String, result: SyncResult): SyncResult {
        syncState.markFailed(uid, code)
        return result
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 15_000L
        const val MAX_NAME_LENGTH = 40
    }
}
