package com.example.zenith.demo

import android.content.Context
import androidx.room.withTransaction
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.Category
import com.example.zenith.data.local.entity.DailyGoal
import com.example.zenith.data.local.entity.SyncState
import com.example.zenith.data.local.prefs.OnboardingStore
import com.example.zenith.data.remote.AppUser
import com.example.zenith.data.remote.AuthGateway
import com.example.zenith.data.remote.EntryWrite
import com.example.zenith.data.remote.GatewayRead
import com.example.zenith.data.remote.GatewayWrite
import com.example.zenith.data.remote.LeaderboardGateway
import com.example.zenith.data.remote.LeaderboardReader
import com.example.zenith.data.remote.LeaderboardResult
import com.example.zenith.data.remote.account.AccountAuth
import com.example.zenith.data.remote.account.AccountCloudGateway
import com.example.zenith.data.remote.account.AuthStep
import com.example.zenith.data.remote.account.CloudDeletion
import com.example.zenith.data.remote.backup.BackupRead
import com.example.zenith.data.remote.backup.BackupSettings
import com.example.zenith.data.remote.backup.SessionBackupGateway
import com.example.zenith.data.remote.backup.SessionDoc
import com.example.zenith.data.system.StartupTask
import com.example.zenith.domain.model.LeaderboardEntry
import com.example.zenith.domain.model.LeaderboardPeriod
import com.example.zenith.domain.sync.SyncResult
import com.example.zenith.domain.sync.SyncRunner
import com.example.zenith.domain.time.CurrentDate
import com.example.zenith.domain.time.PeriodKeys
import com.example.zenith.domain.time.TimeSource
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

// ─────────────────────────────────────────────────────────────────────────────
// Demo build only (store screenshots and the demo video). Nothing here talks to Firebase:
// a fixed fictional account, invented leaderboard rows, and sync that does nothing.
// ─────────────────────────────────────────────────────────────────────────────

@Singleton
class DemoAuth @Inject constructor() : AuthGateway, AccountAuth {
    private val user = MutableStateFlow<AppUser?>(AppUser(DemoAccount.UID, DemoAccount.NAME))
    override val currentUser: Flow<AppUser?> = user.asStateFlow()
    override fun signedInUser(): AppUser? = user.value
    override suspend fun signInWithGoogle(activityContext: Context): Result<AppUser> {
        val demo = AppUser(DemoAccount.UID, DemoAccount.NAME)
        user.value = demo
        return Result.success(demo)
    }
    override fun signOut() { user.value = null }

    // Deleting the demo account is not offered: the first step refuses, so nothing is touched.
    override suspend fun reauthenticate(activityContext: Context): AuthStep = AuthStep.Failed("DEMO")
    override suspend fun deleteUser(): AuthStep = AuthStep.Failed("DEMO")
}

class DemoOfflineCloud @Inject constructor() : LeaderboardGateway, SessionBackupGateway, AccountCloudGateway {
    override suspend fun read(userId: String, periodKeys: List<String>): GatewayRead = GatewayRead.Offline
    override suspend fun write(entries: List<EntryWrite>): GatewayWrite = GatewayWrite.Offline
    override suspend fun fetchAll(uid: String): BackupRead = BackupRead.Offline
    override suspend fun writeSessions(uid: String, docs: List<SessionDoc>): GatewayWrite = GatewayWrite.Offline
    override suspend fun writeSettings(uid: String, settings: BackupSettings, updatedAt: Long): GatewayWrite =
        GatewayWrite.Offline
    override suspend fun deleteAll(uid: String): CloudDeletion = CloudDeletion.Failed("DEMO")
}

/**
 * Invented rivals around the demo account's real local totals, so the board matches the
 * Analytics numbers. The demo account sits third. All names are fictional.
 */
