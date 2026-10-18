package com.example.zenith.domain.timer

/** The short time shown in the Android 16 status-bar chip while a session is paused ("42:17", "1:02:05"). */
object ChipText {
    fun of(totalSeconds: Int): String {
        val s = totalSeconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(java.util.Locale.ROOT, h, m, sec)
        else "%d:%02d".format(java.util.Locale.ROOT, m, sec)
    }
}
