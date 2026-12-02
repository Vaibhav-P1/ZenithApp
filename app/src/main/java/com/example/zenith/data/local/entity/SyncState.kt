package com.example.zenith.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

// Per-account leaderboard sync bookkeeping. Cloud values are recomputed from Room, so no
// per-session upload queue is needed: "dirty" means "push this account's totals again".
@Entity(tableName = "sync_state")
data class SyncState(
    @PrimaryKey val ownerUid: String,
    val dirty: Boolean,
    val lastSyncedAt: Long,
    // Short non-personal code of the last failure (e.g. OFFLINE, PERMISSION_DENIED), or null.
    val lastError: String?,

    // Cloud all-time seconds this install has never seen locally (reinstall / new device), so
    // the long-term score is kept and new sessions add to it. Fixed once at the first sync.
    @ColumnInfo(defaultValue = "0")
    val cloudOffsetSeconds: Long = 0L,

    // True once the offset above has been established for this account on this install.
    @ColumnInfo(defaultValue = "0")
    val baselineKnown: Boolean = false,

    // One-shot permission to LOWER cloud values at the next push (edits, deletes, recalculate).
    // Cleared after a successful push. An accident guard, not security.
    @ColumnInfo(defaultValue = "0")
    val allowDecrease: Boolean = false,

    // True once this account's cloud backup has been merged into this install (first sign-in on a
    // new or wiped phone). The leaderboard baseline and the achievement celebrations wait for it.
    @ColumnInfo(defaultValue = "0")
    val backupRestored: Boolean = false,

    // Hash of the last custom-subjects + goal snapshot written to the backup; a change re-uploads it.
    @ColumnInfo(defaultValue = "''")
    val settingsHash: String = ""
)
