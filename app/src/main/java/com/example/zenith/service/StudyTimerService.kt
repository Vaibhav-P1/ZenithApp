package com.example.zenith.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.zenith.MainActivity
import com.example.zenith.R
import kotlinx.coroutines.*

// ─────────────────────────────────────────────────────────────────────────────
// StudyTimerService — Foreground service that keeps timer alive in background
//
// What you'll learn:
//   • Foreground Service — Android component that keeps running when app backgrounds
//   • NotificationChannel — required for Android 8+ notifications
//   • PendingIntent — intent that fires when notification is tapped/actioned
//   • startForeground() — promotes service to foreground with notification
//
// Flow:
//   HomeViewModel.onStart() → starts this service with ACTION_START
//   HomeViewModel.onStop()  → stops this service with ACTION_STOP
//   Service updates notification every second independently
// ─────────────────────────────────────────────────────────────────────────────

class StudyTimerService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var timerJob: Job? = null

    private var elapsedSeconds = 0
    private var category = "Studying"
    private var isRunning = false

    companion object {
        const val ACTION_START    = "ACTION_START"
        const val ACTION_STOP     = "ACTION_STOP"
        const val ACTION_PAUSE    = "ACTION_PAUSE"
        const val ACTION_RESUME   = "ACTION_RESUME"

        const val EXTRA_CATEGORY  = "EXTRA_CATEGORY"
        const val EXTRA_SECONDS   = "EXTRA_SECONDS"

        const val CHANNEL_ID      = "zenith_timer_channel"
        const val NOTIFICATION_ID = 1001

        // Helper to build the intent
        fun startIntent(context: Context, category: String): Intent =
            Intent(context, StudyTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CATEGORY, category)
            }

        fun stopIntent(context: Context): Intent =
            Intent(context, StudyTimerService::class.java).apply {
                action = ACTION_STOP
            }

        fun pauseIntent(context: Context): Intent =
            Intent(context, StudyTimerService::class.java).apply {
                action = ACTION_PAUSE
            }

        fun resumeIntent(context: Context): Intent =
            Intent(context, StudyTimerService::class.java).apply {
                action = ACTION_RESUME
            }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                category       = intent.getStringExtra(EXTRA_CATEGORY) ?: "Studying"
                elapsedSeconds = intent.getIntExtra(EXTRA_SECONDS, 0)
                isRunning      = true
                startForeground(NOTIFICATION_ID, buildNotification())
                startTicking()
            }
            ACTION_PAUSE -> {
                isRunning = false
                timerJob?.cancel()
                updateNotification()
            }
            ACTION_RESUME -> {
                isRunning = true
                startTicking()
            }
            ACTION_STOP -> {
                stopSelf()
            }
        }
        return START_STICKY   // restart service if killed by system
    }

    private fun startTicking() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isRunning) {
                delay(1000L)
                elapsedSeconds++
                updateNotification()
            }
        }
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        // Tap notification → open app
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Stop action
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent(this),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Pause/Resume action
        val pauseResumePending = if (isRunning) {
            PendingIntent.getService(
                this, 2, pauseIntent(this),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            PendingIntent.getService(
                this, 2, resumeIntent(this),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val timeText = formatSeconds(elapsedSeconds)
        val statusText = if (isRunning) "Studying" else "Paused"

        return NotificationCompat.Builder( this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)   // we'll create this
            .setContentTitle("$statusText • $category")
            .setContentText(timeText)
            .setContentIntent(openAppPending)
            .setOngoing(true)               // can't be swiped away while running
            .setOnlyAlertOnce(true)         // don't make sound on every update
            .setSilent(true)                // no sound at all
            .setShowWhen(false)             // don't show timestamp
            .setPriority(NotificationCompat.PRIORITY_LOW)
            // Action buttons
            .addAction(
                0,
                if (isRunning) "Pause" else "Resume",
                pauseResumePending
            )
            .addAction(0, "Stop", stopPending)
            // Style — makes it look like media notification
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setShowActionsInCompactView(0, 1)
            )
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Study Timer",
            NotificationManager.IMPORTANCE_LOW      // low = no sound, no popup
        ).apply {
            description     = "Shows active study session"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    private fun formatSeconds(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return "%02d:%02d:%02d".format(h, m, s)
    }

    override fun onDestroy() {
        super.onDestroy()
        timerJob?.cancel()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}