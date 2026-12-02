package com.example.zenith.data.remote

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.local.entity.SyncState
import com.example.zenith.data.remote.backup.BackupGate
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.model.LeaderboardPeriod
import com.example.zenith.domain.sync.SyncResult
import com.example.zenith.testutil.FakeCurrentDate
import com.example.zenith.testutil.FakeOwner
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeGateway : LeaderboardGateway {
    val cloud = mutableMapOf<String, Long>()
    var readOutcome: GatewayRead? = null
    var writeOutcome: GatewayWrite = GatewayWrite.Ok
    var hang = false
    val reads = mutableListOf<List<String>>()
    val writes = mutableListOf<List<EntryWrite>>()

    override suspend fun read(userId: String, periodKeys: List<String>): GatewayRead {
        reads += periodKeys
        if (hang) CompletableDeferred<Unit>().await()
        return readOutcome ?: GatewayRead.Ok(periodKeys.mapNotNull { k -> cloud[k]?.let { k to it } }.toMap())
    }

    override suspend fun write(entries: List<EntryWrite>): GatewayWrite {
        if (hang) CompletableDeferred<Unit>().await()
        writes += entries
        if (writeOutcome == GatewayWrite.Ok) entries.forEach { cloud[it.periodKey] = it.totalSeconds }
        return writeOutcome
    }
}

class LeaderboardSyncerTest {

    private lateinit var db: AppDatabase
    private lateinit var owner: FakeOwner
    private lateinit var gateway: FakeGateway
    private lateinit var syncer: LeaderboardSyncer
    private lateinit var backupGate: BackupGate

    private val today = LocalDate.of(2026, 10, 9)          // a Friday in ISO week 41

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        owner = FakeOwner("alice", displayName = "Alice")
        val date = FakeCurrentDate(today)
        gateway = FakeGateway()
        backupGate = BackupGate()
        syncer = LeaderboardSyncer(db, owner, StudyRepository(db, owner, date), date, gateway, timeoutMs = 300, nowMs = { 1_000L }, backupGate = backupGate)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun session(uid: String, date: String, seconds: Int) = db.sessionDao.insertSession(
        StudySession(category = "DSA", durationSeconds = seconds, startTime = 1, endTime = 2, date = date, ownerUid = uid)
    )

    // By default the account's cloud backup counts as already merged into this install.
    private suspend fun dirty(uid: String = "alice", restored: Boolean = true) {
        db.syncStateDao.insertIfAbsent(SyncState(uid, dirty = false, lastSyncedAt = 0, lastError = null, backupRestored = restored))
        db.syncStateDao.markDirty(uid)
    }

    // today 600, earlier this week 300, earlier this month 100, earlier 500: day 600 / week 900 / month 1000 / all 1500
    private suspend fun typicalHistory(uid: String = "alice") {
        session(uid, "2026-10-09", 600); session(uid, "2026-10-06", 300)
        session(uid, "2026-10-01", 100); session(uid, "2026-09-15", 500)
    }

    private fun EntryWrite.key() = period to periodKey

    @Test
    fun signedOutWritesNothing() = runBlocking {
        owner.signIn(null)
        assertEquals(SyncResult.NotSignedIn, syncer.syncIfDirty())
        assertTrue(gateway.reads.isEmpty() && gateway.writes.isEmpty())
    }

    @Test
    fun cleanAccountsAreLeftAlone() = runBlocking {
        typicalHistory()
        assertEquals(SyncResult.NothingToSync, syncer.syncIfDirty())
        assertTrue(gateway.reads.isEmpty() && gateway.writes.isEmpty())
    }

    @Test
    fun pendingLegacyDataDefersTheSyncSoItIsNeverCountedTwice() = runBlocking {
        typicalHistory(); session("", "2026-10-02", 900); dirty()

        val result = syncer.syncIfDirty()

        assertTrue(result is SyncResult.Deferred)
        assertTrue(gateway.writes.isEmpty())
        assertTrue(db.syncStateDao.get("alice")!!.dirty)
    }

    // ── Cloud backup interplay (Part 6) ─────────────────────────────────────

    @Test
    fun theLeaderboardWaitsUntilTheBackupIsMergedSoTheBaselineSeesRestoredSessions() = runBlocking {
        typicalHistory(); dirty(restored = false)

        val result = syncer.syncIfDirty()

        assertEquals(SyncResult.Deferred("RESTORE_PENDING"), result)
        assertTrue(gateway.reads.isEmpty() && gateway.writes.isEmpty())
        assertTrue(db.syncStateDao.get("alice")!!.dirty)
    }

