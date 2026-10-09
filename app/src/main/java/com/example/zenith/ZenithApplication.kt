package com.example.zenith

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.zenith.domain.sync.SyncCoordinator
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

    override fun onCreate() {
        super.onCreate()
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