class DemoLeaderboard @Inject constructor(
    private val db: AppDatabase,
    private val currentDate: CurrentDate
) : LeaderboardReader {

    override fun observe(period: LeaderboardPeriod): Flow<LeaderboardResult> =
        combine(db.sessionDao.getAllSessions(DemoAccount.UID), currentDate.today) { sessions, today ->
            val from = when (period) {
                LeaderboardPeriod.DAILY -> today
                LeaderboardPeriod.WEEKLY -> PeriodKeys.weekStart(today)
                LeaderboardPeriod.MONTHLY -> today.withDayOfMonth(1)
                LeaderboardPeriod.ALL_TIME -> null
            }
            val mine = sessions
                .filter { from == null || it.date >= from.toString() }
                .filter { it.date <= today.toString() }
                .sumOf { it.durationSeconds }
            LeaderboardResult.Data(board(period, mine))
        }

    private fun board(period: LeaderboardPeriod, mine: Int): List<LeaderboardEntry> {
        val base = maxOf(mine, TYPICAL_SECONDS.getValue(period))
        val shift = period.ordinal * 3
        val rivals = MULTIPLIERS.mapIndexed { i, m ->
            NAMES[(i + shift) % NAMES.size] to (base * m).toInt()
        }
        val rows = (rivals + (DemoAccount.NAME to mine)).sortedByDescending { it.second }
        return rows.mapIndexed { index, (name, seconds) ->
            val isMe = name == DemoAccount.NAME
            LeaderboardEntry(
                rank = index + 1,
                userId = if (isMe) DemoAccount.UID else "demo-rival-$index",
                displayName = name,
                totalSeconds = seconds,
                isCurrentUser = isMe
            )
        }
    }

    private companion object {
        val NAMES = listOf(
            "Priya Sharma", "Rohan Verma", "Ananya Iyer", "Kabir Singh", "Meera Nair",
            "Arjun Patel", "Sara Khan", "Ishaan Gupta", "Diya Menon", "Vikram Rao",
            "Neha Joshi", "Aditya Kulkarni", "Riya Das", "Karan Malhotra"
        )
        val MULTIPLIERS = listOf(1.21, 1.08, 0.94, 0.88, 0.81, 0.77, 0.70, 0.64, 0.57, 0.51, 0.44, 0.38, 0.31, 0.22)
        val TYPICAL_SECONDS = mapOf(
            LeaderboardPeriod.DAILY to 3 * 3600,
            LeaderboardPeriod.WEEKLY to 18 * 3600,
            LeaderboardPeriod.MONTHLY to 75 * 3600,
            LeaderboardPeriod.ALL_TIME to 450 * 3600
        )
    }
}

/** Fills an empty demo install with the generated history, in one transaction. */
class DemoSeeder @Inject constructor(
    private val db: AppDatabase,
    private val time: TimeSource,
    private val onboarding: OnboardingStore
) : StartupTask {
    override suspend fun run() {
        if (db.sessionDao.getAllSessions(DemoAccount.UID).first().isNotEmpty()) return
        val now = time.wallMs()
        val data = DemoHistory.generate(now, time.zoneId())
        db.withTransaction {
            db.sessionDao.insertSegmentsIgnoringDuplicates(data.sessions)
            data.customSubjects.forEach { name ->
                db.categoryDao.insertCategory(Category(name = name, isDefault = false, ownerUid = DemoAccount.UID))
            }
            db.dailyGoalDao.upsert(DailyGoal(DemoAccount.UID, data.goalMinutes))
            // "Restored" so the goal sheet and the unlock check behave like an existing account:
            // achievements already earned are recorded quietly instead of celebrated one by one.
            db.syncStateDao.insertIfAbsent(
                SyncState(
                    ownerUid = DemoAccount.UID, dirty = false, lastSyncedAt = now, lastError = null,
                    baselineKnown = true, backupRestored = true
                )
            )
        }
        // A fresh demo install opens with the guided tour, like a new install of the real app.
        onboarding.markTourPending()
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DemoCloudModule {
    @Binds abstract fun bindAuthGateway(impl: DemoAuth): AuthGateway
    @Binds abstract fun bindAccountAuth(impl: DemoAuth): AccountAuth
    @Binds abstract fun bindGateway(impl: DemoOfflineCloud): LeaderboardGateway
    @Binds abstract fun bindBackupGateway(impl: DemoOfflineCloud): SessionBackupGateway
    @Binds abstract fun bindAccountCloud(impl: DemoOfflineCloud): AccountCloudGateway
    @Binds abstract fun bindLeaderboardReader(impl: DemoLeaderboard): LeaderboardReader
    @Binds @IntoSet abstract fun bindSeeder(impl: DemoSeeder): StartupTask

    companion object {
        // Nothing to sync: the demo account has no cloud.
        @Provides
        @Singleton
        fun provideSyncRunner(): SyncRunner = SyncRunner { SyncResult.NothingToSync }
    }
}