    @Test
    fun anUnavailableBackupDoesNotStopTheLeaderboard() = runBlocking {
        typicalHistory(); dirty(restored = false)
        backupGate.block("alice")   // the backup's restore was refused (for example, rules not deployed yet)

        assertEquals(SyncResult.Synced, syncer.syncIfDirty())
        assertEquals(1500L, gateway.writes.single().first { it.period == LeaderboardPeriod.ALL_TIME }.totalSeconds)
    }

    @Test
    fun aSyncWritesAllFourPeriodsInOneBatchWithMetadata() = runBlocking {
        typicalHistory(); dirty()

        assertEquals(SyncResult.Synced, syncer.syncIfDirty())

        assertEquals(1, gateway.writes.size)
        val byPeriod = gateway.writes.single().associateBy { it.period }
        assertEquals(setOf(LeaderboardPeriod.DAILY, LeaderboardPeriod.WEEKLY, LeaderboardPeriod.MONTHLY, LeaderboardPeriod.ALL_TIME), byPeriod.keys)
        assertEquals(600L, byPeriod[LeaderboardPeriod.DAILY]!!.totalSeconds)
        assertEquals(900L, byPeriod[LeaderboardPeriod.WEEKLY]!!.totalSeconds)
        assertEquals(1000L, byPeriod[LeaderboardPeriod.MONTHLY]!!.totalSeconds)
        assertEquals(1500L, byPeriod[LeaderboardPeriod.ALL_TIME]!!.totalSeconds)
        assertEquals("2026-10-09", byPeriod[LeaderboardPeriod.DAILY]!!.periodKey)
        assertEquals("2026-W41", byPeriod[LeaderboardPeriod.WEEKLY]!!.periodKey)
        assertEquals("2026-10", byPeriod[LeaderboardPeriod.MONTHLY]!!.periodKey)
        assertEquals("allTime", byPeriod[LeaderboardPeriod.ALL_TIME]!!.periodKey)
        assertEquals(Instant.parse("2026-10-18T00:00:00Z"), byPeriod[LeaderboardPeriod.DAILY]!!.expireAt)
        assertNull(byPeriod[LeaderboardPeriod.ALL_TIME]!!.expireAt)
        assertTrue(byPeriod.values.all { it.userId == "alice" && it.displayName == "Alice" && !it.allowDecrease })
    }

    @Test
    fun successClearsDirtyAndRecordsTheTime() = runBlocking {
        typicalHistory(); dirty()
        syncer.syncIfDirty()
        val state = db.syncStateDao.get("alice")!!
        assertFalse(state.dirty)
        assertEquals(1_000L, state.lastSyncedAt)
        assertNull(state.lastError)
        assertEquals(SyncResult.NothingToSync, syncer.syncIfDirty())
    }

    @Test
    fun offlineWriteKeepsTheAccountDirtyAndNeverThrows() = runBlocking {
        typicalHistory(); dirty()
        gateway.writeOutcome = GatewayWrite.Offline

        assertEquals(SyncResult.Offline, syncer.syncIfDirty())

        val state = db.syncStateDao.get("alice")!!
        assertTrue(state.dirty)
        assertEquals("OFFLINE", state.lastError)
    }

    @Test
    fun deniedWriteKeepsDirtyAndRecordsAShortCode() = runBlocking {
        typicalHistory(); dirty()
        gateway.writeOutcome = GatewayWrite.Denied

        assertEquals(SyncResult.Failed("PERMISSION_DENIED"), syncer.syncIfDirty())
        assertTrue(db.syncStateDao.get("alice")!!.dirty)
        assertEquals("PERMISSION_DENIED", db.syncStateDao.get("alice")!!.lastError)
    }

    @Test
    fun failedReadWritesNothing() = runBlocking {
        typicalHistory(); dirty()
        gateway.readOutcome = GatewayRead.Offline

        assertEquals(SyncResult.Offline, syncer.syncIfDirty())
        assertTrue(gateway.writes.isEmpty())
        assertTrue(db.syncStateDao.get("alice")!!.dirty)
    }

    @Test
    fun aGatewayThatNeverAnswersIsCutOffAndReportedOffline() = runBlocking {
        typicalHistory(); dirty()
        gateway.hang = true

        val result = withTimeout(5_000) { syncer.syncIfDirty() }

        assertEquals(SyncResult.Offline, result)
        assertTrue(db.syncStateDao.get("alice")!!.dirty)
    }

