package com.example.zenith.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// ─────────────────────────────────────────────────────────────────────────────
// StudySession — the core data entity stored in Room
//
// @Entity tells Room this class maps to a database table.
// The table name will be "study_sessions".
//
// @PrimaryKey(autoGenerate = true) means Room assigns a unique id
// to every row automatically — we never set it manually.
//
// Every property here becomes a column in the table.
//
// What you'll learn:
//   • @Entity / @PrimaryKey — how Room maps Kotlin classes to SQL tables
//   • autoGenerate — Room handles id assignment
//   • Default values — Kotlin lets columns have sensible defaults
// ─────────────────────────────────────────────────────────────────────────────

@Entity(
    tableName = "study_sessions",
    indices = [
        // One row per (session, day segment). A null clientSessionId (legacy rows) never conflicts.
        Index(value = ["clientSessionId", "segmentIndex"], unique = true),
        Index(value = ["ownerUid", "date"])
    ]
)
data class StudySession(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    // Category name e.g. "DSA", "Android"
    val category: String,

    // Duration in seconds — what the timer counted
    val durationSeconds: Int,

    // Unix timestamp (milliseconds) of when session started
    // System.currentTimeMillis() gives us this
    val startTime: Long,

    // Unix timestamp of when session ended
    val endTime: Long,

    // Optional note the user can add — empty string by default
    val note: String = "",

    // Date string in "yyyy-MM-dd" format for easy daily grouping
    // e.g. "2024-01-15"
    val date: String,

    // Firebase UID that owns this session. Empty = legacy/unassigned: not shown to any
    // account until the user explicitly claims it.
    @ColumnInfo(defaultValue = "''")
    val ownerUid: String = "",

    // Client-generated id shared by every day-segment of one logical session.
    // Null for sessions recorded before schema v4.
    val clientSessionId: String? = null,

    // 0-based index of this day segment within the logical session.
    @ColumnInfo(defaultValue = "0")
    val segmentIndex: Int = 0,

    // IANA zone used to compute day boundaries for this session ("" for legacy rows).
    @ColumnInfo(defaultValue = "''")
    val zoneId: String = "",

    // True when recovery ended the session (reboot, process death past the grace window,
    // or the safety cap) rather than the user.
    @ColumnInfo(defaultValue = "0")
    val interrupted: Boolean = false,

    // Wall-clock time the user deleted this session, or null while it is live. Deleted rows stay
    // in the table (so a delete can be undone and a replayed finalize cannot bring them back) but
    // are excluded from every total, streak and list.
    val deletedAt: Long? = null,

    // Wall-clock time of the last change (new row, note, category, delete, undo). It orders edits
    // between devices and, against syncedAt, tells which rows still need to be backed up.
    @ColumnInfo(defaultValue = "0")
    val updatedAt: Long = System.currentTimeMillis(),

    // The updatedAt value that is already in the cloud backup. dirty = updatedAt > syncedAt.
    @ColumnInfo(defaultValue = "0")
    val syncedAt: Long = 0L
)