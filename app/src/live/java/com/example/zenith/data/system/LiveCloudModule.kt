package com.example.zenith.data.system

import com.example.zenith.data.remote.AuthGateway
import com.example.zenith.data.remote.AuthRepository
import com.example.zenith.data.remote.FirestoreLeaderboardGateway
import com.example.zenith.data.remote.LeaderboardGateway
import com.example.zenith.data.remote.LeaderboardReader
import com.example.zenith.data.remote.LeaderboardSyncer
import com.example.zenith.data.remote.account.AccountAuth
import com.example.zenith.data.remote.account.AccountCloudGateway
import com.example.zenith.data.remote.account.FirestoreAccountCloudGateway
import com.example.zenith.data.remote.backup.BackupSyncer
import com.example.zenith.data.remote.backup.FirestoreSessionBackupGateway
import com.example.zenith.data.remote.backup.SessionBackupGateway
import com.example.zenith.domain.sync.CompositeSyncRunner
import com.example.zenith.domain.sync.SyncRunner
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// The real cloud: Google sign-in through Firebase Auth, and Firestore for the leaderboard,
// the private backup and account deletion. Used by the debug and release builds (src/live).
@Module
@InstallIn(SingletonComponent::class)
abstract class LiveCloudModule {
    @Binds abstract fun bindAuthGateway(impl: AuthRepository): AuthGateway
    @Binds abstract fun bindAccountAuth(impl: AuthRepository): AccountAuth
    @Binds abstract fun bindGateway(impl: FirestoreLeaderboardGateway): LeaderboardGateway
    @Binds abstract fun bindLeaderboardReader(impl: FirestoreLeaderboardGateway): LeaderboardReader
    @Binds abstract fun bindBackupGateway(impl: FirestoreSessionBackupGateway): SessionBackupGateway
    @Binds abstract fun bindAccountCloud(impl: FirestoreAccountCloudGateway): AccountCloudGateway

    companion object {
        // The private cloud backup runs first, then the leaderboard (which waits for the backup's restore).
        @Provides
        @Singleton
        fun provideSyncRunner(backup: BackupSyncer, leaderboard: LeaderboardSyncer): SyncRunner =
            CompositeSyncRunner(listOf(backup, leaderboard))
    }
}
