package com.example.zenith.data.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.zenith.data.remote.AuthRepository
import com.example.zenith.data.remote.FirestoreLeaderboardGateway
import com.example.zenith.data.remote.account.AccountAuth
import com.example.zenith.data.remote.account.AccountCloudGateway
import com.example.zenith.data.remote.account.FirestoreAccountCloudGateway
import com.example.zenith.data.remote.LeaderboardGateway
import com.example.zenith.data.remote.LeaderboardSyncer
import com.example.zenith.data.remote.backup.BackupSyncer
import com.example.zenith.data.remote.backup.FirestoreSessionBackupGateway
import com.example.zenith.data.remote.backup.SessionBackupGateway
import com.example.zenith.data.repository.CurrentOwner
import com.example.zenith.domain.sync.CompositeSyncRunner
import com.example.zenith.domain.sync.NetworkMonitor
import com.example.zenith.domain.sync.SyncCoordinator
import com.example.zenith.domain.sync.SyncRunner
import com.example.zenith.domain.sync.SyncScheduler
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

// Reports whether the device currently has a network that claims internet access.
@Singleton
class AndroidNetworkMonitor @Inject constructor(
    @ApplicationContext private val context: Context
) : NetworkMonitor {

    override val isOnline: Flow<Boolean> = callbackFlow {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        trySend(manager.hasInternet())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(true) }
            override fun onLost(network: Network) { trySend(manager.hasInternet()) }
        }
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }

    private fun ConnectivityManager.hasInternet(): Boolean =
        getNetworkCapabilities(activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncBindingsModule {
    @Binds abstract fun bindNetworkMonitor(impl: AndroidNetworkMonitor): NetworkMonitor
    @Binds abstract fun bindGateway(impl: FirestoreLeaderboardGateway): LeaderboardGateway
    @Binds abstract fun bindBackupGateway(impl: FirestoreSessionBackupGateway): SessionBackupGateway
    @Binds abstract fun bindAccountAuth(impl: AuthRepository): AccountAuth
    @Binds abstract fun bindAccountCloud(impl: FirestoreAccountCloudGateway): AccountCloudGateway
    @Binds abstract fun bindSyncScheduler(impl: SyncCoordinator): SyncScheduler
}

@Module
@InstallIn(SingletonComponent::class)
object SyncProvidersModule {

    // Lives as long as the process; sync and connectivity watching run here, never in the UI or the service.
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // The private cloud backup runs first, then the leaderboard (which waits for the backup's restore).
    @Provides
    @Singleton
    fun provideSyncRunner(backup: BackupSyncer, leaderboard: LeaderboardSyncer): SyncRunner =
        CompositeSyncRunner(listOf(backup, leaderboard))

    @Provides
    @Singleton
    fun provideSyncCoordinator(
        runner: SyncRunner,
        network: NetworkMonitor,
        owner: CurrentOwner,
        @ApplicationScope scope: CoroutineScope
    ): SyncCoordinator = SyncCoordinator(runner, network, owner, scope)
}
