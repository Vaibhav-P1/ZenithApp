package com.example.zenith.domain.history

import com.example.zenith.data.local.entity.StudySession

// One study session as the user thinks of it. A session that crossed midnight is stored as
// several rows (segments) sharing a clientSessionId; History shows them as a single entry.
data class LoggedSession(val key: String, val segments: List<StudySession>) {
    /** The earliest segment; identifies the logical session for delete / edit calls. */
    val first: StudySession get() = segments.first()
    val category: String get() = first.category
    val note: String get() = first.note
    val startTime: Long get() = segments.minOf { it.startTime }
    val endTime: Long get() = segments.maxOf { it.endTime }
    val totalSeconds: Int get() = segments.sumOf { it.durationSeconds }
    val interrupted: Boolean get() = segments.any { it.interrupted }
}

// All sessions that started on one local day ("yyyy-MM-dd"), newest first.
data class HistoryDay(val date: String, val sessions: List<LoggedSession>) {
    val totalSeconds: Int get() = sessions.sumOf { it.totalSeconds }
}

object HistoryGrouping {

    /** Groups live segment rows into days (newest first) of logical sessions (newest first). */
    fun group(rows: List<StudySession>): List<HistoryDay> =
        rows.groupBy { it.clientSessionId ?: "id:${it.id}" }
            .map { (key, segments) -> LoggedSession(key, segments.sortedBy { it.segmentIndex }) }
            .groupBy { it.first.date }
            .map { (date, sessions) -> HistoryDay(date, sessions.sortedByDescending { it.startTime }) }
            .sortedByDescending { it.date }

    /** Only the sessions of one subject (null keeps all); days left empty are dropped and totals follow. */
    fun filterByCategory(days: List<HistoryDay>, category: String?): List<HistoryDay> {
        if (category == null) return days
        return days.mapNotNull { day ->
            val kept = day.sessions.filter { it.category == category }
            if (kept.isEmpty()) null else HistoryDay(day.date, kept)
        }
    }
}
