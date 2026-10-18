package com.example.zenith.service

import android.app.Notification
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.core.app.NotificationCompat

// ─────────────────────────────────────────────────────────────────────────────
// Android 16 "promoted ongoing" notifications: the system shows a live chip in the status bar.
// The app compiles against API 35, so the new API is reached by its documented extra key and,
// for the chip text, by reflection. Anywhere it is missing, the plain notification still works.
//
// A promoted notification must not use a custom content view, so the service skips the custom
// card on API 36+ (see StudyTimerService.buildNotification).
// ─────────────────────────────────────────────────────────────────────────────

object PromotedOngoing {
    const val MIN_SDK = 36

    // Notification.EXTRA_REQUEST_PROMOTED_ONGOING
    private const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"

    /** Asks the system to promote the notification. While running the chip shows its chronometer. */
    fun request(builder: NotificationCompat.Builder) {
        builder.addExtras(Bundle().apply { putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true) })
    }

    /** For a paused session the chip shows [chipText] (the frozen time) instead of a live clock. */
    fun withChipText(context: Context, notification: Notification, chipText: String): Notification = try {
        val builder = Notification.Builder.recoverBuilder(context, notification)
        Notification.Builder::class.java
            .getMethod("setShortCriticalText", String::class.java)
            .invoke(builder, chipText)
        builder.build()
    } catch (e: Exception) {
        Log.w("Zenith", "Could not set the status chip text: ${e.javaClass.simpleName}")
        notification
    }
}