    @Test
    fun aReinstallKeepsTheCloudScoreAndNewSessionsAddToIt() = runBlocking {
        gateway.cloud["allTime"] = 36_000
        session("alice", "2026-10-09", 600); dirty()

        syncer.syncIfDirty()

        // local all-time 600 == cloud 36 000 minus the 35 400 this install has never seen -> unchanged, not written
        assertFalse(gateway.writes.single().any { it.period == LeaderboardPeriod.ALL_TIME })
        val state = db.syncStateDao.get("alice")!!
        assertTrue(state.baselineKnown)
        assertEquals(35_400L, state.cloudOffsetSeconds)

        session("alice", "2026-10-09", 60); dirty()
        syncer.syncIfDirty()
        assertEquals(36_060L, gateway.cloud["allTime"])
    }

    @Test
    fun theOffsetIsNeverNegativeAndIsOnlyComputedOnce() = runBlocking {
        gateway.cloud["allTime"] = 100
        session("alice", "2026-10-09", 600); dirty()
        syncer.syncIfDirty()
        assertEquals(0L, db.syncStateDao.get("alice")!!.cloudOffsetSeconds)
        assertEquals(600L, gateway.cloud["allTime"])

        gateway.cloud["allTime"] = 999_999            // changed elsewhere; the baseline must not be recomputed
        session("alice", "2026-10-09", 10); dirty()
        syncer.syncIfDirty()
        assertEquals(0L, db.syncStateDao.get("alice")!!.cloudOffsetSeconds)
    }

    @Test
    fun aNormalSyncNeverLowersAHigherCloudValue() = runBlocking {
        typicalHistory(); dirty()
        gateway.cloud["2026-10-09"] = 5_000            // e.g. studied more today on another device

        syncer.syncIfDirty()

        val written = gateway.writes.single().map { it.period }
        assertFalse(LeaderboardPeriod.DAILY in written)
        assertTrue(LeaderboardPeriod.WEEKLY in written)
        assertEquals(5_000L, gateway.cloud["2026-10-09"])
        assertFalse(db.syncStateDao.get("alice")!!.dirty)
    }

    @Test
    fun aRequestedRecalculationMayLowerTheCloudValueExactlyOnce() = runBlocking {
        typicalHistory(); dirty()
        gateway.cloud["2026-10-09"] = 5_000
        db.syncStateDao.requestDecrease("alice")

        syncer.syncIfDirty()

        val daily = gateway.writes.single().first { it.period == LeaderboardPeriod.DAILY }
        assertEquals(600L, daily.totalSeconds)
        assertTrue(daily.allowDecrease)
        assertEquals(600L, gateway.cloud["2026-10-09"])
        assertFalse(db.syncStateDao.get("alice")!!.allowDecrease)       // consumed by the successful push
    }

    @Test
    fun theDecreaseRequestSurvivesAFailedPush() = runBlocking {
        typicalHistory(); dirty()
        db.syncStateDao.requestDecrease("alice")
        gateway.writeOutcome = GatewayWrite.Offline

        syncer.syncIfDirty()

        assertTrue(db.syncStateDao.get("alice")!!.allowDecrease)
    }

    @Test
    fun nothingIsWrittenWhenTheCloudAlreadyMatches() = runBlocking {
        typicalHistory(); dirty()
        syncer.syncIfDirty()
        val writesAfterFirst = gateway.writes.size
        dirty()

        assertEquals(SyncResult.Synced, syncer.syncIfDirty())

        assertEquals(writesAfterFirst, gateway.writes.size)
        assertFalse(db.syncStateDao.get("alice")!!.dirty)
    }

    @Test
    fun eachAccountSyncsOnlyItsOwnDataAndStateAndHistoryOfOthersIsUntouched() = runBlocking {
        typicalHistory("alice"); session("bob", "2026-10-09", 77); dirty("alice"); dirty("bob")
        owner.signIn("bob"); owner.displayName = "Bob"

        syncer.syncIfDirty()

        val written = gateway.writes.single()
        assertTrue(written.all { it.userId == "bob" && it.displayName == "Bob" && it.totalSeconds == 77L })
        assertTrue(db.syncStateDao.get("alice")!!.dirty)
        assertFalse(db.syncStateDao.get("bob")!!.dirty)
    }

    @Test
    fun noPersonalDataEndsUpInTheStoredErrorCode() = runBlocking {
        typicalHistory(); dirty()
        gateway.writeOutcome = GatewayWrite.Failed("UNAVAILABLE")
        syncer.syncIfDirty()
        val error = db.syncStateDao.get("alice")!!.lastError
        assertNotNull(error)
        assertEquals("UNAVAILABLE", error)
    }
}
