package com.example.zenith.demo

import com.example.zenith.data.local.entity.StudySession
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

/** The fictional account shown in the demo build. Not a real person. */
object DemoAccount {
    const val UID = "demo-user"
    const val NAME = "Aarav Mehta"
}

data class DemoData(
    val sessions: List<StudySession>,
    val customSubjects: List<String>,
    val goalMinutes: Int
)

/**
 * About six months of believable study history for the demo build, ending now: two to four
 * sessions on most days, a few rest days long ago, a six-week-plus current streak, slowly
 * growing totals, and a note on some sessions. Deterministic (fixed seed), so every demo
 * install looks the same apart from the dates.
 */
object DemoHistory {

    private const val DAYS = 182
    private const val STREAK_DAYS = 48
    private const val GOAL_MINUTES = 120
    private val CUSTOM = listOf("System Design", "Maths")

    // Heavier subjects first; DSA and Dev lead the "by subject" bars.
    private val SUBJECT_WEIGHTS = listOf(
        "DSA" to 30, "Dev" to 20, "System Design" to 10, "DBMS" to 9, "OS" to 9,
        "CN" to 7, "CSE Core" to 6, "Maths" to 5, "Aptitude" to 4
    )

    private val NOTES = listOf(
        "Finished the sliding window problems",
        "Revised B-trees and indexing",
        "Mock interview practice",
        "Built the login screen",
        "Process scheduling, round robin",
        "TCP handshake and congestion control",
        "Graphs: Dijkstra and BFS",
        "Normalization up to BCNF",
        "Probability practice set",
        "Designed a URL shortener",
        "Dynamic programming, knapsack",
        "Fixed the API bug",
        "Paging and virtual memory",
        "Time and work questions"
    )

    fun generate(nowMs: Long, zone: ZoneId): DemoData {
        val random = Random(20261204)
        val now = Instant.ofEpochMilli(nowMs).atZone(zone)
        val today = now.toLocalDate()
        val sessions = mutableListOf<StudySession>()

        for (back in DAYS - 1 downTo 0) {
            val day = today.minusDays(back.toLong())
            val inStreak = back < STREAK_DAYS
            // Long ago: about one rest day in eight. Inside the current streak: none.
            if (!inStreak && random.nextInt(8) == 0) continue

            // Totals grow from about 70 % to 100 % over the six months.
            val growth = 0.7 + 0.3 * (DAYS - 1 - back) / (DAYS - 1).toDouble()
            val weekend = day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY
            val count = if (weekend) 2 + random.nextInt(2) else 2 + random.nextInt(3)

            var cursor = day.atTime(LocalTime.of(7 + random.nextInt(3), random.nextInt(4) * 15)).atZone(zone)
            for (n in 0 until count) {
                val minutes = ((45 + random.nextInt(61)) * growth).toInt().coerceIn(20, 110)
                val start = cursor
                val end = start.plusMinutes(minutes.toLong())
                // Never past 23:30, never across midnight, never in the future.
                if (end.toLocalDate() != day || end.toLocalTime() > LocalTime.of(23, 30) || end > now) break

                val subject = pickSubject(random)
                val note = if (random.nextInt(100) < 14) NOTES[random.nextInt(NOTES.size)] else ""
                val endMs = end.toInstant().toEpochMilli()
                sessions += StudySession(
                    category = subject,
                    durationSeconds = minutes * 60,
                    startTime = start.toInstant().toEpochMilli(),
                    endTime = endMs,
                    note = note,
                    date = day.toString(),
                    ownerUid = DemoAccount.UID,
                    clientSessionId = "demo-$day-$n",
                    segmentIndex = 0,
                    zoneId = zone.id,
                    updatedAt = endMs,
                    syncedAt = endMs
                )
                // A break of 10 minutes to 3 hours before the next session.
                cursor = end.plusMinutes(10L + random.nextInt(171))
            }
        }
        return DemoData(sessions, CUSTOM, GOAL_MINUTES)
    }

    private fun pickSubject(random: Random): String {
        var roll = random.nextInt(SUBJECT_WEIGHTS.sumOf { it.second })
        for ((name, weight) in SUBJECT_WEIGHTS) {
            if (roll < weight) return name
            roll -= weight
        }
        return SUBJECT_WEIGHTS.first().first
    }
}
