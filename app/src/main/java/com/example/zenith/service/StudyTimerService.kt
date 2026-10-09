package com.example.zenith.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.example.zenith.MainActivity
import com.example.zenith.R
import com.example.zenith.data.local.entity.ActiveSession
import com.example.zenith.data.repository.ActiveSessionRepository
import com.example.zenith.data.repository.FinalizeResult
import com.example.zenith.data.repository.SessionCompleter
import com.example.zenith.domain.time.TimeSource
import com.example.zenith.domain.timer.Clocks
import com.example.zenith.domain.timer.InterruptReason
import com.example.zenith.domain.timer.RecoveryDecision
import com.example.zenith.domain.timer.TimerRecovery
import com.example.zenith.domain.timer.Trigger
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

// ─────────────────────────────────────────────────────────────────────────────
// StudyTimerService — foreground service that keeps a study session alive.
//
// The session itself lives in Room (ActiveSessionRepository), not in this class, so it
// survives process death. This service only:
//   • starts/pauses/resumes/stops the persisted session on request,
//   • writes a heartbeat every 30 s and enforces the 12 h cap,
//   • shows the notification (system chronometer; re-posted only on state changes),
//   • recovers after the system restarts it (null intent) following TimerRecovery.
// ─────────────────────────────────────────────────────────────────────────────

@AndroidEntryPoint
class StudyTimerService : Service() {

    @Inject lateinit var sessions: ActiveSessionRepository
    @Inject lateinit var completer: SessionCompleter
    @Inject lateinit var time: TimeSource

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var heartbeatJob: Job? = null

    companion object {
        const val ACTION_START    = "ACTION_START"
        const val ACTION_STOP     = "ACTION_STOP"
        const val ACTION_PAUSE    = "ACTION_PAUSE"
        const val ACTION_RESUME   = "ACTION_RESUME"

        const val EXTRA_CATEGORY  = "EXTRA_CATEGORY"
        const val EXTRA_OWNER     = "EXTRA_OWNER"

        const val CHANNEL_ID      = "zenith_timer_channel"
        const val NOTIFICATION_ID = 1001
        private const val EVENT_NOTIFICATION_ID = 1002

        // True while a service instance exists in this process. Recovery uses it to tell
        // "the service never died" apart from "the process was killed".
        @Volatile
        var isAlive: Boolean = false
            private set

        // Category chosen on the Home screen while no session is active.
        private val _selectedCategory = MutableStateFlow("DSA")
        val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

        fun setCategory(category: String) {
            _selectedCategory.value = category
        }

        fun startIntent(context: Context, category: String, ownerUid: String): Intent =
            Intent(context, StudyTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CATEGORY, category)
                putExtra(EXTRA_OWNER, ownerUid)
            }

        fun stopIntent(context: Context): Intent =
            Intent(context, StudyTimerService::class.java).apply { action = ACTION_STOP }

        fun pauseIntent(context: Context): Intent =
            Intent(context, StudyTimerService::class.java).apply { action = ACTION_PAUSE }

