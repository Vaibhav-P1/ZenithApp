package com.example.zenith.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

// One daily study goal (in minutes) per account. No row means "use the default".
@Entity(tableName = "daily_goals")
data class DailyGoal(
    @PrimaryKey val ownerUid: String,
    val minutes: Int
)
