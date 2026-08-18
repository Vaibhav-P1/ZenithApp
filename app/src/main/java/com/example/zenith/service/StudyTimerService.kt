package com.example.zenith.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.zenith.MainActivity
import com.example.zenith.R
import com.example.zenith.data.remote.FirestoreRepository
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.ui.components.TimerState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// StudyTimerService — Foreground service that keeps timer alive in background
// ─────────────────────────────────────────────────────────────────────────────

@AndroidEntryPoint
class StudyTimerService : Service() {

    @Inject lateinit var repository: StudyRepository
    @Inject lateinit var firestoreRepository: FirestoreRepository

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var timerJob: Job? = null
    private var sessionStartTime: Long = 0L

    companion object {
        const val ACTION_START    = "ACTION_START"
        const val ACTION_STOP     = "ACTION_STOP"
        const val ACTION_PAUSE    = "ACTION_PAUSE"
        const val ACTION_RESUME   = "ACTION_RESUME"

        const val EXTRA_CATEGORY  = "EXTRA_CATEGORY"
        const val EXTRA_SECONDS   = "EXTRA_SECONDS"

        const val CHANNEL_ID      = "zenith_timer_channel"
        const val NOTIFICATION_ID = 1001

        // ── Single Source of Truth for Timer State ─────────────────────────
        private val _timerState = MutableStateFlow(TimerState.IDLE)
        val timerState: StateFlow<TimerState> = _timerState.asStateFlow()

        private val _totalSeconds = MutableStateFlow(0)
        val totalSeconds: StateFlow<Int> = _totalSeconds.asStateFlow()

        private val _selectedCategory = MutableStateFlow("DSA")
        val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

        fun setCategory(category: String) {
            if (_timerState.value == TimerState.IDLE) {
                _selectedCategory.value = category
            }
        }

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
                val cat = intent.getStringExtra(EXTRA_CATEGORY) ?: _selectedCategory.value
                _selectedCategory.value = cat
                if (sessionStartTime == 0L) {
                    sessionStartTime = System.currentTimeMillis()
                }
                _timerState.value = TimerState.RUNNING
                startForeground(NOTIFICATION_ID, buildNotification())
                startTicking()
            }
            ACTION_PAUSE -> {
                _timerState.value = TimerState.PAUSED
                timerJob?.cancel()
                updateNotification()
            }
            ACTION_RESUME -> {
                _timerState.value = TimerState.RUNNING
                startTicking()
            }
            ACTION_STOP -> {
                stopTimerAndSaveSession()
            }
        }
        return START_STICKY
    }

    private fun startTicking() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (_timerState.value == TimerState.RUNNING) {
                delay(1000L)
                _totalSeconds.value++
                updateNotification()
            }
        }
    }

    private fun stopTimerAndSaveSession() {
        timerJob?.cancel()

        val duration = _totalSeconds.value
        val cat = _selectedCategory.value
        val start = sessionStartTime
        val end = System.currentTimeMillis()

        serviceScope.launch {
            if (duration >= 10) {
                try {
                    repository.saveSession(
                        category        = cat,
                        durationSeconds = duration,
                        startTime       = if (start > 0) start else end - (duration * 1000L),
                        endTime         = end
                    )

                    val todaySeconds = repository.getTodaySeconds().first()
                    val weekSeconds  = repository.getWeekSeconds().first()
                    val monthSeconds = repository.getMonthSeconds().first()
                    val allTime      = repository.getTotalSecondsAllTime().first()

                    firestoreRepository.syncUserToLeaderboard(
                        todaySeconds   = todaySeconds,
                        weekSeconds    = weekSeconds,
                        monthSeconds   = monthSeconds,
                        allTimeSeconds = allTime
                    )
                } catch (e: Exception) {
                    Log.e("Zenith", "Failed to save session on stop: ${e.message}", e)
                }
            }

            _timerState.value   = TimerState.IDLE
            _totalSeconds.value = 0
            sessionStartTime    = 0L

            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPending = PendingIntent.getService(
            this, 1, stopIntent(this),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isRunning = _timerState.value == TimerState.RUNNING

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

        val timeText = formatSeconds(_totalSeconds.value)
        val categoryName = _selectedCategory.value
        val statusTitle = if (isRunning) "ZENITH • Focus Session" else "ZENITH • Session Paused"
        val statusSymbol = if (isRunning) "▶ Active" else "⏸ Paused"

        // Load Zenith App Logo for LargeIcon
        val appLogoBitmap: Bitmap? = try {
            BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
        } catch (e: Exception) {
            null
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(statusTitle)
            .setContentText("⏱ $timeText  |  📚 $categoryName")
            .setSubText("Category: $categoryName")
            .setContentIntent(openAppPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("⏱ Time Elapsed: $timeText\n📚 Subject: $categoryName\nStatus: $statusSymbol")
                    .setBigContentTitle(statusTitle)
                    .setSummaryText("Category: $categoryName")
            )
            .addAction(
                0,
                if (isRunning) "⏸ Pause" else "▶ Resume",
                pauseResumePending
            )
            .addAction(0, "⏹ Stop", stopPending)

        if (appLogoBitmap != null) {
            builder.setLargeIcon(appLogoBitmap)
        }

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