        fun resumeIntent(context: Context): Intent =
            Intent(context, StudyTimerService::class.java).apply { action = ACTION_RESUME }
    }

    override fun onCreate() {
        super.onCreate()
        isAlive = true
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START  -> handleStart(intent)
            ACTION_PAUSE  -> serviceScope.launch {
                heartbeatJob?.cancel()
                sessions.pause()
                refreshNotification()
            }
            ACTION_RESUME -> serviceScope.launch {
                if (sessions.resume() != null) {
                    refreshNotification()
                    startHeartbeat()
                }
            }
            ACTION_STOP   -> serviceScope.launch {
                heartbeatJob?.cancel()
                completer.stop()
                endService()
            }
            // A null intent means the system restarted the service after killing it.
            else          -> handleRestart()
        }
        return START_STICKY
    }

    // The session row must exist and startForeground must be called within a few seconds of
    // startForegroundService(), so these two entry points read Room synchronously. The row is
    // tiny and the read takes milliseconds.
    private fun handleStart(intent: Intent) {
        val owner = intent.getStringExtra(EXTRA_OWNER).orEmpty()
        val category = intent.getStringExtra(EXTRA_CATEGORY) ?: _selectedCategory.value
        val session = runBlocking(Dispatchers.IO) { sessions.start(owner, category) }
        startForegroundSafely(buildNotification(session))
        if (session.state == ActiveSession.STATE_RUNNING) startHeartbeat()
    }

    private fun handleRestart() {
        val session = runBlocking(Dispatchers.IO) { sessions.current() }
        val decision = TimerRecovery.decide(session, clocks(), Trigger.SERVICE_RESTART, serviceAlive = false)
        Log.i("Zenith", "Service restart recovery: ${decision.javaClass.simpleName}")

        when (decision) {
            RecoveryDecision.Resume -> {
                val resumed = checkNotNull(session)
                if (startForegroundSafely(buildNotification(resumed))) {
                    if (resumed.state == ActiveSession.STATE_RUNNING) startHeartbeat()
                } else {
                    parkWithoutForeground()
                }
            }
            is RecoveryDecision.FinalizeAt -> serviceScope.launch {
                val result = completer.finalizeAt(decision)
                announceEnded(decision.reason, result)
                endService()
            }
            // Nothing running, or too stale for an automatic restart: leave the data alone.
            RecoveryDecision.LeaveForUser, RecoveryDecision.NoActiveSession -> stopSelf()
        }
    }

    // The system refused to let us run in the foreground (Android 12+ background limits).
    // Never pretend the timer is protected: pause it and ask the user to resume.
    private fun parkWithoutForeground() {
        serviceScope.launch {
            sessions.pause()
            postEventNotification(
                getString(R.string.timer_paused_title),
                getString(R.string.timer_paused_tap_to_resume)
            )
            endService(removeForegroundNotification = false)
        }
    }

    private fun startForegroundSafely(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else {
                    0
                }
                startForeground(NOTIFICATION_ID, notification, fgsType)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.e("Zenith", "startForeground failed: ${e.javaClass.simpleName}")
            false
        }
    }

    // Writes a heartbeat every 30 s and ends the session at the 12 h cap.
    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = serviceScope.launch {
            while (isActive) {
                delay(TimerRecovery.HEARTBEAT_MS)
                val s = sessions.current() ?: break
                if (s.state != ActiveSession.STATE_RUNNING) break

                if (sessions.elapsedMs(s) >= TimerRecovery.MAX_ACTIVE_MS) {
                    val cap = RecoveryDecision.FinalizeAt(
                        s.lastResumeWallMs + (TimerRecovery.MAX_ACTIVE_MS - s.accumulatedActiveMs),
                        InterruptReason.CAP
                    )
                    val result = completer.finalizeAt(cap)
                    announceEnded(cap.reason, result)
                    endService()
                    break
                }
                sessions.heartbeat()
            }
        }
    }

    private fun endService(removeForegroundNotification: Boolean = true) {
        heartbeatJob?.cancel()
        stopForeground(
            if (removeForegroundNotification) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_DETACH
        )
        stopSelf()
    }

    private fun clocks() = Clocks(time.wallMs(), time.elapsedRealtimeMs(), time.bootCount())

    // ── Notifications ───────────────────────────────────────────────────────

    private suspend fun refreshNotification() {
        val session = sessions.current() ?: return
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(session))
    }

    private fun announceEnded(reason: InterruptReason, result: FinalizeResult) {
        val saved = result as? FinalizeResult.Saved ?: return
        val minutes = saved.totalSeconds / 60
        val text = when (reason) {
            InterruptReason.CAP -> getString(R.string.session_ended_cap, minutes)
            InterruptReason.REBOOT -> getString(R.string.session_ended_reboot, minutes)
            InterruptReason.PROCESS_DEATH -> getString(R.string.session_ended_interrupted, minutes)
        }
        postEventNotification(getString(R.string.session_ended_title), text)
    }

    private fun postEventNotification(title: String, text: String) {
        val openApp = PendingIntent.getActivity(
            this, 3, Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setSilent(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(EVENT_NOTIFICATION_ID, notification)
    }

    private fun buildNotification(session: ActiveSession): Notification {
        val openAppPending = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent(this),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isRunning = session.state == ActiveSession.STATE_RUNNING
        val pauseResumePending = PendingIntent.getService(
            this, 2, if (isRunning) pauseIntent(this) else resumeIntent(this),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val elapsedMs = sessions.elapsedMs(session)
        val categoryName = session.category

        val logoBitmap: Bitmap? = try {
            BitmapFactory.decodeResource(resources, R.drawable.ic_zenith_logo_white)
        } catch (e: Exception) {
            null
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (isRunning) "ZENITH • Focus Session" else "ZENITH • Session Paused")
            .setContentText("Category: $categoryName")
            .setContentIntent(openAppPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setUsesChronometer(isRunning)
            .setWhen(time.wallMs() - elapsedMs)
            .setShowWhen(isRunning)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, if (isRunning) "Pause" else "Resume", pauseResumePending)
            .addAction(0, "Stop", stopPending)

        try {
            val customView = RemoteViews(packageName, R.layout.notification_custom_timer).apply {
                // The system draws the running time; no per-second notify() is needed.
                setChronometer(R.id.tvTimer, time.elapsedRealtimeMs() - elapsedMs, null, isRunning)
                setTextViewText(R.id.tvCategory, "Category: $categoryName")
                setTextViewText(R.id.btnPauseResume, if (isRunning) "Pause" else "Resume")
                setOnClickPendingIntent(R.id.btnPauseResume, pauseResumePending)
                setOnClickPendingIntent(R.id.btnStop, stopPending)
            }
            builder.setCustomContentView(customView)
            builder.setCustomBigContentView(customView)
        } catch (e: Exception) {
            Log.w("Zenith", "Could not apply custom RemoteViews: ${e.javaClass.simpleName}")
        }

        if (logoBitmap != null) builder.setLargeIcon(logoBitmap)
        return builder.build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Study Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows active study session"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        super.onDestroy()
        isAlive = false
        heartbeatJob?.cancel()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
