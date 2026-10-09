package com.example.zenith.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// One resume-to-pause stretch of the active session, in wall-clock time. Used at
// finalization to clip the session at local midnights.
@Entity(
    tableName = "active_interval",
    indices = [Index(value = ["clientSessionId"])]
)
data class ActiveInterval(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clientSessionId: String,
    val startWallMs: Long,
    val endWallMs: Long
)
