package com.example.zenith

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.zenith.data.system.ApplicationScope
import com.example.zenith.data.system.StartupTask
import com.example.zenith.domain.sync.SyncCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// ZenithApplication — the Application class
//
// @HiltAndroidApp sets up the dependency injection container for the whole app.
// It also starts the leaderboard sync coordinator, which retries unsynced totals on app start,
// when the app comes to the foreground, and when connectivity returns (bounded; no WorkManager).
// ─────────────────────────────────────────────────────────────────────────────

@HiltAndroidApp
class ZenithApplication : Application() {

    @Inject lateinit var syncCoordinator: SyncCoordinator
    @Inject lateinit var startupTasks: Set<@JvmSuppressWildcards StartupTask>
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        startupTasks.forEach { task -> appScope.launch { task.run() } }
        syncCoordinator.start()
        syncCoordinator.onAppStart()

        // "Foreground" = the first activity starting after none was started.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(activity: Activity) {
                if (started++ == 0) syncCoordinator.onForeground()
            }
            override fun onActivityStopped(activity: Activity) { if (started > 0) started-- }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
