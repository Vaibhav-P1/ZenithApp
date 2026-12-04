package com.example.zenith.data.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.zenith.data.repository.CurrentOwner
import com.example.zenith.domain.sync.NetworkMonitor
import com.example.zenith.domain.sync.SyncCoordinator
import com.example.zenith.domain.sync.SyncRunner
import com.example.zenith.domain.sync.SyncScheduler
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.Multibinds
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

/** Work started once when the app process starts (none in the real build; the demo build seeds its data). */
fun interface StartupTask {
    suspend fun run()
}

// The cloud side (sign-in, Firestore gateways, the sync runner) is bound per build:
// src/live for debug and release, src/demo for the screenshot-only demo build.
@Module
@InstallIn(SingletonComponent::class)
abstract class SyncBindingsModule {
    @Binds abstract fun bindNetworkMonitor(impl: AndroidNetworkMonitor): NetworkMonitor
    @Binds abstract fun bindSyncScheduler(impl: SyncCoordinator): SyncScheduler
    @Multibinds abstract fun startupTasks(): Set<StartupTask>
}

@Module
@InstallIn(SingletonComponent::class)
object SyncProvidersModule {

    // Lives as long as the process; sync and connectivity watching run here, never in the UI or the service.
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun provideSyncCoordinator(
        runner: SyncRunner,
        network: NetworkMonitor,
        owner: CurrentOwner,
        @ApplicationScope scope: CoroutineScope
    ): SyncCoordinator = SyncCoordinator(runner, network, owner, scope)
}
