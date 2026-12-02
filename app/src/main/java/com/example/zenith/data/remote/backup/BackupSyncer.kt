package com.example.zenith.data.remote.backup

import androidx.room.withTransaction
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.database.DEFAULT_CATEGORIES
import com.example.zenith.data.local.entity.Category
import com.example.zenith.data.local.entity.DailyGoal
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.local.entity.SyncState
import com.example.zenith.data.remote.GatewayWrite
import com.example.zenith.data.repository.CurrentOwner
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.goals.DailyGoalLimits
import com.example.zenith.domain.sync.NetworkMonitor
import com.example.zenith.domain.sync.SyncResult
import com.example.zenith.domain.sync.SyncRunner
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// Keeps the signed-in account's private cloud copy in step with Room (sessions, notes, custom
// subjects, daily goal). Room is the source of truth: a row is "dirty" until the version that is in
// the cloud equals the version on the phone, so a failed or interrupted upload simply retries.
// The first run on an install merges the existing backup in (restore); after that only dirty rows
// and changed settings are uploaded. Stop and the UI never wait for this.
@Singleton
class BackupSyncer(
    private val db: AppDatabase,
    private val owner: CurrentOwner,
    private val gateway: SessionBackupGateway,
    private val timeoutMs: Long,
    private val nowMs: () -> Long,
    private val gate: BackupGate = BackupGate(),
    private val marker: RestoreMarker = InMemoryRestoreMarker(),
    // The cloud library queues a write while offline and sends it later, so a retry would queue the
    // same documents again: never start a write (or a restore) without a network.
    private val isOnline: suspend () -> Boolean = { true }
) : SyncRunner {

    @Inject
    constructor(
        db: AppDatabase,
        owner: CurrentOwner,
        gateway: SessionBackupGateway,
        gate: BackupGate,
        marker: RestoreMarker,
        network: NetworkMonitor
    ) : this(db, owner, gateway, DEFAULT_TIMEOUT_MS, { System.currentTimeMillis() }, gate, marker, { network.isOnline.first() })

    override suspend fun syncIfDirty(): SyncResult {
        val uid = owner.currentUid() ?: return SyncResult.NotSignedIn
        db.syncStateDao.insertIfAbsent(SyncState(uid, dirty = false, lastSyncedAt = 0L, lastError = null))
        var state = db.syncStateDao.get(uid) ?: return SyncResult.NotSignedIn

        var changed = false
        // The Room flag alone is not enough: Android's own backup can bring it to a new phone.
        if (!state.backupRestored || !marker.isSet(uid)) {
            if (!isOnline()) return SyncResult.Offline
            restore(uid)?.let { return recorded(uid, it) }
            state = db.syncStateDao.get(uid) ?: return SyncResult.NotSignedIn
            changed = true
        }

        var uploaded = false

        while (true) {
            if (owner.currentUid() != uid) return SyncResult.Deferred("ACCOUNT_CHANGED")
            val rows = db.sessionDao.dirtyRows(uid, CHUNK)
            if (rows.isEmpty()) break
            if (!isOnline()) return SyncResult.Offline

            // Rows that can never meet the cloud rules leave the queue instead of blocking it.
            val fitted = rows.map { it to BackupSanitizer.fit(it.toDoc()) }
            fitted.filter { it.second == null }.forEach { (row, _) -> db.sessionDao.markSynced(row.id, row.updatedAt) }
            val sendable = fitted.mapNotNull { (row, doc) -> doc?.let { row to it } }

            if (sendable.isNotEmpty()) {
                val result = withTimeoutOrNull(timeoutMs) { gateway.writeSessions(uid, sendable.map { it.second }) }
                    ?: GatewayWrite.Offline
                when {
                    result == GatewayWrite.Ok -> {
                        // Record exactly the version that was uploaded; a row edited meanwhile stays dirty.
                        sendable.forEach { (row, _) -> db.sessionDao.markSynced(row.id, row.updatedAt) }
                    }
                    result == GatewayWrite.Denied && sendable.size > 1 ->
                        isolateRefusedRows(uid, sendable)?.let { return recorded(uid, it) }
                    else -> failure(result)?.let { return recorded(uid, it) }
                }
            }
            uploaded = true
        }

        if (owner.currentUid() != uid) return SyncResult.Deferred("ACCOUNT_CHANGED")
        val snapshot = BackupSettings(
            customCategories = db.categoryDao.customNames(uid).map { it.replace('\n', ' ') },
            goalMinutes = db.dailyGoalDao.observeMinutes(uid).first()
        ).fitted()
        val hash = snapshot.hash()
        if (hash != state.settingsHash) {
            if (!isOnline()) return SyncResult.Offline
            val result = withTimeoutOrNull(timeoutMs) { gateway.writeSettings(uid, snapshot, nowMs()) }
                ?: GatewayWrite.Offline
            failure(result)?.let { return recorded(uid, it) }
            db.syncStateDao.setSettingsHash(uid, hash)
            uploaded = true
        }

        return if (uploaded || changed) SyncResult.Synced else SyncResult.NothingToSync
    }

    // A refused batch means either "the rules are not deployed / the project is closed" (everything
    // is refused) or "one row breaks a rule" (only that row is refused). Writing the rows one by one
    // tells the two apart without discarding anything in the first case.
    private suspend fun isolateRefusedRows(uid: String, rows: List<Pair<StudySession, SessionDoc>>): SyncResult? {
        var accepted = 0
        val refused = mutableListOf<StudySession>()
        for ((row, doc) in rows) {
            val result = withTimeoutOrNull(timeoutMs) { gateway.writeSessions(uid, listOf(doc)) } ?: GatewayWrite.Offline
            when (result) {
                GatewayWrite.Ok -> { db.sessionDao.markSynced(row.id, row.updatedAt); accepted++ }
                GatewayWrite.Denied -> {
                    refused += row
                    // The first few all refused: it is the cloud, not the rows. Stop and keep everything queued.
                    if (accepted == 0 && refused.size >= PROBE) return SyncResult.Failed("PERMISSION_DENIED")
                }
                GatewayWrite.Offline -> return SyncResult.Offline
                is GatewayWrite.Failed -> return SyncResult.Failed(result.code)
            }
        }
        if (accepted == 0) return SyncResult.Failed("PERMISSION_DENIED")
        // Some rows were accepted, so the refused ones are the odd rows: drop them from the queue for good.
        refused.forEach { db.sessionDao.markSynced(it.id, it.updatedAt) }
        return null
    }

    // ── Restore ─────────────────────────────────────────────────────────────

    /** Merges the account's cloud copy into Room once. Returns null when done, else why it could not. */
    private suspend fun restore(uid: String): SyncResult? {
        // The whole history is read in pages, so the restore gets a longer limit than one write.
        val read = withTimeoutOrNull(timeoutMs * FETCH_TIMEOUT_FACTOR) { gateway.fetchAll(uid) } ?: BackupRead.Offline
        val remote = when (read) {
            is BackupRead.Ok -> read
            BackupRead.Offline -> return SyncResult.Offline
            BackupRead.Denied -> { gate.block(uid); return SyncResult.Failed("PERMISSION_DENIED") }
            is BackupRead.Failed -> { gate.block(uid); return SyncResult.Failed(read.code) }
        }
        if (owner.currentUid() != uid) return SyncResult.Deferred("ACCOUNT_CHANGED")

        db.withTransaction {
            var newlyLiveSeconds = 0L
            var deletedALiveRow = false
            var anyChange = false
            val subjects = linkedSetOf<String>()

            remote.sessions.forEach { doc ->
                val local = findLocal(uid, doc)
                when (BackupMerge.decide(local, doc)) {
                    MergeAction.Insert -> {
                        if (db.sessionDao.insertRestored(doc.toSession(uid)) != -1L) {
                            anyChange = true
                            if (doc.deletedAt == null) newlyLiveSeconds += doc.durationSeconds
                        }
                    }
                    MergeAction.TakeRemote -> {
                        val wasLive = local!!.deletedAt == null
                        db.sessionDao.applyRemote(local.id, doc.category, doc.note, doc.deletedAt, doc.updatedAt)
                        anyChange = true
                        if (wasLive && doc.deletedAt != null) deletedALiveRow = true
                        if (!wasLive && doc.deletedAt == null) newlyLiveSeconds += local.durationSeconds
                    }
                    MergeAction.KeepLocal -> Unit
                }
                subjects += doc.category
            }

            // Subjects: every custom name from the sessions and the settings document must exist.
            remote.settings?.customCategories?.let { subjects += it }
            subjects.forEach { name -> ensureCustomSubject(uid, name) }

            // The goal comes back only when this account has none yet.
            remote.settings?.goalMinutes?.let { goal ->
                if (db.dailyGoalDao.observeMinutes(uid).first() == null) {
                    db.dailyGoalDao.upsert(DailyGoal(uid, DailyGoalLimits.clamp(goal)))
                }
            }

            val state = db.syncStateDao.get(uid)
            // Seconds that are now present locally were previously counted inside the cloud offset.
            if (newlyLiveSeconds > 0 && state?.baselineKnown == true) db.syncStateDao.reduceOffset(uid, newlyLiveSeconds)
            if (deletedALiveRow) db.syncStateDao.requestDecrease(uid)
            if (anyChange) db.syncStateDao.markDirty(uid)
            db.syncStateDao.setBackupRestored(uid)
        }
        marker.set(uid)
        gate.unblock(uid)
        return null
    }

    private suspend fun findLocal(uid: String, doc: SessionDoc): StudySession? =
        if (doc.clientSessionId != null) db.sessionDao.findByClientKey(uid, doc.clientSessionId, doc.segmentIndex)
        else db.sessionDao.findLegacyByStart(uid, doc.startTime)

    // Built-in subjects are seeded by the app itself; only the account's own subjects are restored.
    private suspend fun ensureCustomSubject(uid: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.length > StudyRepository.MAX_CATEGORY_LENGTH) return
        if (DEFAULT_CATEGORIES.any { it.equals(trimmed, ignoreCase = true) }) return
        if (db.categoryDao.countByName(uid, trimmed) == 0) {
            db.categoryDao.insertCategory(Category(name = trimmed, isDefault = false, ownerUid = uid))
        }
    }

    private fun failure(result: GatewayWrite): SyncResult? = when (result) {
        GatewayWrite.Ok -> null
        GatewayWrite.Offline -> SyncResult.Offline
        GatewayWrite.Denied -> SyncResult.Failed("PERMISSION_DENIED")
        is GatewayWrite.Failed -> SyncResult.Failed(result.code)
    }

    // A refused or failed backup leaves a short non-personal code, so it can be seen in the field.
    private suspend fun recorded(uid: String, result: SyncResult): SyncResult {
        if (result is SyncResult.Failed) db.syncStateDao.markFailed(uid, "BACKUP_${result.code}")
        return result
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 20_000L
        const val FETCH_TIMEOUT_FACTOR = 6L
        const val CHUNK = 400
        private const val PROBE = 5
    }
}
